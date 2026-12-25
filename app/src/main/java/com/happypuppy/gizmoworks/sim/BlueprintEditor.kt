package com.happypuppy.gizmoworks.sim

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Pure-Kotlin blueprint editing state, snap-grid, Tap-to-Connect wiring validator,
 * parts-bin accounting, and 20-step Undo/Redo stack.
 */
class BlueprintEditor {
    val parts = ArrayList<PlacedPart>(32)
    val connectors = ArrayList<ConnectorEdge>(16)

    var nextPartId: Int = 100
    var nextConnectorId: Int = 100
    var selectedPartId: Int? = null
    var snapGridEnabled: Boolean = true
    var isSandbox: Boolean = false

    var gravity: GravityPreset = GravityPreset.EARTH
        set(value) {
            if (field != value) {
                field = value
                revision++
            }
        }
    var airPressure: AirPressurePreset = AirPressurePreset.NORMAL
        set(value) {
            if (field != value) {
                field = value
                revision++
            }
        }
    var backdrop: BackdropTheme = BackdropTheme.WOOD

    var revision: Long = 0L
        private set

    private val initialPartsBin = LinkedHashMap<PartType, Int>()
    private val undoStack = ArrayDeque<BlueprintMemento>(WorkshopConstants.MAX_UNDO_STEPS + 1)
    private val redoStack = ArrayDeque<BlueprintMemento>(WorkshopConstants.MAX_UNDO_STEPS + 1)

    // Tap-to-Connect interactive state
    var pendingWireType: ConnectorType? = null
        private set
    var pendingFromPartId: Int? = null
        private set
    var pendingFromSocket: String? = null
        private set
    val pendingPulleyIds = ArrayList<Int>(4)

    data class BlueprintMemento(
        val parts: List<PlacedPart>,
        val connectors: List<ConnectorEdge>,
        val nextPartId: Int,
        val nextConnectorId: Int,
        val selectedPartId: Int?,
    )

    fun loadPuzzle(puzzle: PuzzleDefinition) {
        isSandbox = false
        parts.clear()
        connectors.clear()
        undoStack.clear()
        redoStack.clear()
        cancelWiring()

        initialPartsBin.clear()
        initialPartsBin.putAll(puzzle.partsBin)

        for (fp in puzzle.fixedParts) {
            parts.add(fp.copyBlueprint())
        }
        for (fc in puzzle.fixedConnectors) {
            connectors.add(fc.copyBlueprint())
        }

        nextPartId = (parts.maxOfOrNull { it.id } ?: 99) + 1
        nextConnectorId = (connectors.maxOfOrNull { it.id } ?: 99) + 1
        selectedPartId = null
        gravity = puzzle.gravity
        airPressure = puzzle.airPressure
        backdrop = puzzle.backdrop
        revision++
    }

    fun loadSandbox(blueprint: WorkshopBlueprint? = null) {
        isSandbox = true
        parts.clear()
        connectors.clear()
        undoStack.clear()
        redoStack.clear()
        cancelWiring()
        initialPartsBin.clear()

        if (blueprint != null) {
            for (p in blueprint.parts) parts.add(p.copyBlueprint())
            for (c in blueprint.connectors) connectors.add(c.copyBlueprint())
            nextPartId = maxOf(blueprint.nextPartId, (parts.maxOfOrNull { it.id } ?: 99) + 1)
            nextConnectorId = maxOf(blueprint.nextConnectorId, (connectors.maxOfOrNull { it.id } ?: 99) + 1)
            gravity = blueprint.gravity
            airPressure = blueprint.airPressure
            backdrop = blueprint.backdrop
        } else {
            nextPartId = 100
            nextConnectorId = 100
            gravity = GravityPreset.EARTH
            airPressure = AirPressurePreset.NORMAL
            backdrop = BackdropTheme.WOOD
        }
        selectedPartId = null
        revision++
    }

    fun snapshotBlueprint(): WorkshopBlueprint = WorkshopBlueprint(
        parts = parts.map { it.copyBlueprint() },
        connectors = connectors.map { it.copyBlueprint() },
        nextPartId = nextPartId,
        nextConnectorId = nextConnectorId,
        gravity = gravity,
        airPressure = airPressure,
        backdrop = backdrop,
    )

