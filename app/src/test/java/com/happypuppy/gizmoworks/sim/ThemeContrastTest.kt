package com.happypuppy.gizmoworks.sim

import com.happypuppy.gizmoworks.ui.StartupSplashController
import com.happypuppy.gizmoworks.ui.WorkshopTheme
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
}
