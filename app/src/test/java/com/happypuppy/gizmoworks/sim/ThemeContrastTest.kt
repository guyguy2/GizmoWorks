package com.happypuppy.gizmoworks.sim

import com.happypuppy.gizmoworks.ui.StartupSplashController
import com.happypuppy.gizmoworks.ui.WorkshopMotionPolicy
import com.happypuppy.gizmoworks.ui.WorkshopTheme
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeContrastTest {

    @Test
    fun primaryAndSecondaryTextMeetWcagAa45To1OnAllDarkSurfaces() {
        val darkSurfaces = listOf(
            WorkshopTheme.BG_CANVAS,
            WorkshopTheme.SURFACE_HUD,
            WorkshopTheme.SURFACE_CARD_ELEVATED,
        )
        for (bg in darkSurfaces) {
            val primaryRatio = WorkshopTheme.contrastRatio(WorkshopTheme.TEXT_PRIMARY, bg)
            val secondaryRatio = WorkshopTheme.contrastRatio(WorkshopTheme.TEXT_SECONDARY, bg)
            assertTrue("TEXT_PRIMARY vs #${bg.toString(16)} ratio=$primaryRatio < 4.5", primaryRatio >= 4.5)
            assertTrue("TEXT_SECONDARY vs #${bg.toString(16)} ratio=$secondaryRatio < 4.5", secondaryRatio >= 4.5)
        }
    }

    @Test
    fun uiAccentsMeetWcag3To1OnDarkSurfaces() {
        val accents = listOf(
            WorkshopTheme.ACCENT_PRIMARY,
            WorkshopTheme.ACCENT_WARN,
            WorkshopTheme.ACCENT_DANGER,
            WorkshopTheme.ACCENT_SUCCESS,
        )
        val surfaces = listOf(
            WorkshopTheme.BG_CANVAS,
            WorkshopTheme.SURFACE_HUD,
            WorkshopTheme.SURFACE_CARD_ELEVATED,
        )
        for (bg in surfaces) {
            for (fg in accents) {
                val ratio = WorkshopTheme.contrastRatio(fg, bg)
                assertTrue("Accent #${fg.toString(16)} vs #${bg.toString(16)} ratio=$ratio < 3.0", ratio >= 3.0)
            }
        }
    }

    @Test
    fun darkLabelOnFilledAccentCtaMeetsWcag45To1() {
        val accents = listOf(
            WorkshopTheme.ACCENT_PRIMARY,
            WorkshopTheme.ACCENT_WARN,
            WorkshopTheme.ACCENT_DANGER,
            WorkshopTheme.ACCENT_SUCCESS,
        )
        for (bg in accents) {
            val ratio = WorkshopTheme.contrastRatio(WorkshopTheme.TEXT_ON_ACCENT, bg)
            assertTrue("TEXT_ON_ACCENT vs #${bg.toString(16)} ratio=$ratio < 4.5", ratio >= 4.5)
        }
    }

    @Test
    fun textPrimaryMeetsContrastAgainstModalScrim() {
        val ratioScrim = WorkshopTheme.contrastRatio(WorkshopTheme.TEXT_PRIMARY, WorkshopTheme.SCRIM_MODAL)
        assertTrue("TEXT_PRIMARY vs SCRIM_MODAL ratio=$ratioScrim < 12.0", ratioScrim >= 12.0)
    }

    @Test
    fun startupSplashClampsDtSupportsTapToSkipAndHonorsReducedMotion() {
        val splash = StartupSplashController()
        assertTrue(splash.isActive)
        // Cold-start spike dt=10s is clamped to 0.05s, so splash does not vanish immediately
        splash.step(10f, reducedMotion = false)
        assertTrue(splash.isActive)

        val rmSplash = StartupSplashController()
        rmSplash.step(0.05f, reducedMotion = true)
        assertEquals(1f, rmSplash.contentScale, 0.001f)
        assertEquals(1f, rmSplash.contentAlpha, 0.001f)

        assertTrue(splash.skip())
        assertFalse(splash.isActive)
    }

    @Test
    fun startupSplashRevealsUnderlyingTitleScreenDuringSecondHalfOfFadeOut() {
        val splash = StartupSplashController()
        // Advance through fade-in (0.22s) + hold (0.90s) + first quarter of fade-out (0.07s) = 1.19s
        repeat(24) { splash.step(0.05f, reducedMotion = false) } // 1.20s
        assertTrue(splash.isActive)
        assertFalse("Underlying screen must stay hidden before midpoint of fade-out", splash.isRevealingUnderlying)

        // Advance into second half of fade-out (1.26s..1.40s)
        repeat(2) { splash.step(0.05f, reducedMotion = false) } // 1.30s
        assertTrue("Splash must still be active during backdrop fade-out", splash.isActive)
        assertTrue("Splash must reveal underlying Title Screen during second half of fade-out", splash.isRevealingUnderlying)

        val cwd = File(System.getProperty("user.dir") ?: ".")
        val appDir = if (File(cwd, "src/main/java").exists()) cwd else File(cwd, "app")
        val hudSrc = File(appDir, "src/main/java/com/happypuppy/gizmoworks/ui/WorkshopHudAndModals.kt").readText()
        assertTrue(
            "WorkshopHudAndModals must render underlying title screen when splash.isRevealingUnderlying",
            hudSrc.contains("if (splash.isRevealingUnderlying)") && hudSrc.contains("renderTitleScreen"),
        )
    }

    @Test
    fun interactiveButtonActiveAndInactiveColorPairsMeetWcagContrast() {
        val pairs = listOf(
            "LINK inactive" to (WorkshopTheme.ACCENT_PRIMARY to WorkshopTheme.SURFACE_CARD_ELEVATED),
            "LINK active" to (WorkshopTheme.TEXT_ON_ACCENT to WorkshopTheme.ACCENT_PRIMARY),
            "GRID active" to (WorkshopTheme.TEXT_ON_ACCENT to WorkshopTheme.ACCENT_PRIMARY),
            "HINT/SPEED active" to (WorkshopTheme.TEXT_ON_ACCENT to WorkshopTheme.ACCENT_WARN),
            "PLAY active" to (WorkshopTheme.TEXT_ON_ACCENT to WorkshopTheme.ACCENT_SUCCESS),
            "STOP/DELETE active" to (WorkshopTheme.TEXT_ON_ACCENT to WorkshopTheme.ACCENT_DANGER),
            "DOCK connector active badge" to (WorkshopTheme.TEXT_ON_ACCENT to WorkshopTheme.ACCENT_PRIMARY),
            "Settings pill ON" to (WorkshopTheme.TEXT_ON_ACCENT to WorkshopTheme.ACCENT_PRIMARY),
            "Settings pill OFF" to (WorkshopTheme.TEXT_SECONDARY to WorkshopTheme.BG_CANVAS),
        )
        for ((name, pair) in pairs) {
            val ratio = WorkshopTheme.contrastRatio(pair.first, pair.second)
            assertTrue("$name contrast ratio=$ratio < 4.5", ratio >= 4.5)
        }
    }

    @Test
    fun reducedMotionPolicySuppressesParticlesPulsesScrollAndHighFreqFlicker() {
        assertFalse(WorkshopMotionPolicy.allowParticles(reducedMotion = true))
        assertTrue(WorkshopMotionPolicy.allowParticles(reducedMotion = false))

        assertEquals(0f, WorkshopMotionPolicy.socketPulseOffset(1.23f, reducedMotion = true), 0.0001f)
        assertEquals(0.25f, WorkshopMotionPolicy.windStreamlinePhase(5.0f, 1, reducedMotion = true), 0.0001f)
        assertEquals(30f, WorkshopMotionPolicy.fanBladeAngle(30f, 2.5f, powered = true, reducedMotion = true), 0.0001f)
        assertFalse(WorkshopMotionPolicy.isAlternateAnimationFrame(0.15f, 12f, active = true, reducedMotion = true))

        // Active motion when reducedMotion is false
        assertTrue(WorkshopMotionPolicy.fanBladeAngle(30f, 2.5f, powered = true, reducedMotion = false) != 30f)
        assertTrue(WorkshopMotionPolicy.isAlternateAnimationFrame(0.10f, 12f, active = true, reducedMotion = false))
    }
}
