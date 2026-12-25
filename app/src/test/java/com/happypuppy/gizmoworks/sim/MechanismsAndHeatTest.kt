package com.happypuppy.gizmoworks.sim

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MechanismsAndHeatTest {

    @Test
    fun candleIgnitesBottleRocketAfterFuseDelayAndLaunches() {
        val candle = PlacedPart(1, PartType.CANDLE, 280f, 120f)
        val rocket = PlacedPart(2, PartType.BOTTLE_ROCKET, 280f, 140f, angleDeg = 0f)
        val parts = listOf(candle, rocket)
        val events = mutableListOf<SimEvent>()

        repeat(45) {
            ContraptionPhysics.stepForces(parts, GravityPreset.EARTH, AirPressurePreset.NORMAL, WorkshopConstants.FIXED_STEP)
            ContraptionPhysics.stepBodiesAndCollisions(parts, WorkshopConstants.FIXED_STEP, events)
            MechanismSystems.stepMechanisms(parts, emptyList(), WorkshopConstants.FIXED_STEP, events)
        }

        assertTrue("Rocket ignited", rocket.ignited)
        assertTrue("Rocket launched upward: y=${rocket.y}", rocket.y > 200f)
        assertTrue(events.any { it is SimEvent.SoundFx && it.id == "rocket_whoosh" })
    }

    @Test
    fun candleBurnsThroughRopeIn035Seconds() {
        val sw = PlacedPart(1, PartType.WALL_SWITCH, 200f, 320f)
        val crate = PlacedPart(2, PartType.WOOD_CRATE, 400f, 320f)
        val candle = PlacedPart(3, PartType.CANDLE, 300f, 300f)
        val rope = ConnectorEdge(1, ConnectorType.ROPE, 1, "rope", 2, "top", restLength = 200f)
        val parts = listOf(sw, crate, candle)
        val conns = listOf(rope)
        val events = mutableListOf<SimEvent>()

        repeat(30) { // 0.50 s > 0.35 s burn threshold
            MechanismSystems.stepMechanisms(parts, conns, WorkshopConstants.FIXED_STEP, events)
        }

        assertFalse("Rope burned through", rope.intact)
    }

    @Test
    fun candlePopsNearbyBalloon() {
        val candle = PlacedPart(1, PartType.CANDLE, 300f, 200f)
        val balloon = PlacedPart(2, PartType.BALLOON, 300f, 232f)
        val parts = listOf(candle, balloon)
        val events = mutableListOf<SimEvent>()

        repeat(15) {
            MechanismSystems.stepMechanisms(parts, emptyList(), WorkshopConstants.FIXED_STEP, events)
        }

        assertTrue("Balloon popped by candle", balloon.popped)
        assertTrue(events.any { it is SimEvent.SoundFx && it.id == "balloon_pop" })
    }

    @Test
    fun electricFanExtinguishesCandleInWindCone() {
        val fan = PlacedPart(1, PartType.ELECTRIC_FAN, 140f, 200f, angleDeg = 0f, selfPowered = true)
        val candle = PlacedPart(2, PartType.CANDLE, 260f, 182f)
        val parts = listOf(fan, candle)
        val events = mutableListOf<SimEvent>()

        assertTrue(candle.lit)
        MechanismSystems.stepMechanisms(parts, emptyList(), WorkshopConstants.FIXED_STEP, events)
        assertFalse("Fan wind extinguished candle", candle.lit)
    }

    @Test
    fun scissorsSeverRopeWhenTriggeredByFallingBall() {
        val sw = PlacedPart(1, PartType.WALL_SWITCH, 200f, 340f)
        val crate = PlacedPart(2, PartType.WOOD_CRATE, 440f, 340f)
        val scissors = PlacedPart(3, PartType.SCISSORS, 320f, 340f)
        val ball = PlacedPart(4, PartType.TENNIS_BALL, 320f, 400f)
        val rope = ConnectorEdge(1, ConnectorType.ROPE, 1, "rope", 2, "top", restLength = 240f)
        val parts = listOf(sw, crate, scissors, ball)
        val conns = listOf(rope)
        val events = mutableListOf<SimEvent>()

        repeat(40) {
            ContraptionPhysics.stepForces(parts, GravityPreset.EARTH, AirPressurePreset.NORMAL, WorkshopConstants.FIXED_STEP)
            ContraptionPhysics.stepBodiesAndCollisions(parts, WorkshopConstants.FIXED_STEP, events)
            MechanismSystems.stepMechanisms(parts, conns, WorkshopConstants.FIXED_STEP, events)
        }

        assertTrue("Scissors triggered", scissors.triggerFired)
        assertFalse("Rope severed by scissors", rope.intact)
    }

    @Test
    fun boxingGlovePunchesBasketballWhenBumped() {
        val glove = PlacedPart(1, PartType.BOXING_GLOVE, 200f, 220f, flipped = false)
        val triggerBall = PlacedPart(2, PartType.TENNIS_BALL, 200f, 300f)
        val targetBall = PlacedPart(3, PartType.BASKETBALL, 250f, 220f)
        val shelf = PlacedPart(4, PartType.STEEL_WALL, 260f, 188f, widthOverride = 120f, locked = true)
        val parts = listOf(glove, triggerBall, targetBall, shelf)
        val events = mutableListOf<SimEvent>()

        repeat(45) {
            ContraptionPhysics.stepForces(parts, GravityPreset.EARTH, AirPressurePreset.NORMAL, WorkshopConstants.FIXED_STEP)
            ContraptionPhysics.stepBodiesAndCollisions(parts, WorkshopConstants.FIXED_STEP, events)
            MechanismSystems.stepMechanisms(parts, emptyList(), WorkshopConstants.FIXED_STEP, events)
        }

        assertTrue("Glove fired", glove.triggerFired)
        assertTrue("Target basketball punched rightward: x=${targetBall.x}", targetBall.x > 330f)
    }

    @Test
    fun bellowsCompressionEmitsAirBurstThatPushesBalloon() {
        val bellows = PlacedPart(1, PartType.BELLOWS, 200f, 140f, flipped = false)
        val weight = PlacedPart(2, PartType.BOWLING_BALL, 200f, 220f)
        val balloon = PlacedPart(3, PartType.BALLOON, 320f, 140f)
        val parts = listOf(bellows, weight, balloon)
        val events = mutableListOf<SimEvent>()

        repeat(45) {
            ContraptionPhysics.stepForces(parts, GravityPreset.EARTH, AirPressurePreset.NORMAL, WorkshopConstants.FIXED_STEP)
            ContraptionPhysics.stepBodiesAndCollisions(parts, WorkshopConstants.FIXED_STEP, events)
            MechanismSystems.stepMechanisms(parts, emptyList(), WorkshopConstants.FIXED_STEP, events)
        }

        assertTrue("Bellows pushed balloon rightward: x=${balloon.x}", balloon.x > 350f)
        assertTrue(events.any { it is SimEvent.SoundFx && it.id == "bellows_puff" })
    }

    @Test
    fun hamsterWheelStartlesOnBallImpactAndSpikeStripPopsBalloon() {
        val hamster = PlacedPart(1, PartType.HAMSTER_WHEEL, 240f, 200f)
        val ball = PlacedPart(2, PartType.BOWLING_BALL, 240f, 290f)
        val lamp = PlacedPart(3, PartType.WORKSHOP_LAMP, 440f, 320f)
        val wire = ConnectorEdge(1, ConnectorType.WIRE, 1, "wire", 3, "wire")
        val spikes = PlacedPart(4, PartType.SPIKE_STRIP, 500f, 300f)
        val balloon = PlacedPart(5, PartType.BALLOON, 500f, 260f)
        val parts = listOf(hamster, ball, lamp, spikes, balloon)
        val events = mutableListOf<SimEvent>()

        repeat(45) {
            ConnectorGraph.updateCircuitsAndTorque(parts, listOf(wire), WorkshopConstants.FIXED_STEP, events)
            ContraptionPhysics.stepForces(parts, GravityPreset.EARTH, AirPressurePreset.NORMAL, WorkshopConstants.FIXED_STEP)
            ContraptionPhysics.stepBodiesAndCollisions(parts, WorkshopConstants.FIXED_STEP, events)
            MechanismSystems.stepMechanisms(parts, listOf(wire), WorkshopConstants.FIXED_STEP, events)
        }

        assertTrue("Hamster wheel awakened and powered lamp", hamster.powered && lamp.lit)
        assertTrue("Spike strip popped balloon", balloon.popped)
    }

    @Test
    fun capturedBallRemainsHeldInsideGoalBasketUnderGravity() {
        val basket = PlacedPart(1, PartType.GOAL_BASKET, 360f, 220f, locked = true)
        val ball = PlacedPart(2, PartType.BASKETBALL, 360f, 238f).apply { vy = -40f }
        val parts = listOf(basket, ball)
        val events = mutableListOf<SimEvent>()

        // Capture ball into goal basket
        MechanismSystems.stepMechanisms(parts, emptyList(), WorkshopConstants.FIXED_STEP, events)
        assertTrue("Ball should be captured by Goal Basket", ball.inBasket)

        // Step 60 physics ticks (1.0 second) under full Earth gravity
        repeat(60) {
            ContraptionPhysics.stepForces(parts, GravityPreset.EARTH, AirPressurePreset.NORMAL, WorkshopConstants.FIXED_STEP)
            ContraptionPhysics.stepBodiesAndCollisions(parts, WorkshopConstants.FIXED_STEP, events)
            MechanismSystems.stepMechanisms(parts, emptyList(), WorkshopConstants.FIXED_STEP, events)
        }

        assertTrue("Ball must remain marked inBasket", ball.inBasket)
        org.junit.Assert.assertEquals(basket.x, ball.x, 0.01f)
        org.junit.Assert.assertEquals(basket.y - 4f, ball.y, 0.01f)
        org.junit.Assert.assertEquals(0f, ball.vy, 0.01f)
    }
}