    fun binCountRemaining(type: PartType): Int {
        if (isSandbox) return 99
        val initial = initialPartsBin[type] ?: 0
        val used = if (type.isConnectorTool) {
            val connType = type.connectorToolType
            connectors.count { !it.locked && it.type == connType }
        } else {
            parts.count { !it.locked && it.type == type }
        }
        return (initial - used).coerceAtLeast(0)
    }

    fun availableBinEntries(): List<Pair<PartType, Int>> {
        return if (isSandbox) {
            PartType.SANDBOX_PARTS.map { it to 99 }
        } else {
            initialPartsBin.entries.map { it.key to binCountRemaining(it.key) }
        }
    }

    /**
     * Zero-allocation parts dock population for the render & hit-test paths.
     */
    fun fillDockEntries(
        outTypes: Array<PartType?>,
        outCounts: IntArray,
        sandboxPage: Int = 0,
    ): Int {
        if (isSandbox) {
            val all = PartType.SANDBOX_PARTS
            val perPage = 10
            val start = (sandboxPage * perPage).coerceIn(0, (all.size - 1).coerceAtLeast(0))
            val end = (start + perPage).coerceAtMost(all.size)
            var count = 0
            for (i in start until end) {
                if (count >= outTypes.size) break
                outTypes[count] = all[i]
                outCounts[count] = 99
                count++
            }
            for (i in count until outTypes.size) {
                outTypes[i] = null
                outCounts[i] = 0
            }
            return count
        } else {
            var count = 0
            for (entry in initialPartsBin.entries) {
                if (count >= outTypes.size) break
                outTypes[count] = entry.key
                outCounts[count] = binCountRemaining(entry.key)
                count++
            }
            for (i in count until outTypes.size) {
                outTypes[i] = null
                outCounts[i] = 0
            }
            return count
        }
    }

    fun editablePartsPlacedCount(): Int =
        parts.count { !it.locked } + connectors.count { !it.locked }

    fun canUndo(): Boolean = undoStack.isNotEmpty()
    fun canRedo(): Boolean = redoStack.isNotEmpty()

    fun pushUndoCheckpoint() {
        undoStack.addLast(captureMemento())
        while (undoStack.size > WorkshopConstants.MAX_UNDO_STEPS) {
            undoStack.removeFirst()
        }
        redoStack.clear()
    }

    fun undo(): Boolean {
        if (undoStack.isEmpty()) return false
        redoStack.addLast(captureMemento())
        restoreMemento(undoStack.removeLast())
        cancelWiring()
        return true
    }

    fun redo(): Boolean {
        if (redoStack.isEmpty()) return false
        undoStack.addLast(captureMemento())
        restoreMemento(redoStack.removeLast())
        cancelWiring()
        return true
    }

    private fun captureMemento(): BlueprintMemento = BlueprintMemento(
        parts = parts.map { it.copyBlueprint() },
        connectors = connectors.map { it.copyBlueprint() },
        nextPartId = nextPartId,
        nextConnectorId = nextConnectorId,
        selectedPartId = selectedPartId,
    )

    private fun restoreMemento(m: BlueprintMemento) {
        parts.clear()
        for (p in m.parts) parts.add(p.copyBlueprint())
        connectors.clear()
        for (c in m.connectors) connectors.add(c.copyBlueprint())
        nextPartId = m.nextPartId
        nextConnectorId = m.nextConnectorId
        selectedPartId = m.selectedPartId
        revision++
    }

    fun snapAndClampPosition(type: PartType, rawX: Float, rawY: Float): Pair<Float, Float> {
        var x = rawX
        var y = rawY
        if (snapGridEnabled) {
            val g = WorkshopConstants.SNAP_GRID_SIZE
            x = (x / g).roundToInt() * g
            y = (y / g).roundToInt() * g
        }
        val hw = if (type.isCircle) type.radius else type.width * 0.5f
        val hh = if (type.isCircle) type.radius else type.height * 0.5f
        val clampedX = x.coerceIn(WorkshopConstants.PLAYFIELD_LEFT + hw, WorkshopConstants.PLAYFIELD_RIGHT - hw)
        val clampedY = y.coerceIn(WorkshopConstants.PLAYFIELD_BOTTOM + hh, WorkshopConstants.PLAYFIELD_TOP - hh)
        return clampedX to clampedY
    }

