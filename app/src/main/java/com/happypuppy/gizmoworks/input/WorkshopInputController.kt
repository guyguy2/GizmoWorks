package com.happypuppy.gizmoworks.input

import com.badlogic.gdx.Input
import com.badlogic.gdx.InputAdapter
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.utils.viewport.ExtendViewport
import com.happypuppy.gizmoworks.sim.ConnectorType
import com.happypuppy.gizmoworks.sim.ContraptionEngine
import com.happypuppy.gizmoworks.sim.GamePhase
import com.happypuppy.gizmoworks.sim.PartType
import com.happypuppy.gizmoworks.sim.WorkshopConstants
import com.happypuppy.gizmoworks.ui.ActiveSheet
import com.happypuppy.gizmoworks.ui.WorkshopHudAndModals
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Multi-touch pointer-isolated Workshop Input Controller + Hardware Keyboard Shortcuts.
 * Implements:
 * - Strict modal overlay input isolation
 * - +44u upward thumb drag offset with anchor crosshair
 * - Auto-collapsing Right Parts Dock (152u -> 36u edge tab) during playfield drags
 * - Tap-to-Connect socket wiring (ROPE via optional Pulleys, FAN_BELT, WIRE)
 * - 2-finger pinch-zoom (1.0x..2.0x) and pan clamped to playfield
 */
