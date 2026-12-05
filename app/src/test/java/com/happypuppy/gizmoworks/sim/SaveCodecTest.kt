package com.happypuppy.gizmoworks.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SaveCodecTest {

    @Test
    fun roundTripsCampaignProgressAndAllSettings() {
        val settings = PlayerSettings(
            soundEnabled = false,
            musicEnabled = true,
            hapticsEnabled = false,
            assistMode = AssistMode.CLASSIC,
            snapGridDefault = false,
            reducedMotion = true,
        )
        val records = mapOf(
            "1-1" to PuzzleRecord(stars = 3, bestTimeSec = 2.45f, bestPartsUsed = 1),
            "5-6" to PuzzleRecord(stars = 2, bestTimeSec = 9.10f, bestPartsUsed = 3),
        )
        val progress = PersistedProgress(records = records, settings = settings)

        val decoded = ContraptionSaveCodec.decode(ContraptionSaveCodec.encode(progress))
        assertEquals(settings, decoded.settings)
        assertEquals(5, decoded.totalStars)
        assertEquals(3, decoded.records["1-1"]?.stars)
        assertEquals(2.45f, decoded.records["1-1"]?.bestTimeSec ?: 0f, 0.01f)
        assertEquals(2, decoded.records["5-6"]?.stars)
    }

    @Test
    fun roundTripsAll6SandboxSlotsWithPartsAndConnectors() {
        val slots = MutableList(6) { SandboxSlot(it) }
        val bp = WorkshopBlueprint(
            parts = listOf(
                PlacedPart(101, PartType.ELECTRIC_MOTOR, 160f, 120f, flipped = true),
                PlacedPart(102, PartType.ELECTRIC_FAN, 160f, 240f, angleDeg = 45f),
            ),
            connectors = listOf(
                ConnectorEdge(101, ConnectorType.FAN_BELT, 101, "belt", 102, "belt", restLength = 120f),
            ),
            nextPartId = 103,
            nextConnectorId = 102,
            gravity = GravityPreset.MOON,
            airPressure = AirPressurePreset.DENSE,
            backdrop = BackdropTheme.LUNAR,
        )
        slots[2] = SandboxSlot(index = 2, name = "Lunar|Fan Test", hasData = true, blueprint = bp)
        slots[5] = SandboxSlot(index = 5, name = "Slot Six", hasData = true, blueprint = PuzzleCatalog.sandboxTemplates.first().second)

        val decoded = ContraptionSaveCodec.decode(ContraptionSaveCodec.encode(PersistedProgress(sandboxSlots = slots)))
        assertEquals(6, decoded.sandboxSlots.size)
        assertFalse(decoded.sandboxSlots[0].hasData)
        assertTrue(decoded.sandboxSlots[2].hasData)
        assertEquals("Lunar|Fan Test", decoded.sandboxSlots[2].name)
        val bp2 = decoded.sandboxSlots[2].blueprint
        assertNotNull(bp2)
        assertEquals(GravityPreset.MOON, bp2!!.gravity)
        assertEquals(AirPressurePreset.DENSE, bp2.airPressure)
        assertEquals(BackdropTheme.LUNAR, bp2.backdrop)
        assertEquals(2, bp2.parts.size)
        assertEquals(1, bp2.connectors.size)
        assertTrue(decoded.sandboxSlots[5].hasData)
    }

    @Test
    fun emptyOrBlankInputFallsBackToDefaults() {
        val fromEmpty = ContraptionSaveCodec.decode("")
        val fromNull = ContraptionSaveCodec.decode(null)
        assertEquals(0, fromEmpty.totalStars)
        assertEquals(6, fromEmpty.sandboxSlots.size)
        assertTrue(fromEmpty.settings.soundEnabled)
        assertEquals(AssistMode.ASSISTED, fromNull.settings.assistMode)
    }

    @Test
    fun corruptHeaderOrTruncatedPayloadDoesNotCrash() {
        val badHeader = ContraptionSaveCodec.decode("CORRUPT_HEADER\nSET|0|0|0")
        assertEquals(0, badHeader.totalStars)
        assertEquals(6, badHeader.sandboxSlots.size)

        val badRows = ContraptionSaveCodec.decode("GW_SAVE_V1\nSET|bad\nREC|1-1|NaN|x\nSP|99|bad|UNKNOWN|a|b")
        assertEquals(6, badRows.sandboxSlots.size)
        assertTrue(badRows.settings.soundEnabled)
    }

    @Test
    fun totalStarsSumsAllCompletedPuzzles() {
        val progress = PersistedProgress(
            records = mapOf(
                "1-1" to PuzzleRecord(3, 1.5f, 1),
                "1-2" to PuzzleRecord(2, 3.0f, 3),
                "1-3" to PuzzleRecord(1, 5.0f, 2),
            )
        )
        assertEquals(6, progress.totalStars)
    }
}
