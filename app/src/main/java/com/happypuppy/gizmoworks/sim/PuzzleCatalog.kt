package com.happypuppy.gizmoworks.sim

/**
 * Complete 30-puzzle campaign across 5 chapters (6 puzzles each) plus 3 pre-built
 * Freeform Sandbox contraption templates. Every puzzle has verified non-trivial
 * layout + Stage 1/2 hints and reference solutions proven in PuzzleSolvabilityTest.
 */
object PuzzleCatalog {

    val chapterNames: List<String> = listOf(
        "1. Tinker's Bench",
        "2. Belts & Gears",
        "3. Pulleys & Air",
        "4. Sparks & Rockets",
        "5. Mad Inventor's Lab",
    )

    val allPuzzles: List<PuzzleDefinition> by lazy { buildAllPuzzles() }

    private val puzzlesByChapter: Array<List<PuzzleDefinition>> by lazy {
        Array(6) { ch ->
            if (ch in 1..5) allPuzzles.filter { it.chapter == ch } else emptyList()
        }
    }

    fun puzzlesForChapter(chapter: Int): List<PuzzleDefinition> =
        if (chapter in 1..5) puzzlesByChapter[chapter] else emptyList()

    fun findById(id: String): PuzzleDefinition? =
        allPuzzles.firstOrNull { it.id == id }

    fun nextPuzzle(currentId: String): PuzzleDefinition? {
        val idx = allPuzzles.indexOfFirst { it.id == currentId }
        return if (idx in 0 until allPuzzles.lastIndex) allPuzzles[idx + 1] else null
    }

    val sandboxTemplates: List<Pair<String, WorkshopBlueprint>> by lazy {
        listOf(
            "Chain Reaction Starter" to buildTemplateChainReaction(),
            "Clockwork Blower" to buildTemplateClockworkBlower(),
            "Zero-G Rocket Arena" to buildTemplateZeroGRocket(),
        )
    }

    private fun wall(id: Int, x: Float, y: Float, width: Float = 128f, angle: Float = 0f) = PlacedPart(
        id = id,
        type = PartType.STEEL_WALL,
        x = x,
        y = y,
        angleDeg = angle,
        locked = true,
        widthOverride = width,
    )

    private fun fixed(
        id: Int,
        type: PartType,
        x: Float,
        y: Float,
        angle: Float = 0f,
        flipped: Boolean = false,
        selfPowered: Boolean = false,
        switchOn: Boolean = false,
    ) = PlacedPart(
        id = id,
        type = type,
        x = x,
        y = y,
        angleDeg = angle,
        flipped = flipped,
        locked = true,
        selfPowered = selfPowered,
        initialSwitchOn = switchOn,
        lit = type == PartType.CANDLE,
        powered = selfPowered,
        switchOn = switchOn,
    )

