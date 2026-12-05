package com.happypuppy.gizmoworks.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConnectorGraphTest {

    @Test
    fun adjacentBrassGearsMeshAndReverseSpinDirection() {
        val motor = PlacedPart(1, PartType.ELECTRIC_MOTOR, 140f, 140f, flipped = false) // spinDir = +1
        val gear1 = PlacedPart(2, PartType.BRASS_GEAR, 240f, 140f)
        val gear2 = PlacedPart(3, PartType.BRASS_GEAR, 290f, 140f) // dist = 50 <= 56
        val gear3 = PlacedPart(4, PartType.BRASS_GEAR, 340f, 140f) // dist = 50 <= 56
        val belt = ConnectorEdge(1, ConnectorType.FAN_BELT, 1, "belt", 2, "belt")
        val events = mutableListOf<SimEvent>()

        ConnectorGraph.updateCircuitsAndTorque(
            listOf(motor, gear1, gear2, gear3),
            listOf(belt),
            WorkshopConstants.FIXED_STEP,
            events,
        )

        assertTrue(gear1.powered && gear2.powered && gear3.powered)
        assertEquals(1, gear1.spinDir)
        assertEquals(-1, gear2.spinDir)
        assertEquals(1, gear3.spinDir)
    }

    @Test
    fun distantBrassGearsDoNotMesh() {
        val motor = PlacedPart(1, PartType.ELECTRIC_MOTOR, 140f, 140f)
        val gear1 = PlacedPart(2, PartType.BRASS_GEAR, 240f, 140f)
        val farGear = PlacedPart(3, PartType.BRASS_GEAR, 310f, 140f) // dist = 70 > 56
        val belt = ConnectorEdge(1, ConnectorType.FAN_BELT, 1, "belt", 2, "belt")

        ConnectorGraph.updateCircuitsAndTorque(
            listOf(motor, gear1, farGear),
            listOf(belt),
            WorkshopConstants.FIXED_STEP,
            mutableListOf(),
        )

        assertTrue(gear1.powered)
        assertFalse(farGear.powered)
        assertEquals(0f, farGear.rpm, 0.001f)
    }

    @Test
    fun wallSwitchControlsWiredMotorAndWorkshopLamp() {
        val sw = PlacedPart(1, PartType.WALL_SWITCH, 160f, 200f, initialSwitchOn = false)
        val motor = PlacedPart(2, PartType.ELECTRIC_MOTOR, 260f, 200f)
        val lamp = PlacedPart(3, PartType.WORKSHOP_LAMP, 360f, 200f)
        val w1 = ConnectorEdge(1, ConnectorType.WIRE, 1, "wire", 2, "wire")
        val w2 = ConnectorEdge(2, ConnectorType.WIRE, 1, "wire", 3, "wire")
        val parts = listOf(sw, motor, lamp)
        val conns = listOf(w1, w2)
        val events = mutableListOf<SimEvent>()

        ConnectorGraph.updateCircuitsAndTorque(parts, conns, WorkshopConstants.FIXED_STEP, events)
        assertFalse(motor.powered)
        assertFalse(lamp.lit)

        sw.switchOn = true
        ConnectorGraph.updateCircuitsAndTorque(parts, conns, WorkshopConstants.FIXED_STEP, events)
        assertTrue(motor.powered)
        assertTrue(lamp.lit)
        assertTrue(events.any { it is SimEvent.SoundFx && it.id == "lamp_buzz_on" })
    }

    @Test
    fun unwiredElectricMotorRunsContinuously() {
        val motor = PlacedPart(1, PartType.ELECTRIC_MOTOR, 140f, 140f)
        val fan = PlacedPart(2, PartType.ELECTRIC_FAN, 240f, 240f)
        val belt = ConnectorEdge(1, ConnectorType.FAN_BELT, 1, "belt", 2, "belt")

        ConnectorGraph.updateCircuitsAndTorque(
            listOf(motor, fan),
            listOf(belt),
            WorkshopConstants.FIXED_STEP,
            mutableListOf(),
        )

        assertTrue(motor.powered)
        assertTrue(fan.powered)
        assertEquals(1.0f, fan.rpm, 0.01f)
    }

    @Test
    fun fanBeltRejectsDistancesExceeding360Units() {
        val editor = BlueprintEditor().apply { isSandbox = true }
        val motor = editor.addPart(PartType.ELECTRIC_MOTOR, 80f, 120f)!!
        val fan = editor.addPart(PartType.ELECTRIC_FAN, 520f, 400f)!! // dist ~ 521 > 360

        val rejected = editor.addConnector(ConnectorType.FAN_BELT, motor.id, "belt", fan.id, "belt")
        assertNull("Fan belt > 360u must be rejected", rejected)

        val closeFan = editor.addPart(PartType.ELECTRIC_FAN, 280f, 120f)!! // dist = 200 <= 360
        val accepted = editor.addConnector(ConnectorType.FAN_BELT, motor.id, "belt", closeFan.id, "belt")
        assertNotNull("Fan belt <= 360u should succeed", accepted)
    }

    @Test
    fun balloonPullingRopeThroughPulleyFlipsWallSwitch() {
        val balloon = PlacedPart(1, PartType.BALLOON, 200f, 240f)
        val pulley1 = PlacedPart(2, PartType.PULLEY, 200f, 120f)
        val pulley2 = PlacedPart(3, PartType.PULLEY, 480f, 120f)
        val sw = PlacedPart(4, PartType.WALL_SWITCH, 480f, 220f, initialSwitchOn = false)
        val parts = listOf(balloon, pulley1, pulley2, sw)
        val rope = ConnectorEdge(
            id = 1,
            type = ConnectorType.ROPE,
            fromPartId = balloon.id,
            fromSocket = "bottom",
            toPartId = sw.id,
            toSocket = "rope",
            pulleyIds = listOf(pulley1.id, pulley2.id),
        )
        rope.restLength = ConnectorGraph.computePolylineLength(rope, parts.associateBy { it.id })
        val events = mutableListOf<SimEvent>()

        repeat(30) {
            ContraptionPhysics.stepForces(parts, GravityPreset.EARTH, AirPressurePreset.NORMAL, WorkshopConstants.FIXED_STEP)
            ContraptionPhysics.stepBodiesAndCollisions(parts, WorkshopConstants.FIXED_STEP, events)
            ConnectorGraph.solveRopesAndPulleys(parts, listOf(rope), WorkshopConstants.FIXED_STEP, events)
        }

        assertTrue("Rope tension pulled switch ON", sw.switchOn)
        assertTrue("Pulley spun visually", pulley1.rotationVisualDeg != 0f)
    }

    @Test
    fun ropeConstrainsBalloonHeightBelowRestLength() {
        val anchor = PlacedPart(1, PartType.WALL_SWITCH, 300f, 120f)
        val balloon = PlacedPart(2, PartType.BALLOON, 300f, 220f)
        val parts = listOf(anchor, balloon)
        val rope = ConnectorEdge(1, ConnectorType.ROPE, 1, "rope", 2, "bottom")
        rope.restLength = ConnectorGraph.computePolylineLength(rope, parts.associateBy { it.id })
        val events = mutableListOf<SimEvent>()

        repeat(120) {
            ContraptionPhysics.stepForces(parts, GravityPreset.EARTH, AirPressurePreset.NORMAL, WorkshopConstants.FIXED_STEP)
            ContraptionPhysics.stepBodiesAndCollisions(parts, WorkshopConstants.FIXED_STEP, events)
            ConnectorGraph.solveRopesAndPulleys(parts, listOf(rope), WorkshopConstants.FIXED_STEP, events)
        }

        assertTrue("Balloon tethered near y=220 (got ${balloon.y})", balloon.y < 235f)
    }
}
