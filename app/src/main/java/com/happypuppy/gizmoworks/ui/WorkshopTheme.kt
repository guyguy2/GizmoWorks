package com.happypuppy.gizmoworks.ui

import kotlin.math.pow
import kotlin.math.sin

/**
 * Pure-Kotlin Option A dark-first color tokens and WCAG contrast calculator.
 * Zero android.* or com.badlogic.gdx.* imports so ThemeContrastTest runs directly on JVM.
 */
object WorkshopTheme {
    const val BG_CANVAS = 0x0B1020
    const val SURFACE_HUD = 0x11182C
    const val SURFACE_CARD_ELEVATED = 0x18223D
    const val SURFACE_PRESSED = 0x10182E
    const val SURFACE_DISABLED = 0x0E1528
    const val BORDER_SUBTLE = 0x2B3A5C
    const val BUTTON_OUTLINE = 0x101420
    const val BUTTON_BEVEL_LIGHT = 0x475B82
    const val BUTTON_BEVEL_DARK = 0x0A0F1D
    const val SCRIM_MODAL = 0x070B16

    const val TEXT_PRIMARY = 0xF8FAFC
    const val TEXT_SECONDARY = 0x94A3B8

    const val ACCENT_PRIMARY = 0x22D3EE
    const val ACCENT_WARN = 0xF59E0B
    const val ACCENT_DANGER = 0xFB7185
    const val ACCENT_SUCCESS = 0x34D399

    const val TEXT_ON_ACCENT = 0x07101F

    fun relativeLuminance(rgbHex: Int): Double {
        val r = ((rgbHex ushr 16) and 0xFF) / 255.0
        val g = ((rgbHex ushr 8) and 0xFF) / 255.0
        val b = (rgbHex and 0xFF) / 255.0
        fun lin(c: Double): Double =
            if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        return 0.2126 * lin(r) + 0.7152 * lin(g) + 0.0722 * lin(b)
    }

    fun contrastRatio(fgHex: Int, bgHex: Int): Double {
        val l1 = relativeLuminance(fgHex)
        val l2 = relativeLuminance(bgHex)
        val lighter = maxOf(l1, l2)
        val darker = minOf(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }
}

/**
 * Pure-Kotlin reduced-motion visual policy shared between [ContraptionRenderer]
 * and JVM unit tests (zero android.* or com.badlogic.gdx.* imports).
 */
object WorkshopMotionPolicy {
    fun allowParticles(reducedMotion: Boolean): Boolean = !reducedMotion

    fun socketPulseOffset(animClock: Float, reducedMotion: Boolean): Float =
        if (reducedMotion) 0f else 4f * sin((animClock * 7f).toDouble()).toFloat()

    fun windStreamlinePhase(animClock: Float, index: Int, reducedMotion: Boolean): Float =
        if (reducedMotion) ((index * 0.25f) % 1f) else ((animClock * 1.9f + index * 0.25f) % 1f)

    fun fanBladeAngle(baseAngleDeg: Float, animClock: Float, powered: Boolean, reducedMotion: Boolean): Float =
        if (powered && !reducedMotion) animClock * 720f else baseAngleDeg

    fun isAlternateAnimationFrame(animClock: Float, hz: Float, active: Boolean, reducedMotion: Boolean): Boolean =
        active && !reducedMotion && ((animClock * hz).toInt() % 2 != 0)
}

/**
 * Pure-Kotlin accessibility & minimum touch-target contract for Workshop controls.
 * At Pixel_10 landscape height (411.4 dp mapped to 540 virtual units), 64u ~= 48.8 dp >= 48 dp.
 */
data class UiControlSpec(
    val id: String,
    val contentDescription: String,
    val iconOnly: Boolean,
    val minWidth: Float = WorkshopUiControls.MIN_TOUCH_TARGET,
    val minHeight: Float = WorkshopUiControls.MIN_TOUCH_TARGET,
)

/**
 * Canonical registry of icon-only Workshop controls, accessible content descriptions,
 * and shared HUD sizing metrics (zero android.* or com.badlogic.gdx.* imports).
 */
object WorkshopUiControls {
    /** 64 virtual units = 48.76 dp on 411.4 dp landscape phones (Pixel_10), meeting >= 48 dp. */
    const val MIN_TOUCH_TARGET = 64f
    const val TOP_HUD_BTN_SIZE = 64f
    const val TOP_HUD_BTN_VISUAL_H = 48f
    const val TOP_HUD_PLAY_W = 68f
    const val TOP_HUD_GAP = 6f
    const val TOP_HUD_RIGHT_MARGIN = 8f
    const val TOP_HUD_TITLE_MIN_WIDTH = 360f
    const val TOP_HUD_SANDBOX_TITLE_MIN_WIDTH = 240f

