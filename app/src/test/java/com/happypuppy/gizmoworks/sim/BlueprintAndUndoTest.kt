package com.happypuppy.gizmoworks.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BlueprintAndUndoTest {

    @Test
    fun snapGridRoundsToMultiplesOf8AndClampsToPlayfield() {
        val editor = BlueprintEditor().apply {
            isSandbox = true
            snapGridEnabled = true
        }
        val p1 = editor.addPart(PartType.WOOD_PLANK, 203f, 251f)!!
        assertEquals(200f, p1.x, 0.01f)
        assertEquals(248f, p1.y, 0.01f)

        val clamped = editor.addPart(PartType.BASKETBALL, -50f, 999f)!!
        assertEquals(WorkshopConstants.PLAYFIELD_LEFT + PartType.BASKETBALL.radius, clamped.x, 0.01f)
        assertEquals(WorkshopConstants.PLAYFIELD_TOP - PartType.BASKETBALL.radius, clamped.y, 0.01f)
    }

    @Test
    fun findPartAtPrefersEditablePartsOverNearbyLockedPartsAndUsesRotatedObb() {
        val editor = BlueprintEditor().apply {
            isSandbox = true
            snapGridEnabled = false
        }
        // Puzzle 4-3 scenario: editable CANDLE placed near a locked BOTTLE_ROCKET
        val lockedRocket = PlacedPart(1, PartType.BOTTLE_ROCKET, 280f, 152f, locked = true)
        val lockedWall = PlacedPart(2, PartType.STEEL_WALL, 400f, 120f, widthOverride = 280f, locked = true)
        editor.parts.add(lockedRocket)
        editor.parts.add(lockedWall)

        val candle = editor.addPart(PartType.CANDLE, 296f, 136f)!!
        val ball = editor.addPart(PartType.TENNIS_BALL, 400f, 168f)!! // 48u above 280u wide horizontal wall

        val hitCandle = editor.findPartAt(296f, 136f, preferEditable = true)
        assertNotNull("Expected editable candle to be selectable next to locked rocket", hitCandle)
        assertEquals("Editable candle must win over locked rocket", candle.id, hitCandle!!.id)

        val hitBall = editor.findPartAt(400f, 168f, preferEditable = true)
        assertNotNull("Expected editable ball to be selectable above wide locked wall", hitBall)
        assertEquals("Editable ball must win over wide locked wall", ball.id, hitBall!!.id)

        // Point well above the horizontal wall (60u above) must NOT hit the 280u wide wall's square AABB
        val emptySpaceHit = editor.findPartAt(480f, 180f, preferEditable = false)
        assertNull("Horizontal wall hit box must use rotated OBB height, not oversized width square", emptySpaceHit)
    }

    @Test
    fun rotateFlipNudgeAndDeleteUpdateSelectedPartAndBinCount() {
        val puzzle = PuzzleCatalog.findById("2-2")!! // CONVEYOR_BELT x1, FAN_BELT x1
        val editor = BlueprintEditor()
        editor.loadPuzzle(puzzle)

        assertEquals(1, editor.binCountRemaining(PartType.CONVEYOR_BELT))
        val belt = editor.addPart(PartType.CONVEYOR_BELT, 320f, 240f)!!
        assertEquals(0, editor.binCountRemaining(PartType.CONVEYOR_BELT))
        assertNull("Bin depleted so second belt rejected", editor.addPart(PartType.CONVEYOR_BELT, 400f, 240f))

        assertTrue(editor.rotateSelected(15f))
        assertEquals(15f, belt.angleDeg, 0.01f)
        assertTrue(editor.flipSelected())
        assertTrue(belt.flipped)
        assertTrue(editor.nudgeSelected(WorkshopConstants.NUDGE_STEP, -WorkshopConstants.NUDGE_STEP))
        assertEquals(324f, belt.x, 0.01f)
        assertEquals(236f, belt.y, 0.01f)

        assertTrue(editor.deleteSelected())
        assertEquals(1, editor.binCountRemaining(PartType.CONVEYOR_BELT))
    }

    @Test
    fun tapToConnectSupportsRopeThroughPulley() {
        val editor = BlueprintEditor().apply { isSandbox = true }
        val balloon = editor.addPart(PartType.BALLOON, 200f, 160f)!!
        val pulley = editor.addPart(PartType.PULLEY, 200f, 360f)!!
        val sw = editor.addPart(PartType.WALL_SWITCH, 400f, 200f)!!

        assertTrue(editor.startWiring(ConnectorType.ROPE, balloon.id))
        assertTrue(pulley.id in editor.compatibleTargetPartIds())
        assertTrue(sw.id in editor.compatibleTargetPartIds())

        assertNull(editor.tapPartForWiring(pulley.id))
        val edge = editor.tapPartForWiring(sw.id)
        assertNotNull(edge)
        assertEquals(listOf(pulley.id), edge!!.pulleyIds)
        assertFalse(editor.isWiringActive())
    }

    @Test
    fun undoRedoEnforces20StepCapAndClearsRedoOnNewEdit() {
        val editor = BlueprintEditor().apply { isSandbox = true }
        val part = editor.addPart(PartType.TENNIS_BALL, 200f, 200f)!!

        // Push 25 nudge edits -> undo stack capped at 20
        repeat(25) {
            editor.nudgeSelected(4f, 0f)
        }
        assertEquals(300f, part.x, 0.01f)

        var undoCount = 0
        while (editor.undo()) undoCount++
        assertEquals(WorkshopConstants.MAX_UNDO_STEPS, undoCount)
        assertEquals(220f, editor.selectedPart()!!.x, 0.01f)

        assertTrue(editor.redo())
        assertEquals(224f, editor.selectedPart()!!.x, 0.01f)

        // New edit clears remaining redo history
        editor.nudgeSelected(0f, 4f)
        assertFalse(editor.redo())
    }

    @Test
    fun stopSimulationInstantlyRestoresBlueprintPositions() {
        val puzzle = PuzzleCatalog.findById("1-1")!!
        val engine = ContraptionEngine()
        engine.loadCampaignPuzzle(puzzle)
        engine.addPartIfPossibleForTest()

        val initialY = engine.editor.parts.first { it.type == PartType.BASKETBALL }.y
        engine.startSimulation()
        repeat(45) { engine.stepSingleTick() }
        val movedY = engine.simParts.first { it.type == PartType.BASKETBALL }.y
        assertTrue("Ball moved during sim", movedY < initialY - 20f)

        engine.stopSimulation()
        assertEquals(GamePhase.EDITING, engine.phase)
        assertEquals(initialY, engine.editor.parts.first { it.type == PartType.BASKETBALL }.y, 0.01f)
    }

    @Test
    fun assistedTrajectoryArcEmitsPointsInAssistedModeOnly() {
        val puzzle = PuzzleCatalog.findById("1-1")!!
        val engine = ContraptionEngine()
        engine.loadCampaignPuzzle(puzzle)

        val points = ArrayList<Pair<Float, Float>>()
        engine.computeAssistedTrajectoryArc(points)
        assertTrue("Assisted trajectory should emit preview points", points.size >= 12)

        engine.progress = engine.progress.copy(
            settings = engine.progress.settings.copy(assistMode = AssistMode.CLASSIC)
        )
        engine.computeAssistedTrajectoryArc(points)
        assertTrue("Classic mode disables trajectory preview", points.isEmpty())
    }

    @Test
    fun trajectoryArcCachesAcrossIdleFramesAndRecomputesOnlyOnBlueprintMutation() {
        val puzzle = PuzzleCatalog.findById("1-1")!!
        val engine = ContraptionEngine()
        engine.loadCampaignPuzzle(puzzle)

        val rev0 = engine.editor.revision
        engine.ensureAssistedTrajectoryArc()
        assertEquals(1, engine.trajectoryRecomputeCount)

        // Calling repeatedly on idle edit frames must NOT recompute
        repeat(60) { engine.ensureAssistedTrajectoryArc() }
        assertEquals("Idle edit frames must reuse cached trajectory arc", 1, engine.trajectoryRecomputeCount)
        assertEquals(rev0, engine.editor.revision)

        // Mutations bump revision and trigger exactly one recompute
        val plank = engine.editor.addPart(PartType.WOOD_PLANK, 220f, 260f, angleDeg = -15f)!!
        assertTrue(engine.editor.revision > rev0)
        engine.ensureAssistedTrajectoryArc()
        assertEquals(2, engine.trajectoryRecomputeCount)

        val revAfterAdd = engine.editor.revision
        engine.editor.movePart(plank.id, 240f, 260f)
        assertTrue(engine.editor.revision > revAfterAdd)
        engine.editor.rotateSelected(15f)
        engine.editor.flipSelected()
        engine.editor.gravity = GravityPreset.MOON
        engine.editor.airPressure = AirPressurePreset.DENSE
        engine.editor.undo()
        engine.editor.redo()
        engine.ensureAssistedTrajectoryArc()
        assertEquals(3, engine.trajectoryRecomputeCount)
    }

    @Test
    fun pinchZoomSpreadingZoomsInAndPinchingZoomsOut() {
        val zoomedIn = com.happypuppy.gizmoworks.input.WorkshopInputController.computeNextPinchZoom(1.0f, 100f, 200f)
        assertEquals(2.0f, zoomedIn, 0.001f)

        val zoomedOut = com.happypuppy.gizmoworks.input.WorkshopInputController.computeNextPinchZoom(2.0f, 200f, 100f)
        assertEquals(1.0f, zoomedOut, 0.001f)

        val clampedMax = com.happypuppy.gizmoworks.input.WorkshopInputController.computeNextPinchZoom(1.5f, 100f, 300f)
        assertEquals(2.0f, clampedMax, 0.001f)

        val clampedMin = com.happypuppy.gizmoworks.input.WorkshopInputController.computeNextPinchZoom(1.0f, 200f, 50f)
        assertEquals(1.0f, clampedMin, 0.001f)
    }

    private fun ContraptionEngine.addPartIfPossibleForTest() {
        editor.addPart(PartType.WOOD_PLANK, 220f, 260f, angleDeg = -30f)
    }

    @Test
    fun sandboxLoadsPrebuiltTemplatesCleanly() {
        val engine = ContraptionEngine()
        for ((_, template) in PuzzleCatalog.sandboxTemplates) {
            engine.startSandbox(template)
            assertEquals(GamePhase.SANDBOX_EDIT, engine.phase)
            assertTrue(engine.editor.parts.isNotEmpty())
            engine.startSimulation()
            assertEquals(GamePhase.SANDBOX_RUN, engine.phase)
            repeat(30) { engine.stepSingleTick() }
            engine.stopSimulation()
            assertEquals(GamePhase.SANDBOX_EDIT, engine.phase)
        }
    }
}