    fun addPart(type: PartType, rawX: Float, rawY: Float, angleDeg: Float = 0f, flipped: Boolean = false, recordUndo: Boolean = true): PlacedPart? {
        if (type.isConnectorTool) return null
        if (!isSandbox && binCountRemaining(type) <= 0) return null
        if (recordUndo) pushUndoCheckpoint()

        val (cx, cy) = snapAndClampPosition(type, rawX, rawY)
        val clampedAngle = clampAngle(type, angleDeg)
        val part = PlacedPart(
            id = nextPartId++,
            type = type,
            x = cx,
            y = cy,
            angleDeg = clampedAngle,
            flipped = flipped,
            locked = false,
        )
        parts.add(part)
        selectedPartId = part.id
        revision++
        return part
    }

    fun movePart(partId: Int, rawX: Float, rawY: Float, applySnap: Boolean = snapGridEnabled): Boolean {
        val part = parts.firstOrNull { it.id == partId && !it.locked } ?: return false
        var x = rawX
        var y = rawY
        if (applySnap) {
            val g = WorkshopConstants.SNAP_GRID_SIZE
            x = (x / g).roundToInt() * g
            y = (y / g).roundToInt() * g
        }
        val hw = if (part.type.isCircle) part.type.radius else part.effectiveWidth * 0.5f
        val hh = if (part.type.isCircle) part.type.radius else part.effectiveHeight * 0.5f
        val newX = x.coerceIn(WorkshopConstants.PLAYFIELD_LEFT + hw, WorkshopConstants.PLAYFIELD_RIGHT - hw)
        val newY = y.coerceIn(WorkshopConstants.PLAYFIELD_BOTTOM + hh, WorkshopConstants.PLAYFIELD_TOP - hh)
        if (newX != part.x || newY != part.y) {
            part.x = newX
            part.y = newY
            refreshConnectorLengthsForPart(partId)
            revision++
        }
        return true
    }

    fun nudgeSelected(dx: Float, dy: Float): Boolean {
        val id = selectedPartId ?: return false
        val part = parts.firstOrNull { it.id == id && !it.locked } ?: return false
        pushUndoCheckpoint()
        return movePart(id, part.x + dx, part.y + dy, applySnap = false)
    }

    fun rotateSelected(deltaDeg: Float): Boolean {
        val id = selectedPartId ?: return false
        val part = parts.firstOrNull { it.id == id && !it.locked } ?: return false
        if (!part.type.rotatable) return false
        pushUndoCheckpoint()
        val next = part.angleDeg + deltaDeg
        part.angleDeg = wrapOrClampAngle(part.type, next)
        refreshConnectorLengthsForPart(id)
        revision++
        return true
    }

    fun flipSelected(): Boolean {
        val id = selectedPartId ?: return false
        val part = parts.firstOrNull { it.id == id && !it.locked } ?: return false
        if (!part.type.flippable) return false
        pushUndoCheckpoint()
        part.flipped = !part.flipped
        revision++
        return true
    }

    fun deleteSelected(): Boolean {
        val id = selectedPartId ?: return false
        return deletePart(id)
    }

    fun deletePart(partId: Int): Boolean {
        val part = parts.firstOrNull { it.id == partId && !it.locked } ?: return false
        pushUndoCheckpoint()
        parts.remove(part)
        connectors.removeAll { it.fromPartId == partId || it.toPartId == partId || partId in it.pulleyIds }
        if (selectedPartId == partId) selectedPartId = null
        revision++
        return true
    }

    fun selectedPart(): PlacedPart? = selectedPartId?.let { id -> parts.firstOrNull { it.id == id } }

    fun findPartAt(wx: Float, wy: Float, preferEditable: Boolean = true): PlacedPart? {
        if (preferEditable) {
            for (i in parts.lastIndex downTo 0) {
                val p = parts[i]
                if (!p.locked && isPointInsidePartHitBox(p, wx, wy)) return p
            }
        }
        for (i in parts.lastIndex downTo 0) {
            val p = parts[i]
            if ((!preferEditable || p.locked) && isPointInsidePartHitBox(p, wx, wy)) return p
        }
        return null
    }