    private fun buildAllPuzzles(): List<PuzzleDefinition> = listOf(
        // ================= CHAPTER 1: TINKER'S BENCH =================
        PuzzleDefinition(
            id = "1-1",
            chapter = 1,
            indexInChapter = 1,
            title = "Ramp Drop",
            backdrop = BackdropTheme.WOOD,
            gravity = GravityPreset.EARTH,
            airPressure = AirPressurePreset.NORMAL,
            goalSpec = GoalSpec(GoalKind.BALLS_IN_BASKET, requiredBasketCount = 1),
            goalSummary = "Dunk 1 Basketball",
            fixedParts = listOf(
                fixed(1, PartType.BASKETBALL, 160f, 384f),
                fixed(2, PartType.GOAL_BASKET, 352f, 144f),
            ),
            partsBin = mapOf(PartType.WOOD_PLANK to 2),
            parParts = 1,
            hintStage1 = "Angle a Wood Plank beneath the Basketball so it rolls into the Goal Basket.",
            hintStage2Placements = listOf(
                BlueprintPlacement(PartType.WOOD_PLANK, 200f, 320f, angleDeg = -15f),
            ),
        ),
        PuzzleDefinition(
            id = "1-2",
            chapter = 1,
            indexInChapter = 2,
            title = "Two-Step Chute",
            backdrop = BackdropTheme.WOOD,
            gravity = GravityPreset.EARTH,
            airPressure = AirPressurePreset.NORMAL,
            goalSpec = GoalSpec(GoalKind.BALLS_IN_BASKET, requiredBasketCount = 1),
            goalSummary = "Dunk 1 Basketball",
            fixedParts = listOf(
                fixed(1, PartType.BASKETBALL, 136f, 408f),
                wall(2, 344f, 120f, width = 160f, angle = 90f),
                fixed(3, PartType.GOAL_BASKET, 488f, 112f),
                wall(4, 536f, 136f, width = 88f, angle = 90f),
            ),
            partsBin = mapOf(PartType.WOOD_PLANK to 3),
            parParts = 2,
            hintStage1 = "Build a two-plank chute to carry the Basketball cleanly over the steel divider.",
            hintStage2Placements = listOf(
                BlueprintPlacement(PartType.WOOD_PLANK, 176f, 312f, angleDeg = -30f),
                BlueprintPlacement(PartType.WOOD_PLANK, 320f, 208f, angleDeg = -30f),
            ),
        ),
        PuzzleDefinition(
            id = "1-3",
            chapter = 1,
            indexInChapter = 3,
            title = "Trampoline Bank Shot",
            backdrop = BackdropTheme.WOOD,
            gravity = GravityPreset.EARTH,
            airPressure = AirPressurePreset.NORMAL,
            goalSpec = GoalSpec(GoalKind.BALLS_IN_BASKET, requiredBasketCount = 1),
            goalSummary = "Dunk 1 Basketball",
            fixedParts = listOf(
                fixed(1, PartType.BASKETBALL, 160f, 392f),
                wall(2, 344f, 140f, width = 200f, angle = 90f),
                fixed(3, PartType.GOAL_BASKET, 500f, 144f),
            ),
            partsBin = mapOf(PartType.TRAMPOLINE to 2, PartType.WOOD_PLANK to 1),
            parParts = 1,
            hintStage1 = "Tilt a Trampoline under the falling Basketball to launch it over the steel wall.",
            hintStage2Placements = listOf(
                BlueprintPlacement(PartType.TRAMPOLINE, 168f, 160f, angleDeg = -30f),
            ),
        ),
        PuzzleDefinition(
            id = "1-4",
            chapter = 1,
            indexInChapter = 4,
            title = "Double Bounce Relay",
            backdrop = BackdropTheme.WOOD,
            gravity = GravityPreset.EARTH,
            airPressure = AirPressurePreset.NORMAL,
            goalSpec = GoalSpec(GoalKind.BALLS_IN_BASKET, requiredBasketCount = 1),
            goalSummary = "Dunk 1 Tennis Ball",
            fixedParts = listOf(
                fixed(1, PartType.TENNIS_BALL, 144f, 392f),
                wall(2, 304f, 128f, width = 180f, angle = 90f),
                wall(3, 496f, 128f, width = 180f, angle = 90f),
                fixed(4, PartType.GOAL_BASKET, 636f, 144f),
            ),
            partsBin = mapOf(PartType.TRAMPOLINE to 2, PartType.WOOD_PLANK to 1),
            parParts = 2,
            hintStage1 = "Chain two tilted Trampolines to hop the Tennis Ball over both steel walls.",
            hintStage2Placements = listOf(
                BlueprintPlacement(PartType.TRAMPOLINE, 144f, 168f, angleDeg = -30f),
                BlueprintPlacement(PartType.TRAMPOLINE, 384f, 168f, angleDeg = -30f),
            ),
        ),
        PuzzleDefinition(
            id = "1-5",
            chapter = 1,
            indexInChapter = 5,
            title = "Domino Bench",
            backdrop = BackdropTheme.WOOD,
            gravity = GravityPreset.EARTH,
            airPressure = AirPressurePreset.NORMAL,
            goalSpec = GoalSpec(GoalKind.DOMINOES_TOPPLED),
            goalSummary = "Topple All 4 Dominoes",
            fixedParts = listOf(
                fixed(1, PartType.TENNIS_BALL, 184f, 360f),
                wall(2, 392f, 128f, width = 280f, angle = 0f),
                fixed(3, PartType.DOMINO, 336f, 160f),
                fixed(4, PartType.DOMINO, 372f, 160f),
                fixed(5, PartType.DOMINO, 408f, 160f),
                fixed(6, PartType.DOMINO, 444f, 160f),
            ),
            partsBin = mapOf(PartType.WOOD_PLANK to 2, PartType.TRAMPOLINE to 1),
            parParts = 1,
            hintStage1 = "Guide the Tennis Ball into the leftmost Domino to start a clean chain reaction.",
            hintStage2Placements = listOf(
                BlueprintPlacement(PartType.WOOD_PLANK, 224f, 240f, angleDeg = -30f),
            ),
        ),
        PuzzleDefinition(
            id = "1-6",
            chapter = 1,
            indexInChapter = 6,
            title = "Seesaw Catapult",
            backdrop = BackdropTheme.WOOD,
            gravity = GravityPreset.EARTH,
            airPressure = AirPressurePreset.NORMAL,
            goalSpec = GoalSpec(GoalKind.BALLS_IN_BASKET, requiredBasketCount = 1),
            goalSummary = "Catapult Tennis Ball into Basket",
            fixedParts = listOf(
                fixed(1, PartType.SEESAW, 312f, 120f),
                fixed(2, PartType.TENNIS_BALL, 360f, 140f),
                wall(3, 440f, 112f, width = 140f, angle = 90f),
                fixed(4, PartType.GOAL_BASKET, 512f, 240f),
                wall(5, 560f, 264f, width = 140f, angle = 90f),
            ),
            partsBin = mapOf(PartType.BOWLING_BALL to 1, PartType.WOOD_PLANK to 1),
            parParts = 1,
            hintStage1 = "Drop the heavy Bowling Ball onto the left arm of the Seesaw to catapult the Tennis Ball.",
            hintStage2Placements = listOf(
                BlueprintPlacement(PartType.BOWLING_BALL, 264f, 360f),
            ),
        ),

        // ================= CHAPTER 2: BELTS & GEARS =================
        PuzzleDefinition(
            id = "2-1",
            chapter = 2,
            indexInChapter = 1,
            title = "Belt Drive Delivery",
            backdrop = BackdropTheme.CLOCKWORK,
            gravity = GravityPreset.EARTH,
            airPressure = AirPressurePreset.NORMAL,
            goalSpec = GoalSpec(GoalKind.BALLS_IN_BASKET, requiredBasketCount = 1),
            goalSummary = "Dunk 1 Basketball",
            fixedParts = listOf(
                fixed(1, PartType.BASKETBALL, 232f, 336f),
                fixed(2, PartType.CONVEYOR_BELT, 280f, 224f),
                fixed(3, PartType.ELECTRIC_MOTOR, 232f, 104f, flipped = false),
                fixed(4, PartType.GOAL_BASKET, 440f, 136f),
            ),
            partsBin = mapOf(PartType.FAN_BELT to 1, PartType.WOOD_PLANK to 1),
            parParts = 1,
            hintStage1 = "Link the Electric Motor to the Conveyor Belt using a Fan Belt.",
            hintStage2Placements = emptyList(),
            hintStage2Connectors = listOf(
                BlueprintConnectorHint(ConnectorType.FAN_BELT, "fixed:3", "belt", "fixed:2", "belt"),
            ),
        ),
        PuzzleDefinition(
            id = "2-2",
            chapter = 2,
            indexInChapter = 2,
            title = "Reverse Conveyor",
            backdrop = BackdropTheme.CLOCKWORK,
            gravity = GravityPreset.EARTH,
            airPressure = AirPressurePreset.NORMAL,
            goalSpec = GoalSpec(GoalKind.BALLS_IN_BASKET, requiredBasketCount = 1),
            goalSummary = "Deliver Basketball Left",
            fixedParts = listOf(
                fixed(1, PartType.BASKETBALL, 512f, 336f),
                fixed(2, PartType.ELECTRIC_MOTOR, 472f, 104f, flipped = false),
                fixed(3, PartType.GOAL_BASKET, 296f, 136f),
            ),
            partsBin = mapOf(PartType.CONVEYOR_BELT to 1, PartType.FAN_BELT to 1),
            parParts = 2,
            hintStage1 = "Place and FLIP the Conveyor Belt so it drives left, then belt it to the Motor.",
            hintStage2Placements = listOf(
                BlueprintPlacement(PartType.CONVEYOR_BELT, 472f, 224f, flipped = true, tag = "belt"),
            ),
            hintStage2Connectors = listOf(
                BlueprintConnectorHint(ConnectorType.FAN_BELT, "fixed:2", "belt", "tag:belt", "belt"),
            ),
        ),
        PuzzleDefinition(
            id = "2-3",
            chapter = 2,
            indexInChapter = 3,
            title = "Gear Reverse Chain",
            backdrop = BackdropTheme.CLOCKWORK,
            gravity = GravityPreset.EARTH,
            airPressure = AirPressurePreset.NORMAL,
            goalSpec = GoalSpec(GoalKind.BALLS_IN_BASKET, requiredBasketCount = 1),
            goalSummary = "Reverse Spin & Dunk Ball",
            fixedParts = listOf(
                fixed(1, PartType.ELECTRIC_MOTOR, 160f, 112f, flipped = true), // spins CCW (-1)
                fixed(2, PartType.BRASS_GEAR, 272f, 112f),
                fixed(3, PartType.CONVEYOR_BELT, 488f, 224f, flipped = false),
                fixed(4, PartType.TENNIS_BALL, 440f, 320f),
                fixed(5, PartType.GOAL_BASKET, 636f, 136f),
            ),
            fixedConnectors = listOf(
                ConnectorEdge(1, ConnectorType.FAN_BELT, 1, "belt", 2, "belt", locked = true),
            ),
            partsBin = mapOf(PartType.BRASS_GEAR to 1, PartType.FAN_BELT to 1),
            parParts = 2,
            hintStage1 = "Mesh a second Brass Gear beside the first gear to reverse spin direction, then belt it to the Conveyor.",
            hintStage2Placements = listOf(
                BlueprintPlacement(PartType.BRASS_GEAR, 320f, 112f, tag = "g2"),
            ),
            hintStage2Connectors = listOf(
                BlueprintConnectorHint(ConnectorType.FAN_BELT, "tag:g2", "belt", "fixed:3", "belt"),
            ),
        ),
        PuzzleDefinition(
            id = "2-4",
            chapter = 2,
            indexInChapter = 4,
            title = "Switch the Motor",
            backdrop = BackdropTheme.CLOCKWORK,
            gravity = GravityPreset.EARTH,
            airPressure = AirPressurePreset.NORMAL,
            goalSpec = GoalSpec(GoalKind.BALLS_IN_BASKET, requiredBasketCount = 1),
            goalSummary = "Flip Switch to Power Belt",
            fixedParts = listOf(
                fixed(1, PartType.WALL_SWITCH, 176f, 224f, switchOn = false),
                fixed(2, PartType.ELECTRIC_MOTOR, 392f, 104f, flipped = false),
                fixed(3, PartType.CONVEYOR_BELT, 440f, 224f),
                fixed(4, PartType.BASKETBALL, 400f, 312f),
                fixed(5, PartType.GOAL_BASKET, 592f, 136f),
            ),
            fixedConnectors = listOf(
                ConnectorEdge(1, ConnectorType.WIRE, 1, "wire", 2, "wire", locked = true),
                ConnectorEdge(2, ConnectorType.FAN_BELT, 2, "belt", 3, "belt", locked = true),
            ),
            partsBin = mapOf(PartType.TENNIS_BALL to 1, PartType.WOOD_PLANK to 1),
            parParts = 1,
            hintStage1 = "Drop the Tennis Ball directly onto the Wall Switch to turn on the wired Motor.",
            hintStage2Placements = listOf(
                BlueprintPlacement(PartType.TENNIS_BALL, 176f, 360f),
            ),
        ),
        PuzzleDefinition(
            id = "2-5",
            chapter = 2,
            indexInChapter = 5,
            title = "Light the Workshop",
            backdrop = BackdropTheme.CLOCKWORK,
            gravity = GravityPreset.EARTH,
            airPressure = AirPressurePreset.NORMAL,
            goalSpec = GoalSpec(GoalKind.ALL_LAMPS_LIT),
            goalSummary = "Light the Workshop Lamp",
            fixedParts = listOf(
                fixed(1, PartType.BASKETBALL, 152f, 376f),
                wall(4, 312f, 152f, width = 96f, angle = 0f),
                fixed(2, PartType.WALL_SWITCH, 312f, 184f, switchOn = false),
                fixed(3, PartType.WORKSHOP_LAMP, 560f, 320f),
            ),
            fixedConnectors = listOf(
                ConnectorEdge(1, ConnectorType.WIRE, 2, "wire", 3, "wire", locked = true),
            ),
            partsBin = mapOf(PartType.WOOD_PLANK to 2, PartType.TRAMPOLINE to 1),
            parParts = 1,
            hintStage1 = "Roll the Basketball down a Wood Plank so it bumps the Wall Switch ON.",
            hintStage2Placements = listOf(
                BlueprintPlacement(PartType.WOOD_PLANK, 200f, 264f, angleDeg = -30f),
            ),
        ),
        PuzzleDefinition(
            id = "2-6",
            chapter = 2,
            indexInChapter = 6,
            title = "Dual-Switch Circuit",
            backdrop = BackdropTheme.CLOCKWORK,
            gravity = GravityPreset.EARTH,
            airPressure = AirPressurePreset.NORMAL,
            goalSpec = GoalSpec(
                GoalKind.COMPOUND_AND,
                subGoals = listOf(
                    GoalSpec(GoalKind.BALLS_IN_BASKET, requiredBasketCount = 1),
                    GoalSpec(GoalKind.ALL_LAMPS_LIT),
                ),
            ),
            goalSummary = "Light Lamp & Dunk Basketball",
            fixedParts = listOf(
                fixed(1, PartType.TENNIS_BALL, 144f, 384f),
                fixed(2, PartType.WALL_SWITCH, 264f, 176f, switchOn = false),
                fixed(3, PartType.WORKSHOP_LAMP, 264f, 344f),
                fixed(4, PartType.ELECTRIC_MOTOR, 456f, 104f),
                fixed(5, PartType.CONVEYOR_BELT, 456f, 224f),
                fixed(6, PartType.BASKETBALL, 424f, 312f),
                fixed(7, PartType.GOAL_BASKET, 624f, 136f),
            ),
            fixedConnectors = listOf(
                ConnectorEdge(1, ConnectorType.WIRE, 2, "wire", 3, "wire", locked = true),
                ConnectorEdge(2, ConnectorType.WIRE, 2, "wire", 4, "wire", locked = true),
            ),
            partsBin = mapOf(PartType.WOOD_PLANK to 1, PartType.FAN_BELT to 1),
            parParts = 2,
            hintStage1 = "Roll the Tennis Ball into the Switch and belt the Motor to the Conveyor.",
            hintStage2Placements = listOf(
                BlueprintPlacement(PartType.WOOD_PLANK, 192f, 272f, angleDeg = -30f),
            ),
            hintStage2Connectors = listOf(
                BlueprintConnectorHint(ConnectorType.FAN_BELT, "fixed:4", "belt", "fixed:5", "belt"),
            ),
        ),

        // ================= CHAPTER 3: PULLEYS & AIR =================
        PuzzleDefinition(
            id = "3-1",
            chapter = 3,
            indexInChapter = 1,
            title = "Balloon Lift & Pop",
            backdrop = BackdropTheme.ATTIC,
            gravity = GravityPreset.EARTH,
            airPressure = AirPressurePreset.NORMAL,
            goalSpec = GoalSpec(GoalKind.ALL_BALLOONS_POPPED),
            goalSummary = "Pop the Balloon",
            fixedParts = listOf(
                fixed(1, PartType.BALLOON, 192f, 112f),
                wall(2, 200f, 360f, width = 180f, angle = 0f),
                fixed(3, PartType.SPIKE_STRIP, 448f, 448f),
            ),
            partsBin = mapOf(PartType.WOOD_PLANK to 2),
            parParts = 1,
            hintStage1 = "Deflect the rising Balloon to the right with an angled plank so it clears the ceiling and hits the Spikes.",
            hintStage2Placements = listOf(
                BlueprintPlacement(PartType.WOOD_PLANK, 224f, 256f, angleDeg = 30f),
            ),
        ),
        PuzzleDefinition(
            id = "3-2",
            chapter = 3,
            indexInChapter = 2,
            title = "Ceiling Pulley Pull",
            backdrop = BackdropTheme.ATTIC,
            gravity = GravityPreset.EARTH,
            airPressure = AirPressurePreset.NORMAL,
            goalSpec = GoalSpec(GoalKind.ALL_LAMPS_LIT),
            goalSummary = "Pull Switch via Pulleys",
            fixedParts = listOf(
                fixed(1, PartType.BALLOON, 200f, 240f),
                fixed(2, PartType.PULLEY, 200f, 120f),
                fixed(3, PartType.PULLEY, 520f, 120f),
                fixed(4, PartType.WALL_SWITCH, 520f, 224f, switchOn = false),
                fixed(5, PartType.WORKSHOP_LAMP, 640f, 344f),
            ),
            fixedConnectors = listOf(
                ConnectorEdge(1, ConnectorType.WIRE, 4, "wire", 5, "wire", locked = true),
            ),
            partsBin = mapOf(PartType.ROPE to 1),
            parParts = 1,
            hintStage1 = "Route a Rope from the rising Balloon through both lower Pulleys to pull the Wall Switch.",
            hintStage2Placements = emptyList(),
            hintStage2Connectors = listOf(
                BlueprintConnectorHint(
                    ConnectorType.ROPE,
                    "fixed:1", "bottom",
                    "fixed:4", "rope",
                    pulleyRefs = listOf("fixed:2", "fixed:3"),
                ),
            ),
        ),
        PuzzleDefinition(
            id = "3-3",
            chapter = 3,
            indexInChapter = 3,
            title = "Scissors Rope Drop",
            backdrop = BackdropTheme.ATTIC,
            gravity = GravityPreset.EARTH,
            airPressure = AirPressurePreset.NORMAL,
            goalSpec = GoalSpec(GoalKind.BALLS_IN_BASKET, requiredBasketCount = 1),
            goalSummary = "Snip Rope to Launch Ball",
            fixedParts = listOf(
                fixed(1, PartType.WALL_SWITCH, 176f, 392f, switchOn = false),
                fixed(2, PartType.PULLEY, 360f, 408f),
                fixed(3, PartType.WOOD_CRATE, 360f, 296f),
                fixed(4, PartType.SCISSORS, 264f, 400f),
                fixed(5, PartType.SEESAW, 416f, 120f),
                fixed(6, PartType.BASKETBALL, 464f, 144f),
                fixed(7, PartType.GOAL_BASKET, 576f, 160f),
                wall(8, 624f, 208f, width = 144f, angle = 90f),
            ),
            fixedConnectors = listOf(
                ConnectorEdge(1, ConnectorType.ROPE, 1, "rope", 3, "top", pulleyIds = listOf(2), locked = true),
            ),
            partsBin = mapOf(PartType.TENNIS_BALL to 1, PartType.WOOD_PLANK to 1),
            parParts = 1,
            hintStage1 = "Drop the Tennis Ball onto the Scissors so they snip the rope and drop the Crate onto the Seesaw.",
            hintStage2Placements = listOf(
                BlueprintPlacement(PartType.TENNIS_BALL, 264f, 464f),
            ),
        ),
        PuzzleDefinition(
            id = "3-4",
            chapter = 3,
            indexInChapter = 4,
            title = "Attic Wind Tunnel",
            backdrop = BackdropTheme.ATTIC,
            gravity = GravityPreset.EARTH,
            airPressure = AirPressurePreset.NORMAL,
            goalSpec = GoalSpec(GoalKind.BALLS_IN_BASKET, requiredBasketCount = 1),
            goalSummary = "Blow Tennis Ball to Basket",
            fixedParts = listOf(
                fixed(1, PartType.ELECTRIC_MOTOR, 144f, 112f),
                fixed(2, PartType.ELECTRIC_FAN, 144f, 224f, angle = 0f),
                wall(3, 280f, 192f, width = 96f, angle = 0f),
                fixed(4, PartType.TENNIS_BALL, 272f, 216f),
                fixed(5, PartType.GOAL_BASKET, 488f, 136f),
                wall(6, 544f, 168f, width = 96f, angle = 90f),
            ),
            partsBin = mapOf(PartType.FAN_BELT to 1, PartType.WOOD_PLANK to 1),
            parParts = 1,
            hintStage1 = "Belt the Electric Motor to the Electric Fan to blow the Tennis Ball off its shelf.",
            hintStage2Placements = emptyList(),
            hintStage2Connectors = listOf(
                BlueprintConnectorHint(ConnectorType.FAN_BELT, "fixed:1", "belt", "fixed:2", "belt"),
            ),
        ),
        PuzzleDefinition(
            id = "3-5",
            chapter = 3,
            indexInChapter = 5,
            title = "Bellows Gust",
            backdrop = BackdropTheme.ATTIC,
            gravity = GravityPreset.EARTH,
            airPressure = AirPressurePreset.NORMAL,
            goalSpec = GoalSpec(GoalKind.ALL_BALLOONS_POPPED),
            goalSummary = "Puff Balloon into Spikes",
            fixedParts = listOf(
                fixed(1, PartType.BELLOWS, 216f, 144f, flipped = false),
                fixed(2, PartType.BALLOON, 336f, 104f),
                wall(3, 320f, 384f, width = 180f, angle = 0f),
                fixed(4, PartType.SPIKE_STRIP, 520f, 448f),
            ),
            partsBin = mapOf(PartType.BOWLING_BALL to 1, PartType.WOOD_PLANK to 1),
            parParts = 1,
            hintStage1 = "Drop the Bowling Ball onto the Bellows to blast the Balloon rightward past the beam.",
            hintStage2Placements = listOf(
                BlueprintPlacement(PartType.BOWLING_BALL, 216f, 320f),
            ),
        ),
        PuzzleDefinition(
            id = "3-6",
            chapter = 3,
            indexInChapter = 6,
            title = "Bellows Fan Relay",
            backdrop = BackdropTheme.ATTIC,
            gravity = GravityPreset.EARTH,
            airPressure = AirPressurePreset.NORMAL,
            goalSpec = GoalSpec(GoalKind.BALLS_IN_BASKET, requiredBasketCount = 1),
            goalSummary = "Relay Tennis Ball into Basket",
            fixedParts = listOf(
                fixed(1, PartType.BELLOWS, 160f, 168f, flipped = false),
                wall(2, 264f, 152f, width = 104f, angle = 0f),
                fixed(3, PartType.TENNIS_BALL, 232f, 176f),
                fixed(4, PartType.ELECTRIC_FAN, 320f, 216f, angle = 0f, selfPowered = true),
                fixed(5, PartType.GOAL_BASKET, 512f, 120f),
                wall(6, 560f, 184f, width = 160f, angle = 90f),
            ),
            partsBin = mapOf(PartType.BOWLING_BALL to 1, PartType.WOOD_PLANK to 1),
            parParts = 1,
            hintStage1 = "Squeeze the Bellows with the Bowling Ball to push the Tennis Ball into the Fan's wind stream.",
            hintStage2Placements = listOf(
                BlueprintPlacement(PartType.BOWLING_BALL, 160f, 328f),
            ),
        ),

        // ================= CHAPTER 4: SPARKS & ROCKETS =================
        PuzzleDefinition(
            id = "4-1",
            chapter = 4,
            indexInChapter = 1,
            title = "Domino Circuit",
            backdrop = BackdropTheme.LAB,
            gravity = GravityPreset.EARTH,
            airPressure = AirPressurePreset.NORMAL,
            goalSpec = GoalSpec(GoalKind.ALL_LAMPS_LIT),
            goalSummary = "Domino Cascade to Switch",
            fixedParts = listOf(
                fixed(1, PartType.TENNIS_BALL, 184f, 264f),
                wall(2, 380f, 128f, width = 220f, angle = 0f),
                fixed(3, PartType.DOMINO, 320f, 160f),
                fixed(4, PartType.DOMINO, 356f, 160f),
                fixed(5, PartType.DOMINO, 392f, 160f),
                fixed(6, PartType.DOMINO, 428f, 160f),
                fixed(7, PartType.WALL_SWITCH, 464f, 156f, switchOn = false),
                fixed(8, PartType.WORKSHOP_LAMP, 600f, 320f),
            ),
            fixedConnectors = listOf(
                ConnectorEdge(1, ConnectorType.WIRE, 7, "wire", 8, "wire", locked = true),
            ),
            partsBin = mapOf(PartType.WOOD_PLANK to 2),
            parParts = 1,
            hintStage1 = "Roll the Tennis Ball into the Domino row so the last Domino toggles the Wall Switch.",
            hintStage2Placements = listOf(
                BlueprintPlacement(PartType.WOOD_PLANK, 224f, 176f, angleDeg = -15f),
            ),
        ),
        PuzzleDefinition(
            id = "4-2",
            chapter = 4,
            indexInChapter = 2,
            title = "Spring Punch",
            backdrop = BackdropTheme.LAB,
            gravity = GravityPreset.EARTH,
            airPressure = AirPressurePreset.NORMAL,
            goalSpec = GoalSpec(GoalKind.BALLS_IN_BASKET, requiredBasketCount = 1),
            goalSummary = "Punch Basketball into Basket",
            fixedParts = listOf(
                fixed(1, PartType.BOXING_GLOVE, 184f, 224f, flipped = false),
                wall(2, 264f, 192f, width = 88f, angle = 0f),
                fixed(3, PartType.BASKETBALL, 256f, 224f),
                fixed(4, PartType.GOAL_BASKET, 520f, 128f),
            ),
            partsBin = mapOf(PartType.TENNIS_BALL to 1, PartType.WOOD_PLANK to 1),
            parParts = 1,
            hintStage1 = "Drop the Tennis Ball onto the Boxing Glove to punch the Basketball across the lab.",
            hintStage2Placements = listOf(
                BlueprintPlacement(PartType.TENNIS_BALL, 184f, 384f),
            ),
        ),
        PuzzleDefinition(
            id = "4-3",
            chapter = 4,
            indexInChapter = 3,
            title = "Candle Rocket Launch",
            backdrop = BackdropTheme.LAB,
            gravity = GravityPreset.EARTH,
            airPressure = AirPressurePreset.NORMAL,
            goalSpec = GoalSpec(GoalKind.ALL_BALLOONS_POPPED),
            goalSummary = "Ignite Rocket to Pop Balloon",
            fixedParts = listOf(
                fixed(1, PartType.BOTTLE_ROCKET, 280f, 152f, angle = 0f),
                fixed(2, PartType.WALL_SWITCH, 280f, 448f),
                fixed(3, PartType.BALLOON, 280f, 368f),
            ),
            fixedConnectors = listOf(
                ConnectorEdge(1, ConnectorType.ROPE, 2, "rope", 3, "bottom", locked = true),
            ),
            partsBin = mapOf(PartType.CANDLE to 1, PartType.WOOD_PLANK to 1),
            parParts = 1,
            hintStage1 = "Place the lit Candle right next to the Bottle Rocket fuse to launch it straight up.",
            hintStage2Placements = listOf(
                BlueprintPlacement(PartType.CANDLE, 296f, 136f),
            ),
        ),
        PuzzleDefinition(
            id = "4-4",
            chapter = 4,
            indexInChapter = 4,
            title = "Fuse Rope Release",
            backdrop = BackdropTheme.LAB,
            gravity = GravityPreset.EARTH,
            airPressure = AirPressurePreset.NORMAL,
            goalSpec = GoalSpec(GoalKind.BALLS_IN_BASKET, requiredBasketCount = 1),
            goalSummary = "Burn Rope to Catapult Ball",
            fixedParts = listOf(
                fixed(1, PartType.WALL_SWITCH, 184f, 376f),
                fixed(2, PartType.PULLEY, 360f, 392f),
                fixed(3, PartType.WOOD_CRATE, 360f, 288f),
                fixed(4, PartType.SEESAW, 416f, 120f),
                fixed(5, PartType.BASKETBALL, 464f, 144f),
                fixed(6, PartType.GOAL_BASKET, 608f, 168f),
            ),
            fixedConnectors = listOf(
                ConnectorEdge(1, ConnectorType.ROPE, 1, "rope", 3, "top", pulleyIds = listOf(2), locked = true),
            ),
            partsBin = mapOf(PartType.CANDLE to 1),
            parParts = 1,
            hintStage1 = "Position the Candle flame beneath the horizontal rope segment to burn through it.",
            hintStage2Placements = listOf(
                BlueprintPlacement(PartType.CANDLE, 272f, 368f),
            ),
        ),
        PuzzleDefinition(
            id = "4-5",
            chapter = 4,
            indexInChapter = 5,
            title = "Rocket Crate Smash",
            backdrop = BackdropTheme.LAB,
            gravity = GravityPreset.EARTH,
            airPressure = AirPressurePreset.NORMAL,
            goalSpec = GoalSpec(GoalKind.BALLS_IN_BASKET, requiredBasketCount = 1),
            goalSummary = "Smash Crate & Dunk Ball",
            fixedParts = listOf(
                fixed(1, PartType.BOTTLE_ROCKET, 224f, 224f, angle = -90f),
                wall(6, 336f, 296f, width = 128f, angle = -15f),
                wall(2, 432f, 192f, width = 88f, angle = 0f),
                fixed(3, PartType.WOOD_CRATE, 448f, 222f),
                fixed(4, PartType.BASKETBALL, 304f, 344f),
                fixed(5, PartType.GOAL_BASKET, 520f, 128f),
            ),
            partsBin = mapOf(PartType.CANDLE to 1),
            parParts = 1,
            hintStage1 = "Light the sideways Bottle Rocket so it shatters the blocking Crate before the Basketball rolls down.",
            hintStage2Placements = listOf(
                BlueprintPlacement(PartType.CANDLE, 224f, 200f),
            ),
        ),
        PuzzleDefinition(
            id = "4-6",
            chapter = 4,
            indexInChapter = 6,
            title = "Hamster Generator",
            backdrop = BackdropTheme.LAB,
            gravity = GravityPreset.EARTH,
            airPressure = AirPressurePreset.NORMAL,
            goalSpec = GoalSpec(
                GoalKind.COMPOUND_AND,
                subGoals = listOf(
                    GoalSpec(GoalKind.ALL_LAMPS_LIT),
                    GoalSpec(GoalKind.BALLS_IN_BASKET, requiredBasketCount = 1),
                ),
            ),
            goalSummary = "Startle Hamster & Dunk Ball",
            fixedParts = listOf(
                fixed(1, PartType.BOWLING_BALL, 144f, 400f),
                fixed(2, PartType.HAMSTER_WHEEL, 296f, 208f),
                fixed(3, PartType.WORKSHOP_LAMP, 560f, 360f),
                fixed(4, PartType.GOAL_BASKET, 496f, 112f),
            ),
            fixedConnectors = listOf(
                ConnectorEdge(1, ConnectorType.WIRE, 2, "wire", 3, "wire", locked = true),
            ),
            partsBin = mapOf(PartType.WOOD_PLANK to 2),
            parParts = 2,
            hintStage1 = "Roll the Bowling Ball to bump the Hamster Wheel awake, then guide it into the Goal Basket.",
            hintStage2Placements = listOf(
                BlueprintPlacement(PartType.WOOD_PLANK, 192f, 296f, angleDeg = -30f),
                BlueprintPlacement(PartType.WOOD_PLANK, 376f, 168f, angleDeg = -15f),
            ),
        ),

        // ================= CHAPTER 5: MAD INVENTOR'S LAB =================
        PuzzleDefinition(
            id = "5-1",
            chapter = 5,
            indexInChapter = 1,
            title = "Moon Bounce",
            backdrop = BackdropTheme.LUNAR,
            gravity = GravityPreset.MOON,
            airPressure = AirPressurePreset.NORMAL,
            goalSpec = GoalSpec(GoalKind.BALLS_IN_BASKET, requiredBasketCount = 1),
            goalSummary = "Moon-Gravity Dunk",
            fixedParts = listOf(
                fixed(1, PartType.BASKETBALL, 160f, 408f),
                wall(2, 360f, 152f, width = 220f, angle = 90f),
                fixed(3, PartType.GOAL_BASKET, 560f, 216f),
            ),
            partsBin = mapOf(PartType.TRAMPOLINE to 1, PartType.WOOD_PLANK to 1),
            parParts = 1,
            hintStage1 = "In 0.38x Moon gravity, a single angled Trampoline vaults the Basketball cleanly over the tall barrier.",
            hintStage2Placements = listOf(
                BlueprintPlacement(PartType.TRAMPOLINE, 168f, 144f, angleDeg = -15f),
            ),
        ),
        PuzzleDefinition(
            id = "5-2",
            chapter = 5,
            indexInChapter = 2,
            title = "Heavy Gravity Catapult",
            backdrop = BackdropTheme.LUNAR,
            gravity = GravityPreset.HEAVY,
            airPressure = AirPressurePreset.NORMAL,
            goalSpec = GoalSpec(GoalKind.BALLS_IN_BASKET, requiredBasketCount = 1),
            goalSummary = "Heavy-Drop Seesaw Shot",
            fixedParts = listOf(
                fixed(1, PartType.SEESAW, 312f, 120f),
                fixed(2, PartType.TENNIS_BALL, 360f, 140f),
                wall(3, 440f, 112f, width = 140f, angle = 90f),
                fixed(4, PartType.GOAL_BASKET, 512f, 240f),
                wall(5, 560f, 264f, width = 140f, angle = 90f),
            ),
            partsBin = mapOf(PartType.BASKETBALL to 1, PartType.WOOD_PLANK to 1),
            parParts = 1,
            hintStage1 = "1.45x Heavy gravity gives even the Basketball enough punch on the Seesaw left arm.",
            hintStage2Placements = listOf(
                BlueprintPlacement(PartType.BASKETBALL, 264f, 376f),
            ),
        ),
        PuzzleDefinition(
            id = "5-3",
            chapter = 5,
            indexInChapter = 3,
            title = "Dense-Air Balloon Express",
            backdrop = BackdropTheme.LUNAR,
            gravity = GravityPreset.EARTH,
            airPressure = AirPressurePreset.DENSE,
            goalSpec = GoalSpec(GoalKind.ALL_BALLOONS_POPPED),
            goalSummary = "Pop Both Balloons",
            fixedParts = listOf(
                fixed(1, PartType.BALLOON, 192f, 104f),
                fixed(2, PartType.BALLOON, 240f, 144f),
                wall(3, 216f, 368f, width = 200f, angle = 0f),
                fixed(4, PartType.ELECTRIC_MOTOR, 128f, 112f),
                fixed(5, PartType.SPIKE_STRIP, 480f, 448f),
            ),
            partsBin = mapOf(PartType.ELECTRIC_FAN to 1, PartType.FAN_BELT to 1),
            parParts = 2,
            hintStage1 = "Place an Electric Fan blowing right and belt it to the Motor to sweep both rising Balloons into the Spikes.",
            hintStage2Placements = listOf(
                BlueprintPlacement(PartType.ELECTRIC_FAN, 128f, 224f, angleDeg = 0f, tag = "fan"),
            ),
            hintStage2Connectors = listOf(
                BlueprintConnectorHint(ConnectorType.FAN_BELT, "fixed:4", "belt", "tag:fan", "belt"),
            ),
        ),
        PuzzleDefinition(
            id = "5-4",
            chapter = 5,
            indexInChapter = 4,
            title = "Thin-Air Rocket Arc",
            backdrop = BackdropTheme.LUNAR,
            gravity = GravityPreset.MOON,
            airPressure = AirPressurePreset.THIN,
            goalSpec = GoalSpec(GoalKind.ALL_BALLOONS_POPPED),
            goalSummary = "Pop High Lunar Balloon",
            fixedParts = listOf(
                fixed(1, PartType.BOTTLE_ROCKET, 176f, 128f, angle = -45f),
                fixed(2, PartType.WALL_SWITCH, 464f, 296f),
                fixed(3, PartType.BALLOON, 464f, 416f),
            ),
            fixedConnectors = listOf(
                ConnectorEdge(1, ConnectorType.ROPE, 2, "rope", 3, "bottom", locked = true),
            ),
            partsBin = mapOf(PartType.CANDLE to 1, PartType.WOOD_PLANK to 1),
            parParts = 1,
            hintStage1 = "Ignite the 45-degree Bottle Rocket with the Candle so its lunar arc strikes the tethered Balloon.",
            hintStage2Placements = listOf(
                BlueprintPlacement(PartType.CANDLE, 176f, 104f),
            ),
        ),
        PuzzleDefinition(
            id = "5-5",
            chapter = 5,
            indexInChapter = 5,
            title = "Zero-G Air Hockey",
            backdrop = BackdropTheme.LUNAR,
            gravity = GravityPreset.ZERO_G,
            airPressure = AirPressurePreset.NORMAL,
            goalSpec = GoalSpec(GoalKind.BALLS_IN_BASKET, requiredBasketCount = 1),
            goalSummary = "Deflect Zero-G Ball to Basket",
            fixedParts = listOf(
                fixed(1, PartType.ELECTRIC_MOTOR, 136f, 152f),
                fixed(2, PartType.ELECTRIC_FAN, 136f, 280f, angle = 0f),
                fixed(3, PartType.TENNIS_BALL, 232f, 280f),
                fixed(4, PartType.GOAL_BASKET, 448f, 112f),
            ),
            partsBin = mapOf(PartType.FAN_BELT to 1, PartType.WOOD_PLANK to 1),
            parParts = 2,
            hintStage1 = "Belt the Motor to the Fan, then angle a Wood Plank at -45 deg to bank the Zero-G Tennis Ball down.",
            hintStage2Placements = listOf(
                BlueprintPlacement(PartType.WOOD_PLANK, 448f, 280f, angleDeg = -45f),
            ),
            hintStage2Connectors = listOf(
                BlueprintConnectorHint(ConnectorType.FAN_BELT, "fixed:1", "belt", "fixed:2", "belt"),
            ),
        ),
        PuzzleDefinition(
            id = "5-6",
            chapter = 5,
            indexInChapter = 6,
            title = "The Grand Contraption",
            backdrop = BackdropTheme.LUNAR,
            gravity = GravityPreset.MOON,
            airPressure = AirPressurePreset.NORMAL,
            goalSpec = GoalSpec(
                GoalKind.COMPOUND_AND,
                subGoals = listOf(
                    GoalSpec(GoalKind.ALL_LAMPS_LIT),
                    GoalSpec(GoalKind.BALLS_IN_BASKET, requiredBasketCount = 1),
                    GoalSpec(GoalKind.ALL_BALLOONS_POPPED),
                ),
            ),
            goalSummary = "Lamp + Basket + Balloon Finale",
            fixedParts = listOf(
                fixed(1, PartType.TENNIS_BALL, 144f, 384f),
                wall(2, 296f, 232f, width = 180f, angle = 0f),
                fixed(3, PartType.DOMINO, 240f, 264f),
                fixed(4, PartType.DOMINO, 276f, 264f),
                fixed(5, PartType.WALL_SWITCH, 308f, 260f, switchOn = false),
                fixed(6, PartType.WORKSHOP_LAMP, 280f, 416f),
                fixed(7, PartType.ELECTRIC_MOTOR, 456f, 104f),
                fixed(8, PartType.CONVEYOR_BELT, 456f, 216f),
                fixed(9, PartType.BASKETBALL, 424f, 304f),
                fixed(10, PartType.GOAL_BASKET, 624f, 136f),
                fixed(11, PartType.BOTTLE_ROCKET, 672f, 208f, angle = 0f),
                fixed(12, PartType.WALL_SWITCH, 672f, 448f),
                fixed(13, PartType.BALLOON, 672f, 368f),
            ),
            fixedConnectors = listOf(
                ConnectorEdge(1, ConnectorType.WIRE, 5, "wire", 6, "wire", locked = true),
                ConnectorEdge(2, ConnectorType.WIRE, 5, "wire", 7, "wire", locked = true),
                ConnectorEdge(3, ConnectorType.ROPE, 12, "rope", 13, "bottom", locked = true),
            ),
            partsBin = mapOf(
                PartType.WOOD_PLANK to 1,
                PartType.FAN_BELT to 1,
                PartType.CANDLE to 1,
            ),
            parParts = 3,
            hintStage1 = "Roll the Tennis Ball into the Dominoes, belt the Motor to the Conveyor, and light the Rocket with the Candle.",
            hintStage2Placements = listOf(
                BlueprintPlacement(PartType.WOOD_PLANK, 184f, 296f, angleDeg = -30f),
                BlueprintPlacement(PartType.CANDLE, 688f, 192f),
            ),
            hintStage2Connectors = listOf(
                BlueprintConnectorHint(ConnectorType.FAN_BELT, "fixed:7", "belt", "fixed:8", "belt"),
            ),
        ),
    )