    // Top Workshop HUD
    val PLAY_STOP = UiControlSpec("play_stop", "Play simulation", iconOnly = true, minWidth = TOP_HUD_PLAY_W, minHeight = MIN_TOUCH_TARGET)
    val STOP_SIM = UiControlSpec("stop_sim", "Stop simulation", iconOnly = true, minWidth = TOP_HUD_PLAY_W, minHeight = MIN_TOUCH_TARGET)
    val PAUSE = UiControlSpec("pause", "Pause workshop", iconOnly = true)
    val UNDO = UiControlSpec("undo", "Undo", iconOnly = true)
    val REDO = UiControlSpec("redo", "Redo", iconOnly = true)
    val GRID = UiControlSpec("grid", "Toggle snap grid", iconOnly = true)
    val FIT = UiControlSpec("fit", "Fit camera", iconOnly = true)
    val HINT = UiControlSpec("hint", "Hint", iconOnly = true)
    val BLUEPRINT = UiControlSpec("blueprint", "Toggle blueprint ghost", iconOnly = true, minWidth = MIN_TOUCH_TARGET, minHeight = MIN_TOUCH_TARGET)
    val DISMISS_HINT = UiControlSpec("dismiss_hint", "Dismiss hint", iconOnly = true)
    val ENV = UiControlSpec("env", "Sandbox environment", iconOnly = true)
    val SLOTS = UiControlSpec("slots", "Sandbox save slots", iconOnly = true)
    val SPEED = UiControlSpec("speed", "Toggle 2x speed", iconOnly = true)

    // Contextual Selection Bar
    val ROT_CCW = UiControlSpec("rot_ccw", "Rotate counter-clockwise", iconOnly = true)
    val ROT_CW = UiControlSpec("rot_cw", "Rotate clockwise", iconOnly = true)
    val FLIP = UiControlSpec("flip", "Flip horizontally", iconOnly = true)
    val NUDGE_LEFT = UiControlSpec("nudge_left", "Nudge left", iconOnly = true)
    val NUDGE_UP = UiControlSpec("nudge_up", "Nudge up", iconOnly = true)
    val NUDGE_DOWN = UiControlSpec("nudge_down", "Nudge down", iconOnly = true)
    val NUDGE_RIGHT = UiControlSpec("nudge_right", "Nudge right", iconOnly = true)
    val LINK = UiControlSpec("link", "Connect wire or belt", iconOnly = true)
    val DELETE = UiControlSpec("delete", "Delete selected part", iconOnly = true)

    // Parts Dock
    val DOCK_PREV = UiControlSpec("dock_prev", "Previous parts page", iconOnly = true, minWidth = 72f, minHeight = MIN_TOUCH_TARGET)
    val DOCK_NEXT = UiControlSpec("dock_next", "Next parts page", iconOnly = true, minWidth = 72f, minHeight = MIN_TOUCH_TARGET)

    // Title Utility Bar & Navigation
    val HELP = UiControlSpec("help", "How to tinker", iconOnly = true, minWidth = 84f, minHeight = MIN_TOUCH_TARGET)
    val SETTINGS = UiControlSpec("settings", "Settings", iconOnly = true, minWidth = 84f, minHeight = MIN_TOUCH_TARGET)
    val INFO = UiControlSpec("info", "About", iconOnly = true, minWidth = 84f, minHeight = MIN_TOUCH_TARGET)
    val BACK = UiControlSpec("back", "Back", iconOnly = true, minWidth = MIN_TOUCH_TARGET, minHeight = MIN_TOUCH_TARGET)

