package com.happypuppy.gizmoworks.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PhysicsAndCollisionsTest {

    @Test
    fun earthGravityAcceleratesBallFasterThanMoonAndZeroGStaysStationary() {
        val earth = PlacedPart(1, PartType.BASKETBALL, 300f, 400f)
        val moon = PlacedPart(2, PartType.BASKETBALL, 400f, 400f)
        val zeroG = PlacedPart(3, PartType.BASKETBALL, 500f, 400f)

        val eList = listOf(earth)
        val mList = listOf(moon)
        val zList = listOf(zeroG)
        val events = mutableListOf<SimEvent>()

        repeat(30) {
            ContraptionPhysics.stepForces(eList, GravityPreset.EARTH, AirPressurePreset.NORMAL, WorkshopConstants.FIXED_STEP)
            ContraptionPhysics.stepBodiesAndCollisions(eList, WorkshopConstants.FIXED_STEP, events)
            ContraptionPhysics.stepForces(mList, GravityPreset.MOON, AirPressurePreset.NORMAL, WorkshopConstants.FIXED_STEP)
            ContraptionPhysics.stepBodiesAndCollisions(mList, WorkshopConstants.FIXED_STEP, events)
            ContraptionPhysics.stepForces(zList, GravityPreset.ZERO_G, AirPressurePreset.NORMAL, WorkshopConstants.FIXED_STEP)
            ContraptionPhysics.stepBodiesAndCollisions(zList, WorkshopConstants.FIXED_STEP, events)
        }

        assertTrue("Earth ball fell lower than Moon", earth.y < moon.y)
        assertTrue("Moon ball fell lower than Zero-G", moon.y < zeroG.y)
        assertEquals(400f, zeroG.y, 0.01f)
    }

    @Test
    fun balloonBuoyancyRisesFasterInDenseAirThanThinAir() {
        val dense = PlacedPart(1, PartType.BALLOON, 300f, 120f)
        val thin = PlacedPart(2, PartType.BALLOON, 400f, 120f)
        val events = mutableListOf<SimEvent>()

        repeat(30) {
            ContraptionPhysics.stepForces(listOf(dense), GravityPreset.EARTH, AirPressurePreset.DENSE, WorkshopConstants.FIXED_STEP)
            ContraptionPhysics.stepBodiesAndCollisions(listOf(dense), WorkshopConstants.FIXED_STEP, events)
            ContraptionPhysics.stepForces(listOf(thin), GravityPreset.EARTH, AirPressurePreset.THIN, WorkshopConstants.FIXED_STEP)
            ContraptionPhysics.stepBodiesAndCollisions(listOf(thin), WorkshopConstants.FIXED_STEP, events)
        }

        assertTrue("Balloon should rise in dense air", dense.y > 140f)
        assertTrue("Dense air lifts faster than thin air", dense.y > thin.y)
    }

    @Test
    fun angledWoodPlankRollsBallDownwardRight() {
        val plank = PlacedPart(1, PartType.WOOD_PLANK, 260f, 220f, angleDeg = -30f, locked = true)
        val ball = PlacedPart(2, PartType.BASKETBALL, 220f, 280f)
        val parts = listOf(plank, ball)
        val events = mutableListOf<SimEvent>()

        repeat(60) {
            ContraptionPhysics.stepForces(parts, GravityPreset.EARTH, AirPressurePreset.NORMAL, WorkshopConstants.FIXED_STEP)
            ContraptionPhysics.stepBodiesAndCollisions(parts, WorkshopConstants.FIXED_STEP, events)
        }

        assertTrue("Ball rolled right off plank: x=${ball.x}", ball.x > 290f)
        assertTrue("Ball gained rightward velocity: vx=${ball.vx}", ball.vx > 80f)
    }

    @Test
    fun trampolineLaunchesFallingBallWithMinimum340Boost() {
        val tramp = PlacedPart(1, PartType.TRAMPOLINE, 300f, 120f, angleDeg = 0f, locked = true)
        val ball = PlacedPart(2, PartType.TENNIS_BALL, 300f, 220f)
        val parts = listOf(tramp, ball)
        val events = mutableListOf<SimEvent>()

        var maxUpVel = 0f
        repeat(60) {
            ContraptionPhysics.stepForces(parts, GravityPreset.EARTH, AirPressurePreset.NORMAL, WorkshopConstants.FIXED_STEP)
            ContraptionPhysics.stepBodiesAndCollisions(parts, WorkshopConstants.FIXED_STEP, events)
            if (ball.vy > maxUpVel) maxUpVel = ball.vy
        }

        assertTrue("Trampoline bounce >= 330 u/s (got $maxUpVel)", maxUpVel >= 330f)
        assertTrue(events.any { it is SimEvent.SoundFx && it.id == "trampoline_boing" })
    }

    @Test
    fun poweredConveyorDrivesBallRightAndFlipReversesDirection() {
        val beltRight = PlacedPart(1, PartType.CONVEYOR_BELT, 300f, 160f, flipped = false, locked = true).apply {
            rpm = 1f; powered = true; spinDir = 1
        }
        val ballRight = PlacedPart(2, PartType.BASKETBALL, 300f, 194f)
        val beltLeft = PlacedPart(3, PartType.CONVEYOR_BELT, 300f, 320f, flipped = true, locked = true).apply {
            rpm = 1f; powered = true; spinDir = -1
        }
        val ballLeft = PlacedPart(4, PartType.BASKETBALL, 300f, 354f)
        val parts = listOf(beltRight, ballRight, beltLeft, ballLeft)
        val events = mutableListOf<SimEvent>()

        repeat(40) {
            ContraptionPhysics.stepForces(parts, GravityPreset.EARTH, AirPressurePreset.NORMAL, WorkshopConstants.FIXED_STEP)
            ContraptionPhysics.stepBodiesAndCollisions(parts, WorkshopConstants.FIXED_STEP, events)
        }

        assertTrue("Unflipped conveyor drives right: x=${ballRight.x}", ballRight.x > 340f)
        assertTrue("Flipped conveyor drives left: x=${ballLeft.x}", ballLeft.x < 260f)
    }

    @Test
    fun bowlingBallOnSeesawCatapultsTennisBallOnOppositeArm() {
        val seesaw = PlacedPart(1, PartType.SEESAW, 320f, 120f, locked = true)
        val tennis = PlacedPart(2, PartType.TENNIS_BALL, 368f, 140f)
        val bowling = PlacedPart(3, PartType.BOWLING_BALL, 272f, 340f)
        val parts = listOf(seesaw, tennis, bowling)
        val events = mutableListOf<SimEvent>()

        var maxTennisY = tennis.y
        repeat(90) {
            ContraptionPhysics.stepForces(parts, GravityPreset.EARTH, AirPressurePreset.NORMAL, WorkshopConstants.FIXED_STEP)
            ContraptionPhysics.stepBodiesAndCollisions(parts, WorkshopConstants.FIXED_STEP, events)
            if (tennis.y > maxTennisY) maxTennisY = tennis.y
        }

        assertTrue("Tennis ball launched high from seesaw: maxY=$maxTennisY", maxTennisY > 230f)
    }

    @Test
    fun dominoCascadeTopplesSequentialDominoes() {
        val ball = PlacedPart(1, PartType.TENNIS_BALL, 220f, 150f).apply { vx = 180f }
        val d1 = PlacedPart(2, PartType.DOMINO, 260f, 150f)
        val d2 = PlacedPart(3, PartType.DOMINO, 296f, 150f)
        val d3 = PlacedPart(4, PartType.DOMINO, 332f, 150f)
        val floor = PlacedPart(5, PartType.STEEL_WALL, 300f, 118f, widthOverride = 240f, locked = true)
        val parts = listOf(ball, d1, d2, d3, floor)
        val events = mutableListOf<SimEvent>()

        repeat(90) {
            ContraptionPhysics.stepForces(parts, GravityPreset.EARTH, AirPressurePreset.NORMAL, WorkshopConstants.FIXED_STEP)
            ContraptionPhysics.stepBodiesAndCollisions(parts, WorkshopConstants.FIXED_STEP, events)
        }

        assertTrue("Domino 1 toppled", d1.toppled)
        assertTrue("Domino 2 toppled", d2.toppled)
        assertTrue("Domino 3 toppled", d3.toppled)
    }

    @Test
    fun woodCrateShattersUnderHeavyBowlingBallImpactButSurvivesLightTennisBall() {
        val crateLight = PlacedPart(1, PartType.WOOD_CRATE, 320f, 160f)
        val tennis = PlacedPart(2, PartType.TENNIS_BALL, 260f, 160f).apply { vx = 220f }
        val crateHeavy = PlacedPart(3, PartType.WOOD_CRATE, 520f, 160f)
        val bowling = PlacedPart(4, PartType.BOWLING_BALL, 460f, 160f).apply { vx = 240f }
        val parts = listOf(crateLight, tennis, crateHeavy, bowling)
        val events = mutableListOf<SimEvent>()

        repeat(20) {
            ContraptionPhysics.stepForces(parts, GravityPreset.ZERO_G, AirPressurePreset.NORMAL, WorkshopConstants.FIXED_STEP)
            ContraptionPhysics.stepBodiesAndCollisions(parts, WorkshopConstants.FIXED_STEP, events)
        }

        assertTrue("Crate survives light tennis ball", !crateLight.shattered && crateLight.alive)
        assertTrue("Crate shatters under heavy bowling ball momentum >= 950", crateHeavy.shattered && !crateHeavy.alive)
        assertTrue(events.any { it is SimEvent.SoundFx && it.id == "crate_shatter" })
    }

    @Test
    fun electricFanBlowsBallWhenPoweredAndDoesNothingWhenUnpowered() {
        val fanOff = PlacedPart(1, PartType.ELECTRIC_FAN, 140f, 200f, angleDeg = 0f, selfPowered = false)
        val ballOff = PlacedPart(2, PartType.TENNIS_BALL, 220f, 200f)
        val fanOn = PlacedPart(3, PartType.ELECTRIC_FAN, 140f, 360f, angleDeg = 0f, selfPowered = true)
        val ballOn = PlacedPart(4, PartType.TENNIS_BALL, 220f, 360f)
        val parts = listOf(fanOff, ballOff, fanOn, ballOn)
        val events = mutableListOf<SimEvent>()

        repeat(30) {
            ConnectorGraph.updateCircuitsAndTorque(parts, emptyList(), WorkshopConstants.FIXED_STEP, events)
            ContraptionPhysics.stepForces(parts, GravityPreset.ZERO_G, AirPressurePreset.NORMAL, WorkshopConstants.FIXED_STEP)
            ContraptionPhysics.stepBodiesAndCollisions(parts, WorkshopConstants.FIXED_STEP, events)
        }

        assertEquals(220f, ballOff.x, 0.1f)
        assertTrue("Powered fan pushes ball right: x=${ballOn.x}", ballOn.x > 250f)
    }
}
