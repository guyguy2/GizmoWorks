package com.happypuppy.gizmoworks.sim

/**
 * Pure-Kotlin SplitMix64 deterministic PRNG for non-gameplay cosmetic jitter.
 */
class SplitMix64(private var state: Long = 0x517cc1b727220a95L) {
    fun nextLong(): Long {
        state += -7046029254386353131L
        var z = state
        z = (z xor (z ushr 30)) * -4658895280553007687L
        z = (z xor (z ushr 27)) * -7723592293110700685L
        return z xor (z ushr 31)
    }

    fun nextFloat(): Float = ((nextLong() ushr 40).toInt() / 16777216f)
}

/**
 * Pure-Kotlin 60 Hz Contraption Simulation Engine & Blueprint Lifecycle Coordinator.
 * Zero android.* or com.badlogic.gdx.* imports.
 */
class ContraptionEngine(
    initialProgress: PersistedProgress = PersistedProgress(),
) {
    var progress: PersistedProgress = initialProgress
    var phase: GamePhase = GamePhase.INTRO
        private set
    private var phaseBeforePause: GamePhase = GamePhase.EDITING

    val editor = BlueprintEditor().apply {
        snapGridEnabled = initialProgress.settings.snapGridDefault
    }

    var currentPuzzle: PuzzleDefinition? = null
        private set

    // Live simulation entity lists (cloned from editor blueprint on PLAY)
    val simParts = ArrayList<PlacedPart>(32)
    val simConnectors = ArrayList<ConnectorEdge>(16)

    var simTimeSec: Float = 0f
        private set
    var fastForward: Boolean = false
    var hintStage: Int = 0 // 0 = none, 1 = text clue, 2 = ghost blueprint overlay
        private set
    var usedStage2HintThisRun: Boolean = false
        private set

    var lastSolvedStars: Int = 0
        private set
    var lastSolvedPartsUsed: Int = 0
        private set

    private var accumulator: Float = 0f
    private var goalSettleTimer: Float = 0f
    private val pendingEvents = ArrayList<SimEvent>(16)
    private val simScratch = SimScratch()
    private val previewScratch = SimScratch()
    private val previewEvents = ArrayList<SimEvent>(8)
    val prng = SplitMix64()

    // Cached ASSISTED trajectory arc (recomputed only when blueprint revision / assistMode / phase changes)
    val cachedTrajectoryX = FloatArray(32)
    val cachedTrajectoryY = FloatArray(32)
    var cachedTrajectoryCount: Int = 0
        private set
    private var cachedTrajectoryRevision: Long = Long.MIN_VALUE
    private var cachedTrajectoryAssistMode: AssistMode? = null
    private var cachedTrajectoryPhase: GamePhase? = null
    private var cachedTrajectoryMaxPoints: Int = -1
    var trajectoryRecomputeCount: Int = 0
        private set

    val activeParts: List<PlacedPart>
        get() = if (isSimulatingOrSolved()) simParts else editor.parts

    val activeConnectors: List<ConnectorEdge>
        get() = if (isSimulatingOrSolved()) simConnectors else editor.connectors

    fun isSimulatingOrSolved(): Boolean =
        phase == GamePhase.SIMULATING ||
            phase == GamePhase.SANDBOX_RUN ||
            phase == GamePhase.PUZZLE_SOLVED ||
            (phase == GamePhase.PAUSED && (phaseBeforePause == GamePhase.SIMULATING || phaseBeforePause == GamePhase.SANDBOX_RUN))

    fun isSandboxMode(): Boolean =
        phase == GamePhase.SANDBOX_EDIT ||
            phase == GamePhase.SANDBOX_RUN ||
            (phase == GamePhase.PAUSED && (phaseBeforePause == GamePhase.SANDBOX_EDIT || phaseBeforePause == GamePhase.SANDBOX_RUN))

    fun completeIntro() {
        if (phase == GamePhase.INTRO) {
            phase = GamePhase.READY
        }
    }

    fun openChapterSelect() {
        editor.cancelWiring()
        phase = GamePhase.CHAPTER_SELECT
    }

    fun returnToTitle() {
        editor.cancelWiring()
        phase = GamePhase.READY
    }

    fun loadCampaignPuzzle(puzzle: PuzzleDefinition) {
        currentPuzzle = puzzle
        editor.snapGridEnabled = progress.settings.snapGridDefault
        editor.loadPuzzle(puzzle)
        hintStage = 0
        usedStage2HintThisRun = false
        simTimeSec = 0f
        goalSettleTimer = 0f
        accumulator = 0f
        fastForward = false
        simParts.clear()
        simConnectors.clear()
        phase = GamePhase.EDITING
    }

    fun startSandbox(blueprint: WorkshopBlueprint? = null) {
        currentPuzzle = null
        editor.snapGridEnabled = progress.settings.snapGridDefault
        editor.loadSandbox(blueprint)
        hintStage = 0
        usedStage2HintThisRun = false
        simTimeSec = 0f
        goalSettleTimer = 0f
        accumulator = 0f
        fastForward = false
        simParts.clear()
        simConnectors.clear()
        phase = GamePhase.SANDBOX_EDIT
    }

    fun togglePlayStop(): Boolean {
        return when (phase) {
            GamePhase.EDITING, GamePhase.SANDBOX_EDIT -> {
                startSimulation()
                true
            }
            GamePhase.SIMULATING, GamePhase.SANDBOX_RUN, GamePhase.PUZZLE_SOLVED -> {
                stopSimulation()
                false
            }
            else -> false
        }
    }

    fun startSimulation() {
        editor.cancelWiring()
        editor.selectedPartId = null
        simParts.clear()
        for (p in editor.parts) {
            simParts.add(p.copyBlueprint())
        }
        simConnectors.clear()
        val byId = simParts.associateBy { it.id }
        for (c in editor.connectors) {
            val copy = c.copyBlueprint()
            if (copy.restLength <= 1f) {
                copy.restLength = ConnectorGraph.computePolylineLength(copy, byId).coerceAtLeast(16f)
            }
            simConnectors.add(copy)
        }
        simTimeSec = 0f
        goalSettleTimer = 0f
        accumulator = 0f
        pendingEvents.add(SimEvent.SoundFx("lever_play"))
        phase = if (isSandboxMode() || currentPuzzle == null) GamePhase.SANDBOX_RUN else GamePhase.SIMULATING
    }

    fun stopSimulation() {
        simParts.clear()
        simConnectors.clear()
        simTimeSec = 0f
        goalSettleTimer = 0f
        accumulator = 0f
        pendingEvents.add(SimEvent.SoundFx("lever_stop"))
        phase = if (isSandboxMode() || currentPuzzle == null) GamePhase.SANDBOX_EDIT else GamePhase.EDITING
    }

    fun pauseGame() {
        if (phase == GamePhase.EDITING ||
            phase == GamePhase.SIMULATING ||
            phase == GamePhase.SANDBOX_EDIT ||
            phase == GamePhase.SANDBOX_RUN
        ) {
            phaseBeforePause = phase
            phase = GamePhase.PAUSED
        }
    }

    fun resumeGame() {
        if (phase == GamePhase.PAUSED) {
            phase = phaseBeforePause
        }
    }

    fun advanceHint(): Int {
        if (currentPuzzle == null) return 0
        hintStage = when (hintStage) {
            0 -> 1
            1 -> {
                usedStage2HintThisRun = true
                2
            }
            else -> 0
        }
        return hintStage
    }

    fun dismissHint() {
        hintStage = 0
    }

    fun applyReferenceSolutionForTest() {
        val puzzle = currentPuzzle ?: return
        val taggedParts = HashMap<String, PlacedPart>()
        for (hp in puzzle.hintStage2Placements) {
            val placed = editor.addPart(hp.type, hp.x, hp.y, hp.angleDeg, hp.flipped, recordUndo = false)
            if (placed != null && hp.tag.isNotEmpty()) {
                taggedParts[hp.tag] = placed
            }
        }
        for (hc in puzzle.hintStage2Connectors) {
            val fromId = resolveHintRef(hc.fromRef, taggedParts) ?: continue
            val toId = resolveHintRef(hc.toRef, taggedParts) ?: continue
            val pulleyIds = hc.pulleyRefs.mapNotNull { resolveHintRef(it, taggedParts) }
            editor.addConnector(
                type = hc.type,
                fromPartId = fromId,
                fromSocket = hc.fromSocket,
                toPartId = toId,
                toSocket = hc.toSocket,
                pulleyIds = pulleyIds,
                recordUndo = false,
            )
        }
    }

    private fun resolveHintRef(ref: String, tagged: Map<String, PlacedPart>): Int? {
        return when {
            ref.startsWith("fixed:") -> ref.removePrefix("fixed:").toIntOrNull()
            ref.startsWith("tag:") -> tagged[ref.removePrefix("tag:")]?.id
            else -> null
        }
    }

    fun update(rawDt: Float) {
        if (phase != GamePhase.SIMULATING && phase != GamePhase.SANDBOX_RUN) return
        val dt = rawDt.coerceIn(0f, WorkshopConstants.MAX_RAW_DT)
        val scale = if (fastForward) 2f else 1f
        val maxSubsteps = if (fastForward) 8 else 4
        accumulator += dt * scale

        var steps = 0
        while (accumulator >= WorkshopConstants.FIXED_STEP && steps < maxSubsteps) {
            stepSingleTick(WorkshopConstants.FIXED_STEP)
            accumulator -= WorkshopConstants.FIXED_STEP
            steps++
            if (phase == GamePhase.PUZZLE_SOLVED) break
        }
    }

    fun stepSingleTick(dt: Float = WorkshopConstants.FIXED_STEP) {
        if (phase != GamePhase.SIMULATING && phase != GamePhase.SANDBOX_RUN) return
        simTimeSec += dt

        // 1. Circuit & Torque Graph
        ConnectorGraph.updateCircuitsAndTorque(simParts, simConnectors, dt, pendingEvents, simScratch)
        // 2. Environmental & Wind Forces
        ContraptionPhysics.stepForces(simParts, editor.gravity, editor.airPressure, dt)
        // 3. Rigid-Body & Kinematic Surfaces
        ContraptionPhysics.stepBodiesAndCollisions(simParts, dt, pendingEvents)
        // 4. Rope & Pulley Solver
        ConnectorGraph.solveRopesAndPulleys(simParts, simConnectors, dt, pendingEvents, simScratch)
        // 5. Mechanism & Thermal Triggers
        MechanismSystems.stepMechanisms(simParts, simConnectors, dt, pendingEvents, simScratch)

        // 6. Goal Evaluation (campaign puzzles only)
        val puzzle = currentPuzzle
        if (phase == GamePhase.SIMULATING && puzzle != null) {
            if (GoalEvaluator.isGoalConditionMet(puzzle.goalSpec, simParts)) {
                goalSettleTimer += dt
                if (goalSettleTimer >= WorkshopConstants.GOAL_SETTLE_TIME) {
                    onPuzzleSolved(puzzle)
                }
            } else {
                goalSettleTimer = 0f
            }
        }
    }

    private fun onPuzzleSolved(puzzle: PuzzleDefinition) {
        val partsUsed = editor.editablePartsPlacedCount()
        val stars = GoalEvaluator.computeStars(partsUsed, puzzle.parParts, usedStage2HintThisRun)
        lastSolvedStars = stars
        lastSolvedPartsUsed = partsUsed

        val prev = progress.records[puzzle.id]
        val updatedRec = PuzzleRecord(
            stars = maxOf(prev?.stars ?: 0, stars),
            bestTimeSec = if (prev == null || prev.bestTimeSec <= 0f) simTimeSec else minOf(prev.bestTimeSec, simTimeSec),
            bestPartsUsed = if (prev == null || prev.bestPartsUsed <= 0) partsUsed else minOf(prev.bestPartsUsed, partsUsed),
        )
        val newMap = progress.records.toMutableMap()
        newMap[puzzle.id] = updatedRec
        progress = progress.copy(records = newMap)

        phase = GamePhase.PUZZLE_SOLVED
        pendingEvents.add(SimEvent.SoundFx("puzzle_solved"))
        pendingEvents.add(SimEvent.HapticMedium)
        pendingEvents.add(SimEvent.PuzzleWon(stars, simTimeSec, partsUsed))
    }

    fun hasActiveMotorOrWheelLoop(): Boolean {
        if (phase != GamePhase.SIMULATING && phase != GamePhase.SANDBOX_RUN) return false
        return simParts.any {
            it.alive && ((it.type == PartType.ELECTRIC_MOTOR && it.powered) ||
                (it.type == PartType.HAMSTER_WHEEL && it.powered))
        }
    }

    fun hasActiveFanLoop(): Boolean {
        if (phase != GamePhase.SIMULATING && phase != GamePhase.SANDBOX_RUN) return false
        return simParts.any { it.alive && it.type == PartType.ELECTRIC_FAN && it.powered }
    }

    fun drainEvents(out: MutableList<SimEvent>) {
        if (pendingEvents.isEmpty()) return
        out.addAll(pendingEvents)
        pendingEvents.clear()
    }

    /**
     * Ensures [cachedTrajectoryX]/[cachedTrajectoryY]/[cachedTrajectoryCount] are up-to-date for
     * the current blueprint revision, assist mode, and phase without recomputing on idle edit frames.
     */
    fun ensureAssistedTrajectoryArc(maxPoints: Int = 24): Int {
        val clampedMax = maxPoints.coerceIn(1, cachedTrajectoryX.size)
        val assistMode = progress.settings.assistMode
        val rev = editor.revision
        if (cachedTrajectoryRevision == rev &&
            cachedTrajectoryAssistMode == assistMode &&
            cachedTrajectoryPhase == phase &&
            cachedTrajectoryMaxPoints == clampedMax
        ) {
            return cachedTrajectoryCount
        }

        cachedTrajectoryRevision = rev
        cachedTrajectoryAssistMode = assistMode
        cachedTrajectoryPhase = phase
        cachedTrajectoryMaxPoints = clampedMax
        cachedTrajectoryCount = 0

        if (assistMode != AssistMode.ASSISTED) return 0
        if (phase != GamePhase.EDITING && phase != GamePhase.SANDBOX_EDIT) return 0

        val previewParts = editor.parts.map { it.copyBlueprint() }
        val targetBall = previewParts.firstOrNull {
            it.type == PartType.BASKETBALL || it.type == PartType.TENNIS_BALL || it.type == PartType.BOWLING_BALL || it.type == PartType.BALLOON
        } ?: return 0

        trajectoryRecomputeCount++
        val previewConns = editor.connectors.map { it.copyBlueprint() }
        previewEvents.clear()
        val totalTicks = 60 // 1.0 second at 60 Hz
        val sampleStride = (totalTicks / clampedMax).coerceAtLeast(1)

        var count = 0
        for (tick in 0 until totalTicks) {
            ConnectorGraph.updateCircuitsAndTorque(previewParts, previewConns, WorkshopConstants.FIXED_STEP, previewEvents, previewScratch)
            ContraptionPhysics.stepForces(previewParts, editor.gravity, editor.airPressure, WorkshopConstants.FIXED_STEP)
            ContraptionPhysics.stepBodiesAndCollisions(previewParts, WorkshopConstants.FIXED_STEP, previewEvents)
            ConnectorGraph.solveRopesAndPulleys(previewParts, previewConns, WorkshopConstants.FIXED_STEP, previewEvents, previewScratch)
            MechanismSystems.stepMechanisms(previewParts, previewConns, WorkshopConstants.FIXED_STEP, previewEvents, previewScratch)
            previewEvents.clear()
            if (tick % sampleStride == 0 && count < clampedMax) {
                cachedTrajectoryX[count] = targetBall.x
                cachedTrajectoryY[count] = targetBall.y
                count++
            }
        }
        cachedTrajectoryCount = count
        return count
    }

    /**
     * Computes a 1.0-second dotted trajectory preview arc for the primary dynamic ball
     * in ASSISTED mode without mutating the live editor state.
     */
    fun computeAssistedTrajectoryArc(outPoints: MutableList<Pair<Float, Float>>, maxPoints: Int = 24) {
        outPoints.clear()
        val count = ensureAssistedTrajectoryArc(maxPoints)
        for (i in 0 until count) {
            outPoints.add(cachedTrajectoryX[i] to cachedTrajectoryY[i])
        }
    }
}
