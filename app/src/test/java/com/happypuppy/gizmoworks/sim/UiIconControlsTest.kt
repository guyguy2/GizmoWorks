package com.happypuppy.gizmoworks.sim

import com.happypuppy.gizmoworks.ui.WorkshopTheme
import com.happypuppy.gizmoworks.ui.WorkshopUiControls
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-Kotlin JVM unit tests validating the 16-bit icon-only control registry,
 * accessibility content descriptions, >= 48u touch targets, interactive color contrast,
 * and top HUD horizontal layout invariants.
 */
class UiIconControlsTest {

    @Test
    fun allRegisteredControlsHaveUniqueIdsNonBlankDescriptionsAndMin48uTargets() {
        val specs = WorkshopUiControls.ALL
        assertTrue("Expected non-empty control registry", specs.isNotEmpty())

        val seenIds = mutableSetOf<String>()
        for (spec in specs) {
            assertTrue("Duplicate control id: ${spec.id}", seenIds.add(spec.id))
            assertTrue("Blank contentDescription for ${spec.id}", spec.contentDescription.isNotBlank())
            assertTrue(
                "Control ${spec.id} minWidth=${spec.minWidth} < ${WorkshopUiControls.MIN_TOUCH_TARGET}",
                spec.minWidth >= WorkshopUiControls.MIN_TOUCH_TARGET,
            )
            assertTrue(
                "Control ${spec.id} minHeight=${spec.minHeight} < ${WorkshopUiControls.MIN_TOUCH_TARGET}",
                spec.minHeight >= WorkshopUiControls.MIN_TOUCH_TARGET,
            )
        }
        assertEquals(specs.size, seenIds.size)
    }

    @Test
    fun allRequiredIconOnlyActionsAreRegisteredAndMarkedIconOnly() {
        val requiredIds = listOf(
            "play_stop",
            "stop_sim",
            "pause",
            "undo",
            "redo",
            "grid",
            "fit",
            "hint",
            "blueprint",
            "dismiss_hint",
            "env",
            "slots",
            "speed",
            "rot_ccw",
            "rot_cw",
            "flip",
            "nudge_left",
            "nudge_up",
            "nudge_down",
            "nudge_right",
            "link",
            "delete",
            "dock_prev",
            "dock_next",
            "settings",
            "help",
            "info",
            "back",
            "resume",
            "chapters",
            "home",
            "next",
            "reset",
            "replay",
            "edit_blueprint",
            "close",
            "save_slot",
            "load_slot",
        )
        for (id in requiredIds) {
            val spec = WorkshopUiControls.byId(id)
            assertNotNull("Missing required control spec: $id", spec)
            assertTrue("Expected $id to be iconOnly=true", spec!!.iconOnly)
        }
    }

    @Test
    fun newInteractiveSurfaceTokensMeetWcagContrastRatios() {
        val newSurfaces = listOf(
            WorkshopTheme.SURFACE_PRESSED,
            WorkshopTheme.SURFACE_DISABLED,
            WorkshopTheme.BUTTON_OUTLINE,
            WorkshopTheme.BUTTON_BEVEL_DARK,
        )
        for (bg in newSurfaces) {
            val primaryRatio = WorkshopTheme.contrastRatio(WorkshopTheme.TEXT_PRIMARY, bg)
            val secondaryRatio = WorkshopTheme.contrastRatio(WorkshopTheme.TEXT_SECONDARY, bg)
            assertTrue("TEXT_PRIMARY vs #${bg.toString(16)} ratio=$primaryRatio < 4.5", primaryRatio >= 4.5)
            assertTrue("TEXT_SECONDARY vs #${bg.toString(16)} ratio=$secondaryRatio < 4.5", secondaryRatio >= 4.5)
        }
        val accents = listOf(
            WorkshopTheme.ACCENT_PRIMARY,
            WorkshopTheme.ACCENT_WARN,
            WorkshopTheme.ACCENT_DANGER,
            WorkshopTheme.ACCENT_SUCCESS,
        )
        for (fg in accents) {
            val ratio = WorkshopTheme.contrastRatio(fg, WorkshopTheme.SURFACE_PRESSED)
            assertTrue("Accent #${fg.toString(16)} vs SURFACE_PRESSED ratio=$ratio < 3.0", ratio >= 3.0)
        }
    }