    private fun isPointInsidePartHitBox(p: PlacedPart, wx: Float, wy: Float): Boolean {
        val dx = wx - p.x
        val dy = wy - p.y
        if (p.type.isCircle) {
            val r = maxOf(24f, p.type.radius + 8f)
            return dx * dx + dy * dy <= r * r
        }
        val rad = p.angleDeg * (PI.toFloat() / 180f)
        val c = cos(rad)
        val s = sin(rad)
        val lx = dx * c + dy * s
        val ly = -dx * s + dy * c
        val halfW = maxOf(24f, p.effectiveWidth * 0.5f + 6f)
        val halfH = maxOf(24f, p.effectiveHeight * 0.5f + 6f)
        return abs(lx) <= halfW && abs(ly) <= halfH
    }

    // --- Tap-to-Connect Wiring ---

    fun startWiring(connectorType: ConnectorType, initialPartId: Int? = null): Boolean {
        val toolType = when (connectorType) {
            ConnectorType.ROPE -> PartType.ROPE
            ConnectorType.FAN_BELT -> PartType.FAN_BELT
            ConnectorType.WIRE -> null
        }
        if (toolType != null && !isSandbox && binCountRemaining(toolType) <= 0) return false
        pendingWireType = connectorType
        pendingFromPartId = null
        pendingFromSocket = null
        pendingPulleyIds.clear()

        if (initialPartId != null) {
            val part = parts.firstOrNull { it.id == initialPartId }
            val sock = part?.type?.sockets?.firstOrNull { socketMatchesConnector(it.type, connectorType) }
            if (part != null && sock != null) {
                pendingFromPartId = part.id
                pendingFromSocket = sock.name
            }
        }
        return true
    }

    fun cancelWiring() {
        pendingWireType = null
        pendingFromPartId = null
        pendingFromSocket = null
        pendingPulleyIds.clear()
    }

    fun isWiringActive(): Boolean = pendingWireType != null

    fun compatibleTargetPartIds(): Set<Int> {
        val result = HashSet<Int>()
        fillCompatibleTargetPartIds(result)
        return result
    }

    fun fillCompatibleTargetPartIds(out: MutableSet<Int>) {
        out.clear()
        val wireType = pendingWireType ?: return
        val fromId = pendingFromPartId
        val srcPart = if (fromId != null) parts.firstOrNull { it.id == fromId } else null
        for (p in parts) {
            if (p.id == fromId) continue
            if (fromId != null && wireType == ConnectorType.ROPE && p.type == PartType.PULLEY && p.id !in pendingPulleyIds) {
                out.add(p.id)
                continue
            }
            var hasSocket = false
            for (sock in p.type.sockets) {
                if (socketMatchesConnector(sock.type, wireType)) {
                    hasSocket = true
                    break
                }
            }
            if (!hasSocket) continue
            if (fromId != null && wireType == ConnectorType.FAN_BELT) {
                val src = srcPart ?: continue
                if (hypot(p.x - src.x, p.y - src.y) > WorkshopConstants.MAX_FAN_BELT_DIST) continue
            }
            if (fromId != null && wireType == ConnectorType.WIRE && !isValidWirePair(srcPart?.type, p.type)) {
                continue
            }
            out.add(p.id)
        }
    }

    fun tapPartForWiring(partId: Int, tapX: Float = 0f, tapY: Float = 0f): ConnectorEdge? {
        val wireType = pendingWireType ?: return null
        val target = parts.firstOrNull { it.id == partId } ?: return null

        val fromId = pendingFromPartId
        if (fromId == null) {
            val sock = nearestCompatibleSocket(target, wireType, tapX, tapY) ?: return null
            pendingFromPartId = target.id
            pendingFromSocket = sock.name
            return null
        }

        if (target.id == fromId) {
            cancelWiring()
            return null
        }

        if (wireType == ConnectorType.ROPE && target.type == PartType.PULLEY && target.id !in pendingPulleyIds) {
            pendingPulleyIds.add(target.id)
            return null
        }

        val toSock = nearestCompatibleSocket(target, wireType, tapX, tapY) ?: return null
        val edge = addConnector(
            type = wireType,
            fromPartId = fromId,
            fromSocket = pendingFromSocket ?: "belt",
            toPartId = target.id,
            toSocket = toSock.name,
            pulleyIds = pendingPulleyIds.toList(),
        )
        cancelWiring()
        return edge
    }