class WorkshopInputController(
    private val uiViewport: ExtendViewport,
    private val worldViewport: ExtendViewport,
    private val worldCam: OrthographicCamera,
    private val engine: ContraptionEngine,
    private val hudAndModals: WorkshopHudAndModals,
    private val onPlaySound: (String) -> Unit,
    private val onBackPressed: () -> Unit,
) : InputAdapter() {

    private val tmpUi = Vector2()
    private val tmpWorld = Vector2()

    private var activePointer: Int = -1
    private var secondPointer: Int = -1
    private val pointerUiX = FloatArray(10)
    private val pointerUiY = FloatArray(10)

    private var draggingPartId: Int? = null
    private var draggingFromBinType: PartType? = null
    private var dragMovedPastSlop: Boolean = false
    private var dragStartWorldX: Float = 0f
    private var dragStartWorldY: Float = 0f
    private var dragCheckpointPushed: Boolean = false

    var dragAnchorWorldX: Float? = null
        private set
    var dragAnchorWorldY: Float? = null
        private set
    var rubberBandWorldX: Float? = null
        private set
    var rubberBandWorldY: Float? = null
        private set

    var isDockCollapsed: Boolean = false
        private set

    var cameraZoom: Float = 1.0f
        private set
    private var pinchPrevDist: Float = 0f
    private var pinchPrevMidX: Float = 0f
    private var pinchPrevMidY: Float = 0f
    private var ctrlHeld: Boolean = false

    fun clearActivePointers() {
        activePointer = -1
        secondPointer = -1
        draggingPartId = null
        draggingFromBinType = null
        dragAnchorWorldX = null
        dragAnchorWorldY = null
        rubberBandWorldX = null
        rubberBandWorldY = null
        isDockCollapsed = false
        hudAndModals.dockCollapsed = false
        hudAndModals.setPressedUiPoint(null, null)
    }

    fun resetCameraFit() {
        cameraZoom = 1.0f
        worldCam.zoom = 1.0f
        val fitX = hudAndModals.playfieldFitCameraX(worldViewport.worldWidth)
        val fitY = hudAndModals.playfieldFitCameraY(worldViewport.worldHeight)
        worldCam.position.set(fitX, fitY, 0f)
        worldCam.update()
        hudAndModals.isZoomed = false
    }

    private fun unprojectUi(screenX: Int, screenY: Int): Pair<Float, Float> {
        tmpUi.set(screenX.toFloat(), screenY.toFloat())
        uiViewport.unproject(tmpUi)
        return tmpUi.x to tmpUi.y
    }

    private fun unprojectWorld(screenX: Int, screenY: Int): Pair<Float, Float> {
        tmpWorld.set(screenX.toFloat(), screenY.toFloat())
        worldViewport.unproject(tmpWorld)
        return tmpWorld.x to tmpWorld.y
    }

    override fun touchDown(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
        val (ux, uy) = unprojectUi(screenX, screenY)
        if (pointer in 0..9) {
            pointerUiX[pointer] = ux
            pointerUiY[pointer] = uy
        }

        // 1. Modals & non-workshop phases consume all input cleanly
        if (hudAndModals.isModalBlocking() || !isWorkshopPhase()) {
            hudAndModals.setPressedUiPoint(ux, uy)
            hudAndModals.handleTap(ux, uy)
            return true
        }

        // 2. Second finger initiates pinch-zoom / pan
        if (activePointer != -1 && pointer != activePointer && secondPointer == -1) {
            secondPointer = pointer
            draggingPartId = null
            draggingFromBinType = null
            dragAnchorWorldX = null
            dragAnchorWorldY = null
            isDockCollapsed = false
            hudAndModals.dockCollapsed = false
            hudAndModals.setPressedUiPoint(null, null)
            pinchPrevDist = hypot(pointerUiX[activePointer] - ux, pointerUiY[activePointer] - uy).coerceAtLeast(10f)
            pinchPrevMidX = (pointerUiX[activePointer] + ux) * 0.5f
            pinchPrevMidY = (pointerUiY[activePointer] + uy) * 0.5f
            return true
        }

        if (activePointer != -1) return true
        activePointer = pointer

        // 3. Top HUD Bar / Selection Bar / Parts Dock UI hit-testing first
        hudAndModals.setPressedUiPoint(ux, uy)
        if (hudAndModals.handleTopHudOrSelectionTap(ux, uy, onFitCamera = ::resetCameraFit)) {
            return true
        }
        hudAndModals.setPressedUiPoint(null, null)

        // 4. Parts Dock tile touch (Edit modes only)
        if (!engine.isSimulatingOrSolved()) {
            val binHit = hudAndModals.hitTestPartsDock(ux, uy)
            if (binHit != null) {
                if (binHit.isConnectorTool) {
                    val connType = binHit.connectorToolType!!
                    if (engine.editor.startWiring(connType)) {
                        onPlaySound("ui_click")
                    }
                    activePointer = -1
                    return true
                }
                if (engine.editor.isSandbox || engine.editor.binCountRemaining(binHit) > 0) {
                    draggingFromBinType = binHit
                    dragMovedPastSlop = false
                    dragCheckpointPushed = false
                    val (wx, wy) = unprojectWorld(screenX, screenY)
                    dragStartWorldX = wx
                    dragStartWorldY = wy
                    dragAnchorWorldX = wx
                    dragAnchorWorldY = wy
                    onPlaySound("part_pickup")
                    return true
                }
            }
        }

        // 5. Playfield interaction (Edit modes only)
        if (!engine.isSimulatingOrSolved()) {
            val (wx, wy) = unprojectWorld(screenX, screenY)
            rubberBandWorldX = wx
            rubberBandWorldY = wy

            // Tap-to-Connect wiring mode
            if (engine.editor.isWiringActive()) {
                val tapped = engine.editor.findPartAt(wx, wy, preferEditable = false)
                if (tapped != null) {
                    val edge = engine.editor.tapPartForWiring(tapped.id, wx, wy)
                    onPlaySound(if (edge != null) "wire_connect" else "ui_click")
                } else {
                    engine.editor.cancelWiring()
                    onPlaySound("ui_click")
                }
                activePointer = -1
                rubberBandWorldX = null
                rubberBandWorldY = null
                return true
            }

            // Tap/drag existing editable part
            val hitPart = engine.editor.findPartAt(wx, wy, preferEditable = true)
            if (hitPart != null && !hitPart.locked) {
                engine.editor.selectedPartId = hitPart.id
                draggingPartId = hitPart.id
                dragMovedPastSlop = false
                dragCheckpointPushed = false
                dragStartWorldX = wx
                dragStartWorldY = wy
                dragAnchorWorldX = wx
                dragAnchorWorldY = wy
                onPlaySound("part_pickup")
                return true
            } else {
                engine.editor.selectedPartId = null
            }
        }

        return true
    }

    override fun touchDragged(screenX: Int, screenY: Int, pointer: Int): Boolean {
        val (ux, uy) = unprojectUi(screenX, screenY)
        if (pointer in 0..9) {
            pointerUiX[pointer] = ux
            pointerUiY[pointer] = uy
        }

        // Handle 2-finger pinch zoom & pan
        if (activePointer != -1 && secondPointer != -1 && (pointer == activePointer || pointer == secondPointer)) {
            val x1 = pointerUiX[activePointer]
            val y1 = pointerUiY[activePointer]
            val x2 = pointerUiX[secondPointer]
            val y2 = pointerUiY[secondPointer]
            val dist = hypot(x2 - x1, y2 - y1).coerceAtLeast(10f)
            val midX = (x1 + x2) * 0.5f
            val midY = (y1 + y2) * 0.5f

            cameraZoom = computeNextPinchZoom(cameraZoom, pinchPrevDist, dist)
            worldCam.zoom = 1.0f / cameraZoom

            val panDx = (pinchPrevMidX - midX) / cameraZoom
            val panDy = (pinchPrevMidY - midY) / cameraZoom
            worldCam.position.x += panDx
            worldCam.position.y += panDy
            clampWorldCamera()

            pinchPrevDist = dist
            pinchPrevMidX = midX
            pinchPrevMidY = midY
            hudAndModals.isZoomed = cameraZoom > 1.04f
            return true
        }

        if (pointer != activePointer) {
            if (hudAndModals.isModalBlocking() || !isWorkshopPhase()) {
                hudAndModals.setPressedUiPoint(ux, uy)
                return true
            }
            return false
        }
        if (hudAndModals.isModalBlocking() || engine.isSimulatingOrSolved()) {
            hudAndModals.setPressedUiPoint(ux, uy)
            return true
        }

        if (draggingFromBinType == null && draggingPartId == null) {
            hudAndModals.setPressedUiPoint(ux, uy)
        } else {
            hudAndModals.setPressedUiPoint(null, null)
        }

        val (wx, wy) = unprojectWorld(screenX, screenY)
        rubberBandWorldX = wx
        rubberBandWorldY = wy

        // Spawn from Parts Bin once drag crosses left of the expanded Parts Dock
        val dockEdgeX = hudAndModals.dockLeftEdge()
        val binType = draggingFromBinType
        if (binType != null) {
            dragAnchorWorldX = wx
            dragAnchorWorldY = wy
            if (ux < dockEdgeX) {
                isDockCollapsed = true
                hudAndModals.dockCollapsed = true
                val placed = engine.editor.addPart(
                    type = binType,
                    rawX = wx,
                    rawY = wy + WorkshopConstants.DRAG_THUMB_OFFSET_Y,
                    recordUndo = true,
                )
                if (placed != null) {
                    draggingPartId = placed.id
                    draggingFromBinType = null
                    dragMovedPastSlop = true
                    dragCheckpointPushed = true
                }
            }
            return true
        }

        val partId = draggingPartId
        if (partId != null) {
            dragAnchorWorldX = wx
            dragAnchorWorldY = wy
            if (!dragMovedPastSlop && hypot(wx - dragStartWorldX, wy - dragStartWorldY) > 6f) {
                dragMovedPastSlop = true
                if (!dragCheckpointPushed) {
                    engine.editor.pushUndoCheckpoint()
                    dragCheckpointPushed = true
                }
            }
            if (dragMovedPastSlop) {
                isDockCollapsed = ux < dockEdgeX
                hudAndModals.dockCollapsed = isDockCollapsed
                engine.editor.movePart(partId, wx, wy + WorkshopConstants.DRAG_THUMB_OFFSET_Y)
            }
        }
        return true
    }

    override fun touchUp(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
        if (pointer == secondPointer) {
            secondPointer = -1
            return true
        }
        if (activePointer == -1 || pointer == activePointer) {
            hudAndModals.setPressedUiPoint(null, null)
        }
        if (pointer != activePointer) return false
        activePointer = -1

        // If bin item was tapped cleanly without dragging onto playfield, auto-place near center
        val binType = draggingFromBinType
        if (binType != null && !dragMovedPastSlop) {
            val placed = engine.editor.addPart(binType, 360f, 260f, recordUndo = true)
            if (placed != null) {
                onPlaySound("part_snap")
            }
        } else if (draggingPartId != null && dragMovedPastSlop) {
            onPlaySound("part_snap")
        }

        draggingPartId = null
        draggingFromBinType = null
        dragAnchorWorldX = null
        dragAnchorWorldY = null
        rubberBandWorldX = null
        rubberBandWorldY = null
        isDockCollapsed = false
        hudAndModals.dockCollapsed = false
        return true
    }

    override fun keyDown(keycode: Int): Boolean {
        if (keycode == Input.Keys.CONTROL_LEFT || keycode == Input.Keys.CONTROL_RIGHT) {
            ctrlHeld = true
            return false
        }
        if (keycode == Input.Keys.BACK || keycode == Input.Keys.ESCAPE || keycode == Input.Keys.P) {
            onBackPressed()
            return true
        }
        if (hudAndModals.isModalBlocking() || !isWorkshopPhase()) return false

        when (keycode) {
            Input.Keys.SPACE -> {
                engine.togglePlayStop()
                return true
            }
            Input.Keys.G -> if (!engine.isSimulatingOrSolved()) {
                engine.editor.snapGridEnabled = !engine.editor.snapGridEnabled
                onPlaySound("ui_click")
                return true
            }
            Input.Keys.H -> if (!engine.isSimulatingOrSolved() && engine.currentPuzzle != null) {
                engine.advanceHint()
                onPlaySound("ui_click")
                return true
            }
            Input.Keys.Q -> if (!engine.isSimulatingOrSolved() && engine.editor.rotateSelected(15f)) {
                onPlaySound("part_rotate")
                return true
            }
            Input.Keys.E, Input.Keys.R -> if (!engine.isSimulatingOrSolved() && engine.editor.rotateSelected(-15f)) {
                onPlaySound("part_rotate")
                return true
            }
            Input.Keys.F -> if (!engine.isSimulatingOrSolved() && engine.editor.flipSelected()) {
                onPlaySound("part_rotate")
                return true
            }
            Input.Keys.LEFT -> if (!engine.isSimulatingOrSolved() && engine.editor.nudgeSelected(-WorkshopConstants.NUDGE_STEP, 0f)) {
                onPlaySound("part_snap")
                return true
            }
            Input.Keys.RIGHT -> if (!engine.isSimulatingOrSolved() && engine.editor.nudgeSelected(WorkshopConstants.NUDGE_STEP, 0f)) {
                onPlaySound("part_snap")
                return true
            }
            Input.Keys.UP -> if (!engine.isSimulatingOrSolved() && engine.editor.nudgeSelected(0f, WorkshopConstants.NUDGE_STEP)) {
                onPlaySound("part_snap")
                return true
            }
            Input.Keys.DOWN -> if (!engine.isSimulatingOrSolved() && engine.editor.nudgeSelected(0f, -WorkshopConstants.NUDGE_STEP)) {
                onPlaySound("part_snap")
                return true
            }
            Input.Keys.DEL, Input.Keys.BACKSPACE -> if (!engine.isSimulatingOrSolved() && engine.editor.deleteSelected()) {
                onPlaySound("part_delete")
                return true
            }
            Input.Keys.Z -> if (ctrlHeld && !engine.isSimulatingOrSolved() && engine.editor.undo()) {
                onPlaySound("ui_click")
                return true
            }
            Input.Keys.Y -> if (ctrlHeld && !engine.isSimulatingOrSolved() && engine.editor.redo()) {
                onPlaySound("ui_click")
                return true
            }
        }
        return false
    }

    override fun keyUp(keycode: Int): Boolean {
        if (keycode == Input.Keys.CONTROL_LEFT || keycode == Input.Keys.CONTROL_RIGHT) {
            ctrlHeld = false
        }
        return false
    }

    private fun isWorkshopPhase(): Boolean =
        engine.phase == GamePhase.EDITING ||
            engine.phase == GamePhase.SIMULATING ||
            engine.phase == GamePhase.SANDBOX_EDIT ||
            engine.phase == GamePhase.SANDBOX_RUN

    private fun clampWorldCamera() {
        val fitX = hudAndModals.playfieldFitCameraX(worldViewport.worldWidth)
        val fitY = hudAndModals.playfieldFitCameraY(worldViewport.worldHeight)
        val maxOffsetX = (worldViewport.worldWidth * 0.5f * (1f - worldCam.zoom)).coerceAtLeast(0f)
        val maxOffsetY = (worldViewport.worldHeight * 0.5f * (1f - worldCam.zoom)).coerceAtLeast(0f)
        worldCam.position.x = worldCam.position.x.coerceIn(fitX - maxOffsetX, fitX + maxOffsetX)
        worldCam.position.y = worldCam.position.y.coerceIn(fitY - maxOffsetY, fitY + maxOffsetY)
        worldCam.update()
    }

    companion object {
        fun computeNextPinchZoom(currentZoom: Float, prevDist: Float, nextDist: Float): Float {
            val safePrev = prevDist.coerceAtLeast(10f)
            val safeNext = nextDist.coerceAtLeast(10f)
            val ratio = safeNext / safePrev
            return (currentZoom * ratio).coerceIn(1.0f, 2.0f)
        }
    }
}