    // Pause & Solved Modals
    val RESUME = UiControlSpec("resume", "Resume", iconOnly = true, minWidth = 240f, minHeight = MIN_TOUCH_TARGET)
    val RESET = UiControlSpec("reset", "Reset blueprint", iconOnly = true, minWidth = MIN_TOUCH_TARGET, minHeight = MIN_TOUCH_TARGET)
    val CHAPTERS = UiControlSpec("chapters", "Chapters", iconOnly = true, minWidth = MIN_TOUCH_TARGET, minHeight = MIN_TOUCH_TARGET)
    val HOME = UiControlSpec("home", "Home", iconOnly = true, minWidth = MIN_TOUCH_TARGET, minHeight = MIN_TOUCH_TARGET)
    val NEXT = UiControlSpec("next", "Next puzzle", iconOnly = true, minWidth = 240f, minHeight = MIN_TOUCH_TARGET)
    val REPLAY = UiControlSpec("replay", "Replay puzzle", iconOnly = true, minWidth = 116f, minHeight = MIN_TOUCH_TARGET)
    val EDIT_BLUEPRINT = UiControlSpec("edit_blueprint", "Edit blueprint", iconOnly = true, minWidth = 116f, minHeight = MIN_TOUCH_TARGET)

    // Sheet Controls
    val CLOSE = UiControlSpec("close", "Close", iconOnly = true, minWidth = MIN_TOUCH_TARGET, minHeight = MIN_TOUCH_TARGET)
    val SAVE_SLOT = UiControlSpec("save_slot", "Save to slot", iconOnly = true, minWidth = MIN_TOUCH_TARGET, minHeight = MIN_TOUCH_TARGET)
    val LOAD_SLOT = UiControlSpec("load_slot", "Load from slot", iconOnly = true, minWidth = MIN_TOUCH_TARGET, minHeight = MIN_TOUCH_TARGET)

    val ALL: List<UiControlSpec> = listOf(
        PLAY_STOP,
        STOP_SIM,
        PAUSE,
        UNDO,
        REDO,
        GRID,
        FIT,
        HINT,
        BLUEPRINT,
        DISMISS_HINT,
        ENV,
        SLOTS,
        SPEED,
        ROT_CCW,
        ROT_CW,
        FLIP,
        NUDGE_LEFT,
        NUDGE_UP,
        NUDGE_DOWN,
        NUDGE_RIGHT,
        LINK,
        DELETE,
        DOCK_PREV,
        DOCK_NEXT,
        HELP,
        SETTINGS,
        INFO,
        BACK,
        RESUME,
        RESET,
        CHAPTERS,
        HOME,
        NEXT,
        REPLAY,
        EDIT_BLUEPRINT,
        CLOSE,
        SAVE_SLOT,
        LOAD_SLOT,
    )

    private val byIdMap: Map<String, UiControlSpec> = ALL.associateBy { it.id }

    fun byId(id: String): UiControlSpec? = byIdMap[id]

    /**
     * Pure-Kotlin top HUD geometry check matching WorkshopHudAndModals.layoutTopHud().
     * Returns the left X coordinate of the leftmost button on the top HUD bar.
     */
    fun topHudLeftmostButtonX(
        worldW: Float,
        sandboxMode: Boolean,
        isZoomed: Boolean,
        safeRight: Float = 0f,
    ): Float {
        var x = worldW - safeRight - TOP_HUD_RIGHT_MARGIN
        x -= TOP_HUD_BTN_SIZE // Pause
        x -= TOP_HUD_GAP + TOP_HUD_PLAY_W // Play/Stop
        x -= TOP_HUD_GAP + TOP_HUD_BTN_SIZE // Speed
        x -= TOP_HUD_GAP + TOP_HUD_BTN_SIZE // Hint or Env
        if (sandboxMode) {
            x -= TOP_HUD_GAP + TOP_HUD_BTN_SIZE // Slots
        }
        x -= TOP_HUD_GAP + TOP_HUD_BTN_SIZE // Grid
        x -= TOP_HUD_GAP + TOP_HUD_BTN_SIZE // Redo
        x -= TOP_HUD_GAP + TOP_HUD_BTN_SIZE // Undo
        if (isZoomed) {
            x -= TOP_HUD_GAP + TOP_HUD_BTN_SIZE // Fit
        }
        return x
    }
}