    fun addConnector(
        type: ConnectorType,
        fromPartId: Int,
        fromSocket: String,
        toPartId: Int,
        toSocket: String,
        pulleyIds: List<Int> = emptyList(),
        locked: Boolean = false,
        recordUndo: Boolean = true,
    ): ConnectorEdge? {
        if (fromPartId == toPartId) return null
        val a = parts.firstOrNull { it.id == fromPartId } ?: return null
        val b = parts.firstOrNull { it.id == toPartId } ?: return null

        val toolType = when (type) {
            ConnectorType.ROPE -> PartType.ROPE
            ConnectorType.FAN_BELT -> PartType.FAN_BELT
            ConnectorType.WIRE -> null
        }
        if (!locked && toolType != null && !isSandbox && binCountRemaining(toolType) <= 0) return null

        if (type == ConnectorType.FAN_BELT && hypot(b.x - a.x, b.y - a.y) > WorkshopConstants.MAX_FAN_BELT_DIST) {
            return null
        }
        if (type == ConnectorType.WIRE && !isValidWirePair(a.type, b.type)) {
            return null
        }

        // Prevent duplicate connector between exact same endpoints/type
        val duplicate = connectors.any {
            it.type == type &&
                ((it.fromPartId == fromPartId && it.toPartId == toPartId) ||
                    (it.fromPartId == toPartId && it.toPartId == fromPartId))
        }
        if (duplicate) return null

        if (recordUndo && !locked) pushUndoCheckpoint()

        val byId = parts.associateBy { it.id }
        val edge = ConnectorEdge(
            id = nextConnectorId++,
            type = type,
            fromPartId = fromPartId,
            fromSocket = fromSocket,
            toPartId = toPartId,
            toSocket = toSocket,
            pulleyIds = pulleyIds.toList(),
            locked = locked,
        )
        edge.restLength = ConnectorGraph.computePolylineLength(edge, byId).coerceAtLeast(16f)
        connectors.add(edge)
        revision++
        return edge
    }

    private fun refreshConnectorLengthsForPart(partId: Int) {
        val byId = parts.associateBy { it.id }
        for (edge in connectors) {
            if (edge.fromPartId == partId || edge.toPartId == partId || partId in edge.pulleyIds) {
                edge.restLength = ConnectorGraph.computePolylineLength(edge, byId).coerceAtLeast(16f)
            }
        }
    }

    private fun nearestCompatibleSocket(part: PlacedPart, wireType: ConnectorType, wx: Float, wy: Float): SocketDef? {
        val compat = part.type.sockets.filter { socketMatchesConnector(it.type, wireType) }
        if (compat.isEmpty()) return null
        if (compat.size == 1 || (wx == 0f && wy == 0f)) return compat.first()
        return compat.minByOrNull { sock ->
            val pos = part.socketWorldPos(sock.name)
            hypot(pos.first - wx, pos.second - wy)
        }
    }

    private fun socketMatchesConnector(sockType: SocketType, connType: ConnectorType): Boolean = when (connType) {
        ConnectorType.ROPE -> sockType == SocketType.ROPE_SOCKET
        ConnectorType.FAN_BELT -> sockType == SocketType.BELT_SOCKET
        ConnectorType.WIRE -> sockType == SocketType.WIRE_SOCKET
    }

    private fun isValidWirePair(a: PartType?, b: PartType?): Boolean {
        if (a == null || b == null) return false
        if (a == PartType.WALL_SWITCH || b == PartType.WALL_SWITCH) return true
        val hasLamp = a == PartType.WORKSHOP_LAMP || b == PartType.WORKSHOP_LAMP
        if (!hasLamp) return false
        val other = if (a == PartType.WORKSHOP_LAMP) b else a
        return other == PartType.HAMSTER_WHEEL || other == PartType.ELECTRIC_MOTOR
    }

    private fun clampAngle(type: PartType, angle: Float): Float =
        wrapOrClampAngle(type, angle)

    private fun wrapOrClampAngle(type: PartType, angle: Float): Float {
        if (!type.rotatable) return 0f
        if (type == PartType.ELECTRIC_FAN) {
            var a = angle % 360f
            if (a < 0f) a += 360f
            return a
        }
        if (type == PartType.BOTTLE_ROCKET) {
            var a = angle
            while (a > 135f) a -= 360f
            while (a < -180f) a += 360f
            return a
        }
        return angle.coerceIn(type.minAngle, type.maxAngle)
    }
}