    private fun buildTemplateChainReaction(): WorkshopBlueprint {
        val parts = listOf(
            PlacedPart(101, PartType.BOWLING_BALL, 184f, 392f),
            PlacedPart(102, PartType.SEESAW, 232f, 120f),
            PlacedPart(103, PartType.TENNIS_BALL, 280f, 144f),
            PlacedPart(104, PartType.TRAMPOLINE, 400f, 120f, angleDeg = -15f),
            PlacedPart(105, PartType.GOAL_BASKET, 584f, 152f),
        )
        return WorkshopBlueprint(
            parts = parts,
            connectors = emptyList(),
            nextPartId = 106,
            nextConnectorId = 100,
            gravity = GravityPreset.EARTH,
            airPressure = AirPressurePreset.NORMAL,
            backdrop = BackdropTheme.WOOD,
        )
    }

    private fun buildTemplateClockworkBlower(): WorkshopBlueprint {
        val parts = listOf(
            PlacedPart(101, PartType.ELECTRIC_MOTOR, 144f, 120f),
            PlacedPart(102, PartType.BRASS_GEAR, 256f, 120f),
            PlacedPart(103, PartType.BRASS_GEAR, 304f, 120f),
            PlacedPart(104, PartType.ELECTRIC_FAN, 144f, 264f, angleDeg = 0f),
            PlacedPart(105, PartType.BALLOON, 264f, 160f),
            PlacedPart(106, PartType.SPIKE_STRIP, 520f, 448f),
        )
        val conns = listOf(
            ConnectorEdge(101, ConnectorType.FAN_BELT, 101, "belt", 104, "belt"),
            ConnectorEdge(102, ConnectorType.FAN_BELT, 101, "belt", 102, "belt"),
        )
        return WorkshopBlueprint(
            parts = parts,
            connectors = conns,
            nextPartId = 107,
            nextConnectorId = 103,
            gravity = GravityPreset.EARTH,
            airPressure = AirPressurePreset.DENSE,
            backdrop = BackdropTheme.CLOCKWORK,
        )
    }

    private fun buildTemplateZeroGRocket(): WorkshopBlueprint {
        val parts = listOf(
            PlacedPart(101, PartType.CANDLE, 176f, 120f),
            PlacedPart(102, PartType.BOTTLE_ROCKET, 176f, 144f, angleDeg = -45f),
            PlacedPart(103, PartType.WOOD_CRATE, 448f, 344f),
            PlacedPart(104, PartType.TENNIS_BALL, 504f, 344f),
            PlacedPart(105, PartType.GOAL_BASKET, 648f, 344f),
        )
        return WorkshopBlueprint(
            parts = parts,
            connectors = emptyList(),
            nextPartId = 106,
            nextConnectorId = 100,
            gravity = GravityPreset.ZERO_G,
            airPressure = AirPressurePreset.NORMAL,
            backdrop = BackdropTheme.LUNAR,
        )
    }
}