    @Test
    fun topHudIconButtonsFitWithin960uWithoutOverlappingTitleZone() {
        val virtualW = WorkshopConstants.VIRTUAL_W
        assertTrue(WorkshopUiControls.TOP_HUD_BTN_SIZE >= WorkshopUiControls.MIN_TOUCH_TARGET)
        assertTrue(WorkshopUiControls.TOP_HUD_PLAY_W >= WorkshopUiControls.MIN_TOUCH_TARGET)
        assertTrue(WorkshopUiControls.TOP_HUD_GAP >= 6f)
        assertTrue("Collapsed dock width must meet physical >= 48dp (64u)", WorkshopConstants.DOCK_COLLAPSED_W >= WorkshopUiControls.MIN_TOUCH_TARGET)

        val cases = listOf(
            Triple(false, false, WorkshopUiControls.TOP_HUD_TITLE_MIN_WIDTH), // Campaign unzoomed
            Triple(false, true, WorkshopUiControls.TOP_HUD_TITLE_MIN_WIDTH),  // Campaign zoomed
            Triple(true, false, WorkshopUiControls.TOP_HUD_SANDBOX_TITLE_MIN_WIDTH), // Sandbox unzoomed
            Triple(true, true, WorkshopUiControls.TOP_HUD_SANDBOX_TITLE_MIN_WIDTH),  // Sandbox zoomed (9 buttons)
        )
        for ((sandbox, zoomed, minTitleW) in cases) {
            val leftmostX = WorkshopUiControls.topHudLeftmostButtonX(virtualW, sandbox, zoomed)
            assertTrue(
                "HUD buttons (sandbox=$sandbox, zoomed=$zoomed) leftmostX=$leftmostX encroaches on title zone (< $minTitleW)",
                leftmostX >= minTitleW,
            )
            assertTrue("HUD leftmostX=$leftmostX must remain inside virtual screen", leftmostX > 0f && leftmostX < virtualW)
        }
    }

    @Test
    fun compactSelectionBarFitsCleanlyInsidePlayfieldWidth() {
        // Max selection bar has 9 buttons (rotL, rotR, flip, 4x nudge, link, delete) + 8 gaps + 12u padding
        val maxButtons = 9
        val maxBarWidth = maxButtons * WorkshopUiControls.MIN_TOUCH_TARGET +
            (maxButtons - 1) * WorkshopUiControls.TOP_HUD_GAP + 12f
        val barRightEdge = 10f + maxBarWidth
        assertTrue(
            "Max selection bar right edge $barRightEdge exceeds playfield right ${WorkshopConstants.PLAYFIELD_RIGHT}",
            barRightEdge < WorkshopConstants.PLAYFIELD_RIGHT,
        )
    }

    @Test
    fun allSpritesAndUiIconsReferencedByWorkshopSpritesExistInAssets() {
        val cwd = File(System.getProperty("user.dir") ?: ".")
        val appDir = if (File(cwd, "src/main/assets").exists()) cwd else File(cwd, "app")
        val spritesKt = File(appDir, "src/main/java/com/happypuppy/gizmoworks/render/WorkshopSprites.kt")
        assertTrue("WorkshopSprites.kt must exist", spritesKt.exists())

        val assetRegex = Regex("""load(?:Pixel|Smooth)Tex\("([^"]+)"\)""")
        val paths = assetRegex.findAll(spritesKt.readText()).map { it.groupValues[1] }.toList()
        assertTrue("Expected >= 80 sprite/backdrop/icon textures in WorkshopSprites.kt, found ${paths.size}", paths.size >= 80)

        for (relPath in paths) {
            val assetFile = File(appDir, "src/main/assets/$relPath")
            assertTrue("Missing asset referenced in WorkshopSprites.kt: $relPath", assetFile.exists() && assetFile.length() > 0L)
        }
    }

    @Test
    fun musicAndSoundTogglesUseDistinctMutedIconsAndNoRawAsciiArrowsRemain() {
        val cwd = File(System.getProperty("user.dir") ?: ".")
        val appDir = if (File(cwd, "src/main/assets").exists()) cwd else File(cwd, "app")
        val musicOn = File(appDir, "src/main/assets/sprites/ic_music.png")
        val musicOff = File(appDir, "src/main/assets/sprites/ic_music_off.png")
        assertTrue("ic_music_off.png must exist", musicOff.exists() && musicOff.length() > 0L)
        assertTrue("ic_music_off.png must differ visually from ic_music.png", !musicOn.readBytes().contentEquals(musicOff.readBytes()))

        val hudSrc = File(appDir, "src/main/java/com/happypuppy/gizmoworks/ui/WorkshopHudAndModals.kt").readText()
        assertTrue(
            "Settings SOUND FX row must swap icSoundOn / icSoundOff",
            hudSrc.contains("if (s.soundEnabled) sprites.icSoundOn else sprites.icSoundOff"),
        )
        assertTrue(
            "Settings MUSIC row must swap icMusic / icMusicOff",
            hudSrc.contains("if (s.musicEnabled) sprites.icMusic else sprites.icMusicOff"),
        )
        assertTrue(
            "WorkshopHudAndModals.kt must not contain raw ASCII '->' arrows inside UI strings",
            !Regex("\"[^\"\\r\\n]*->[^\"\\r\\n]*\"").containsMatchIn(hudSrc),
        )
    }
}
