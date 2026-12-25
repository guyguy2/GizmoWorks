package com.happypuppy.gizmoworks.ui

import com.happypuppy.gizmoworks.sim.WorkshopConstants

/**
 * Axis-aligned rectangle in Y-up virtual world coordinates (`960 x 540`).
 * Pure-Kotlin (zero android.* or com.badlogic.gdx.* imports) so JVM layout tests share
 * the exact same geometry used by [WorkshopHudAndModals].
 */
data class HitRect(
    var x: Float = 0f,
    var y: Float = 0f,
    var w: Float = 0f,
    var h: Float = 0f,
) {
    val centerX: Float
        get() = x + w * 0.5f

    val centerY: Float
        get() = y + h * 0.5f

    val right: Float
        get() = x + w

    val top: Float
        get() = y + h

    fun set(nx: Float, ny: Float, nw: Float, nh: Float): HitRect {
        x = nx
        y = ny
        w = nw
        h = nh
        return this
    }

    fun set(other: HitRect): HitRect = set(other.x, other.y, other.w, other.h)

    fun contains(px: Float, py: Float): Boolean =
        w > 0f && h > 0f && px >= x && px <= x + w && py >= y && py <= y + h
}

/**
 * Display-cutout and gesture safe-area insets expressed in virtual UI coordinates.
 */
data class SafeInsets(
    val left: Float = 0f,
    val right: Float = 0f,
    val top: Float = 0f,
    val bottom: Float = 0f,
) {
    companion object {
        val ZERO = SafeInsets()
    }
}

/**
 * Pure-Kotlin typography scale tokens and optical vertical centering for `arcade_ui.fnt`
 * (`size=36`, uniform `48px` cell height, `27px` capital ink height).
 *
 * In Gizmo Works' `960 x 540` landscape viewport, `eqSp = 27.43 * scale` on a reference
 * phone density. All tokens downsample the 36px atlas (`<= 1.00`) for crisp linear filtering.
 */
object WorkshopTypography {
    const val FONT_ATLAS_EM_PX: Float = 36f
    const val FONT_CELL_PX: Float = 48f
    const val FONT_CAP_INK_PX: Float = 27f

    /**
     * `arcade_ui.fnt` stores every glyph in a `48px` cell (`base=36`, `yoffset=-1`), while
     * uppercase ink occupies rows `10..36` (midpoint `23.5px` from cell top). When libGDX
     * draws at `centerY + capHeight * 0.5f`, `ascent = base - capHeight = -12` shifts the
     * capital ink center `10.5 * scale` world units below `centerY`. Shifting `centerY` upward
     * by `CAP_OPTICAL_OFFSET * scale` centers uppercase/digit ink optically to within <= 1 atlas px.
     */
    const val CAP_OPTICAL_OFFSET: Float = 10.5f

    fun opticalCenterY(centerY: Float, scale: Float): Float =
        centerY + CAP_OPTICAL_OFFSET * scale

    // Hero / Splash title (<= 1.00)
    const val HERO_TITLE: Float = 0.72f           // ~19.8 sp

    // Modal & screen titles (target 0.62..0.68 -> 17.0..18.7 sp)
    const val MODAL_TITLE: Float = 0.64f          // ~17.6 sp
    const val MODAL_TITLE_COMPACT: Float = 0.62f  // ~17.0 sp

    // About app name (target 0.58..0.64 -> 15.9..17.6 sp)
    const val ABOUT_APP_NAME: Float = 0.62f       // ~17.0 sp

    // Primary CTAs (target 0.54..0.58 -> 14.8..15.9 sp)
    const val PRIMARY_CTA: Float = 0.56f          // ~15.4 sp

    // Settings, row, tab, and modal button labels (target 0.48..0.52 -> 13.2..14.3 sp)
    const val ROW_LABEL: Float = 0.50f            // ~13.7 sp
    const val BUTTON_LABEL: Float = 0.48f         // ~13.2 sp

    // Pills, subtitles, body copy, prompts, and tooltips (target 0.40..0.44 -> 11.0..12.1 sp)
    const val SUBTITLE: Float = 0.44f             // ~12.1 sp
    const val PILL_LABEL: Float = 0.42f           // ~11.5 sp
    const val BODY_COMPACT: Float = 0.40f         // ~11.0 sp

    // Parts dock badges (target 0.36..0.38 -> 9.9..10.4 sp)
    const val DOCK_BADGE: Float = 0.36f           // ~9.9 sp

    /**
     * Splits [text] into at most two lines so the first line fits within [maxWidth]
     * using [measureWidth]. Pure-Kotlin so both runtime hint banners (cached on change)
     * and JVM glyph-fit tests use identical wrapping logic.
     */
    fun wrapTwoLines(text: String, maxWidth: Float, measureWidth: (String) -> Float): Pair<String, String?> {
        if (measureWidth(text) <= maxWidth) return text to null
        var bestBreak = -1
        var i = 0
        while (i < text.length) {
            if (text[i] == ' ') {
                val candidate = text.substring(0, i)
                if (measureWidth(candidate) <= maxWidth) {
                    bestBreak = i
                } else {
                    break
                }
            }
            i++
        }
        if (bestBreak <= 0) return text to null
        val line1 = text.substring(0, bestBreak).trimEnd()
        val line2 = text.substring(bestBreak + 1).trimStart()
        return line1 to line2.ifEmpty { null }
    }
}

/**
 * Pure-Kotlin modal and HUD layout geometry calculators shared between
 * [WorkshopHudAndModals] and JVM layout/glyph-fit unit tests.
 */
object WorkshopModalLayouts {

    // --- Parts Dock ---
    const val DOCK_PAD_X: Float = 6f
    const val DOCK_TILE_W: Float = 72f
    const val DOCK_TILE_H: Float = 64f
    const val DOCK_TILE_GAP_X: Float = 4f
    const val DOCK_TILE_GAP_Y: Float = 6f
    const val DOCK_ICON_MAX: Float = 32f
    const val DOCK_BADGE_OFFSET_Y: Float = 11f
    const val DOCK_PAGER_Y: Float = 16f
    const val DOCK_PAGER_H: Float = 64f

    // --- Intro Splash (centered vertically relative to worldH * 0.5f) ---
    data class IntroSplashSpec(
        val cx: Float,
        val logoAnchorY: Float,
        val presentsY: Float,
        val titleY: Float,
        val barX: Float,
        val barY: Float,
        val barW: Float,
        val skipY: Float,
    )

    fun introSplash(
        worldW: Float = WorkshopConstants.VIRTUAL_W,
        worldH: Float = WorkshopConstants.VIRTUAL_H,
    ): IntroSplashSpec {
        val cx = worldW * 0.5f
        val midY = worldH * 0.5f
        val barW = 220f
        return IntroSplashSpec(
            cx = cx,
            logoAnchorY = midY + 22f,
            presentsY = midY - 58f,
            titleY = midY - 104f,
            barX = cx - barW * 0.5f,
            barY = midY - 178f,
            barW = barW,
            skipY = midY - 206f,
        )
    }

    // --- Responsive Workshop HUD, Dock, Hint Banner, & Selection Bar Chrome ---
    data class WorkshopChromeSpec(
        val topHudY: Float,
        val topHudH: Float,
        val topHudHitBottom: Float,
        val topHudHitH: Float,
        val topHudLeftLabelX: Float,
        val topHudRightEdge: Float,
        val dockExpandedX: Float,
        val dockCollapsedX: Float,
        val dockBottom: Float,
        val dockTop: Float,
        val dockPanel: HitRect,
        val dockCollapsedPanel: HitRect,
        val hintBannerRect: HitRect,
        val hintBannerStage2Rect: HitRect,
        val hintBannerCloseRect: HitRect,
        val hintTextX: Float,
        val hintTextMaxW: Float,
        val hintSingleLineY: Float,
        val hintLine1Y: Float,
        val hintLine2Y: Float,
        val wiringPromptCx: Float,
        val wiringPromptCy: Float,
        val selectionBarStartX: Float,
        val selectionBarY: Float,
        val selectionBarBtnSize: Float,
        val selectionBarGap: Float,
    ) {
        fun dockTileRect(index: Int, out: HitRect = HitRect()): HitRect {
            val x0 = dockExpandedX + DOCK_PAD_X
            val topY = dockTop - 4f - DOCK_TILE_H
            val col = index % 2
            val row = index / 2
            return out.set(
                x0 + col * (DOCK_TILE_W + DOCK_TILE_GAP_X),
                topY - row * (DOCK_TILE_H + DOCK_TILE_GAP_Y),
                DOCK_TILE_W,
                DOCK_TILE_H,
            )
        }

        fun dockPrevPageRect(out: HitRect = HitRect()): HitRect =
            out.set(dockExpandedX + DOCK_PAD_X, dockBottom + 4f, DOCK_TILE_W, DOCK_PAGER_H)

        fun dockNextPageRect(out: HitRect = HitRect()): HitRect =
            out.set(
                dockExpandedX + DOCK_PAD_X + DOCK_TILE_W + DOCK_TILE_GAP_X,
                dockBottom + 4f,
                DOCK_TILE_W,
                DOCK_PAGER_H,
            )
    }

    fun workshopChrome(
        worldW: Float = WorkshopConstants.VIRTUAL_W,
        worldH: Float = WorkshopConstants.VIRTUAL_H,
        safeInsets: SafeInsets = SafeInsets.ZERO,
    ): WorkshopChromeSpec {
        val topHudH = WorkshopConstants.TOP_HUD_H
        val topHudY = (worldH - safeInsets.top - topHudH).coerceAtLeast(worldH * 0.5f)
        val hitH = WorkshopUiControls.MIN_TOUCH_TARGET
        val topHudHitBottom = (topHudY - (hitH - topHudH)).coerceAtLeast(0f)
        val topHudLeftLabelX = safeInsets.left + 14f
        val topHudRightEdge = worldW - safeInsets.right - WorkshopUiControls.TOP_HUD_RIGHT_MARGIN

        val dockExpandedX = worldW - safeInsets.right - WorkshopConstants.DOCK_EXPANDED_W - 4f
        val dockCollapsedX = worldW - safeInsets.right - WorkshopConstants.DOCK_COLLAPSED_W
        val dockTop = topHudY - 4f
        val dockBottom = WorkshopConstants.PLAYFIELD_BOTTOM + safeInsets.bottom
        val dockH = (dockTop - dockBottom).coerceAtLeast(380f)

        val hbX = safeInsets.left + 16f
        val hbW = minOf(740f, (dockExpandedX - 12f - hbX).coerceAtLeast(480f))
        val hbH = 72f
        val hbY = topHudY - hbH - 4f
        val hbRect = HitRect(hbX, hbY, hbW, hbH)
        val hbClose = HitRect(hbX + hbW - 68f, hbY + 4f, 64f, 64f)
        val hbStage2 = HitRect(hbClose.x - 8f - 64f, hbY + 4f, 64f, 64f)
        val hintTextX = hbX + 12f
        val hintTextMaxW = (hbStage2.x - 10f - hintTextX).coerceAtLeast(240f)

        return WorkshopChromeSpec(
            topHudY = topHudY,
            topHudH = topHudH,
            topHudHitBottom = topHudHitBottom,
            topHudHitH = hitH,
            topHudLeftLabelX = topHudLeftLabelX,
            topHudRightEdge = topHudRightEdge,
            dockExpandedX = dockExpandedX,
            dockCollapsedX = dockCollapsedX,
            dockBottom = dockBottom,
            dockTop = dockTop,
            dockPanel = HitRect(dockExpandedX, dockBottom, WorkshopConstants.DOCK_EXPANDED_W, dockH),
            dockCollapsedPanel = HitRect(dockCollapsedX, dockBottom, WorkshopConstants.DOCK_COLLAPSED_W, dockH),
            hintBannerRect = hbRect,
            hintBannerStage2Rect = hbStage2,
            hintBannerCloseRect = hbClose,
            hintTextX = hintTextX,
            hintTextMaxW = hintTextMaxW,
            hintSingleLineY = hbY + hbH * 0.5f,
            hintLine1Y = hbY + hbH * 0.5f + 11f,
            hintLine2Y = hbY + hbH * 0.5f - 11f,
            wiringPromptCx = (safeInsets.left + dockExpandedX) * 0.5f,
            wiringPromptCy = topHudY - 26f,
            selectionBarStartX = maxOf(16f, safeInsets.left + 8f),
            selectionBarY = maxOf(14f, safeInsets.bottom + 8f),
            selectionBarBtnSize = WorkshopUiControls.MIN_TOUCH_TARGET,
            selectionBarGap = 6f,
        )
    }

    private val defaultChrome: WorkshopChromeSpec = workshopChrome()

    fun dockTileRect(
        index: Int,
        out: HitRect = HitRect(),
        worldW: Float = WorkshopConstants.VIRTUAL_W,
        worldH: Float = WorkshopConstants.VIRTUAL_H,
        safeInsets: SafeInsets = SafeInsets.ZERO,
    ): HitRect = workshopChrome(worldW, worldH, safeInsets).dockTileRect(index, out)

    fun dockPrevPageRect(
        out: HitRect = HitRect(),
        worldW: Float = WorkshopConstants.VIRTUAL_W,
        worldH: Float = WorkshopConstants.VIRTUAL_H,
        safeInsets: SafeInsets = SafeInsets.ZERO,
    ): HitRect = workshopChrome(worldW, worldH, safeInsets).dockPrevPageRect(out)

    fun dockNextPageRect(
        out: HitRect = HitRect(),
        worldW: Float = WorkshopConstants.VIRTUAL_W,
        worldH: Float = WorkshopConstants.VIRTUAL_H,
        safeInsets: SafeInsets = SafeInsets.ZERO,
    ): HitRect = workshopChrome(worldW, worldH, safeInsets).dockNextPageRect(out)

    // --- Default 960x540 Hint Banner aliases ---
    val hintBannerRect: HitRect get() = defaultChrome.hintBannerRect
    val hintBannerStage2Rect: HitRect get() = defaultChrome.hintBannerStage2Rect
    val hintBannerCloseRect: HitRect get() = defaultChrome.hintBannerCloseRect
    val HINT_TEXT_X: Float get() = defaultChrome.hintTextX
    val HINT_TEXT_MAX_W: Float get() = defaultChrome.hintTextMaxW
    val HINT_SINGLE_LINE_Y: Float get() = defaultChrome.hintSingleLineY
    val HINT_LINE1_Y: Float get() = defaultChrome.hintLine1Y
    val HINT_LINE2_Y: Float get() = defaultChrome.hintLine2Y

    // --- Wiring Prompt Banner ---
    const val WIRING_PROMPT_CX: Float = 402f
    const val WIRING_PROMPT_CY: Float = 462f
    const val WIRING_PILL_PAD_X: Float = 24f
    const val WIRING_PILL_H: Float = 34f

    // --- Floating Tooltip Pill ---
    const val TOOLTIP_MIN_W: Float = 88f
    const val TOOLTIP_PAD_X: Float = 24f
    const val TOOLTIP_H: Float = 34f

    private fun safeCardOrigin(
        cw: Float,
        ch: Float,
        worldW: Float,
        worldH: Float,
        safeInsets: SafeInsets,
    ): Pair<Float, Float> {
        val availW = (worldW - safeInsets.left - safeInsets.right).coerceAtLeast(cw)
        val availH = (worldH - safeInsets.top - safeInsets.bottom).coerceAtLeast(ch)
        val cx = safeInsets.left + (availW - cw) * 0.5f
        val cy = safeInsets.bottom + (availH - ch) * 0.5f
        return cx to cy
    }

    // --- Title Screen ---
    data class TitleSpec(
        val card: HitRect,
        val campaignBtn: HitRect,
        val sandboxBtn: HitRect,
        val howToBtn: HitRect,
        val settingsBtn: HitRect,
        val aboutBtn: HitRect,
        val titleY: Float,
        val subtitleY: Float,
    )

    fun title(
        worldW: Float = WorkshopConstants.VIRTUAL_W,
        worldH: Float = WorkshopConstants.VIRTUAL_H,
        safeInsets: SafeInsets = SafeInsets.ZERO,
    ): TitleSpec {
        val cw = 560f
        val ch = 428f
        val (cx, cy) = safeCardOrigin(cw, ch, worldW, worldH, safeInsets)
        val bw = 440f
        val bx = cx + (cw - bw) * 0.5f
        val utilW = 84f
        val utilH = 64f
        val utilGap = 24f
        val rowW = utilW * 3f + utilGap * 2f
        val rowX = cx + (cw - rowW) * 0.5f
        val rowY = cy + 36f
        return TitleSpec(
            card = HitRect(cx, cy, cw, ch),
            campaignBtn = HitRect(bx, cy + 216f, bw, 64f),
            sandboxBtn = HitRect(bx, cy + 132f, bw, 64f),
            howToBtn = HitRect(rowX, rowY, utilW, utilH),
            settingsBtn = HitRect(rowX + utilW + utilGap, rowY, utilW, utilH),
            aboutBtn = HitRect(rowX + (utilW + utilGap) * 2f, rowY, utilW, utilH),
            titleY = cy + 372f,
            subtitleY = cy + 318f,
        )
    }

    // --- Chapter Select ---
    data class ChapterSelectSpec(
        val card: HitRect,
        val backBtn: HitRect,
        val tabs: List<HitRect>,
        val puzzleCards: List<HitRect>,
        val headerCx: Float,
        val headerY: Float,
        val cardTextPadX: Float,
        val cardTitleOffsetFromTop: Float,
        val cardGoalOffsetY: Float,
        val cardStarYOffset: Float,
    )

    fun chapterSelect(
        worldW: Float = WorkshopConstants.VIRTUAL_W,
        worldH: Float = WorkshopConstants.VIRTUAL_H,
        safeInsets: SafeInsets = SafeInsets.ZERO,
    ): ChapterSelectSpec {
        val cw = 880f
        val ch = 496f
        val (cx, cy) = safeCardOrigin(cw, ch, worldW, worldH, safeInsets)
        val backBtn = HitRect(cx + 20f, cy + ch - 76f, 64f, 64f)

        val tabW = 156f
        val tabGap = 10f
        val tabX0 = cx + 30f
        val tabY = cy + ch - 150f
        val tabs = List(5) { i -> HitRect(tabX0 + i * (tabW + tabGap), tabY, tabW, 64f) }

        val cardW = 264f
        val cardH = 148f
        val gapX = 16f
        val gapY = 14f
        val gridX0 = cx + 28f
        val row0Y = cy + 182f
        val cards = List(6) { i ->
            val col = i % 3
            val row = i / 3
            HitRect(gridX0 + col * (cardW + gapX), row0Y - row * (cardH + gapY), cardW, cardH)
        }
        return ChapterSelectSpec(
            card = HitRect(cx, cy, cw, ch),
            backBtn = backBtn,
            tabs = tabs,
            puzzleCards = cards,
            headerCx = cx + cw * 0.5f + 16f,
            headerY = cy + ch - 44f,
            cardTextPadX = 12f,
            cardTitleOffsetFromTop = 28f,
            cardGoalOffsetY = 76f,
            cardStarYOffset = 28f,
        )
    }

    // --- Pause Modal ---
    data class PauseSpec(
        val card: HitRect,
        val resumeBtn: HitRect,
        val resetBtn: HitRect,
        val settingsBtn: HitRect,
        val chaptersBtn: HitRect,
        val homeBtn: HitRect,
        val titleY: Float,
    )

    fun pause(
        sandboxMode: Boolean,
        worldW: Float = WorkshopConstants.VIRTUAL_W,
        worldH: Float = WorkshopConstants.VIRTUAL_H,
        safeInsets: SafeInsets = SafeInsets.ZERO,
    ): PauseSpec {
        val cw = 440f
        val ch = 304f
        val (cx, cy) = safeCardOrigin(cw, ch, worldW, worldH, safeInsets)
        val resumeBtn = HitRect(cx + (cw - 240f) * 0.5f, cy + 144f, 240f, 64f)
        val sz = 64f
        val gap = 16f
        val rowY = cy + 40f
        return if (sandboxMode) {
            val rowW = sz * 3f + gap * 2f
            val sx = cx + (cw - rowW) * 0.5f
            PauseSpec(
                card = HitRect(cx, cy, cw, ch),
                resumeBtn = resumeBtn,
                resetBtn = HitRect(sx, rowY, sz, sz),
                settingsBtn = HitRect(sx + sz + gap, rowY, sz, sz),
                chaptersBtn = HitRect(0f, 0f, 0f, 0f),
                homeBtn = HitRect(sx + (sz + gap) * 2f, rowY, sz, sz),
                titleY = cy + 256f,
            )
        } else {
            val rowW = sz * 4f + gap * 3f
            val sx = cx + (cw - rowW) * 0.5f
            PauseSpec(
                card = HitRect(cx, cy, cw, ch),
                resumeBtn = resumeBtn,
                resetBtn = HitRect(sx, rowY, sz, sz),
                settingsBtn = HitRect(sx + sz + gap, rowY, sz, sz),
                chaptersBtn = HitRect(sx + (sz + gap) * 2f, rowY, sz, sz),
                homeBtn = HitRect(sx + (sz + gap) * 3f, rowY, sz, sz),
                titleY = cy + 256f,
            )
        }
    }

    // --- Solved Modal ---
    data class SolvedSpec(
        val card: HitRect,
        val nextBtn: HitRect,
        val replayBtn: HitRect,
        val editBtn: HitRect,
        val titleY: Float,
        val starY: Float,
        val starSpacing: Float,
        val statsY: Float,
    )

    fun solved(
        worldW: Float = WorkshopConstants.VIRTUAL_W,
        worldH: Float = WorkshopConstants.VIRTUAL_H,
        safeInsets: SafeInsets = SafeInsets.ZERO,
    ): SolvedSpec {
        val cw = 460f
        val ch = 356f
        val (cx, cy) = safeCardOrigin(cw, ch, worldW, worldH, safeInsets)
        val nextBtn = HitRect(cx + (cw - 240f) * 0.5f, cy + 120f, 240f, 64f)
        val secW = 116f
        val secH = 64f
        val secGap = 20f
        val sx = cx + (cw - (secW * 2f + secGap)) * 0.5f
        return SolvedSpec(
            card = HitRect(cx, cy, cw, ch),
            nextBtn = nextBtn,
            replayBtn = HitRect(sx, cy + 32f, secW, secH),
            editBtn = HitRect(sx + secW + secGap, cy + 32f, secW, secH),
            titleY = cy + 312f,
            starY = cy + 260f,
            starSpacing = 48f,
            statsY = cy + 212f,
        )
    }

    // --- How To Tinker Sheet ---
    data class HowToSpec(
        val card: HitRect,
        val closeBtn: HitRect,
        val stepCards: List<HitRect>,
        val titleY: Float,
        val iconY: Float,
        val stepTitleY: Float,
        val line1Y: Float,
        val line2Y: Float,
    )

    fun howTo(
        worldW: Float = WorkshopConstants.VIRTUAL_W,
        worldH: Float = WorkshopConstants.VIRTUAL_H,
        safeInsets: SafeInsets = SafeInsets.ZERO,
    ): HowToSpec {
        val cw = 860f
        val ch = 428f
        val (cx, cy) = safeCardOrigin(cw, ch, worldW, worldH, safeInsets)
        val cardW = 260f
        val cardGap = 16f
        val stepCards = List(3) { i -> HitRect(cx + 24f + i * (cardW + cardGap), cy + 28f, cardW, 304f) }
        return HowToSpec(
            card = HitRect(cx, cy, cw, ch),
            closeBtn = HitRect(cx + cw - 80f, cy + ch - 76f, 64f, 64f),
            stepCards = stepCards,
            titleY = cy + ch - 44f,
            iconY = cy + 276f,
            stepTitleY = cy + 220f,
            line1Y = cy + 158f,
            line2Y = cy + 110f,
        )
    }

    // --- Settings Sheet (widened 720 -> 860) ---
    data class SettingsSpec(
        val card: HitRect,
        val closeBtn: HitRect,
        val rows: List<HitRect>,
        val titleX: Float,
        val titleY: Float,
        val rowIconSize: Float,
        val rowLeftPad: Float,
        val rowIconGap: Float,
        val pillStandardW: Float,
        val pillAssistW: Float,
        val pillH: Float,
        val pillRightPad: Float,
    ) {
        fun pillRectFor(rowIndex: Int, out: HitRect = HitRect()): HitRect {
            val r = rows[rowIndex]
            val pw = if (rowIndex == 3 || rowIndex == 5) pillAssistW else pillStandardW
            return out.set(r.x + r.w - pw - pillRightPad, r.y + (r.h - pillH) * 0.5f, pw, pillH)
        }
    }

    fun settings(
        worldW: Float = WorkshopConstants.VIRTUAL_W,
        worldH: Float = WorkshopConstants.VIRTUAL_H,
        safeInsets: SafeInsets = SafeInsets.ZERO,
    ): SettingsSpec {
        val cw = 860f
        val ch = 460f
        val (cx, cy) = safeCardOrigin(cw, ch, worldW, worldH, safeInsets)
        val pad = 28f
        val colGap = 24f
        val rowW = (cw - pad * 2f - colGap) * 0.5f // 390f
        val rowH = 64f
        val stride = 82f
        val rows = List(8) { i ->
            val col = i / 4
            val row = i % 4
            HitRect(cx + pad + col * (rowW + colGap), cy + 292f - row * stride, rowW, rowH)
        }
        return SettingsSpec(
            card = HitRect(cx, cy, cw, ch),
            closeBtn = HitRect(cx + cw - 80f, cy + ch - 76f, 64f, 64f),
            rows = rows,
            titleX = cx + pad,
            titleY = cy + ch - 44f,
            rowIconSize = 26f,
            rowLeftPad = 16f,
            rowIconGap = 12f,
            pillStandardW = 72f,
            pillAssistW = 114f,
            pillH = 36f,
            pillRightPad = 14f,
        )
    }

    // --- Reset Confirm Sheet (widened 420x220 -> 480x264) ---
    data class ResetConfirmSpec(
        val card: HitRect,
        val cancelBtn: HitRect,
        val resetBtn: HitRect,
        val titleY: Float,
        val bodyY: Float,
        val btnIconSize: Float,
        val btnIconGap: Float,
    )

    fun resetConfirm(
        worldW: Float = WorkshopConstants.VIRTUAL_W,
        worldH: Float = WorkshopConstants.VIRTUAL_H,
        safeInsets: SafeInsets = SafeInsets.ZERO,
    ): ResetConfirmSpec {
        val cw = 480f
        val ch = 264f
        val (cx, cy) = safeCardOrigin(cw, ch, worldW, worldH, safeInsets)
        val btnW = 200f
        val btnH = 64f
        val gap = 24f
        return ResetConfirmSpec(
            card = HitRect(cx, cy, cw, ch),
            cancelBtn = HitRect(cx + 28f, cy + 32f, btnW, btnH),
            resetBtn = HitRect(cx + 28f + btnW + gap, cy + 32f, btnW, btnH),
            titleY = cy + 212f,
            bodyY = cy + 152f,
            btnIconSize = 22f,
            btnIconGap = 10f,
        )
    }

    // --- About Sheet (widened 500x368 -> 600x424, trust pill 272x26 -> 420x36) ---
    data class AboutSpec(
        val card: HitRect,
        val closeBtn: HitRect,
        val trustPill: HitRect,
        val privacyBtn: HitRect,
        val rateBtn: HitRect,
        val logoSize: Float,
        val logoBottomY: Float,
        val appNameY: Float,
        val versionY: Float,
        val footerY: Float,
    )

    fun about(
        worldW: Float = WorkshopConstants.VIRTUAL_W,
        worldH: Float = WorkshopConstants.VIRTUAL_H,
        safeInsets: SafeInsets = SafeInsets.ZERO,
    ): AboutSpec {
        val cw = 600f
        val ch = 424f
        val (cx, cy) = safeCardOrigin(cw, ch, worldW, worldH, safeInsets)
        val midX = cx + cw * 0.5f
        val pillW = 420f
        val pillH = 36f
        val btnW = 248f
        val btnH = 64f
        val btnGap = 24f
        return AboutSpec(
            card = HitRect(cx, cy, cw, ch),
            closeBtn = HitRect(cx + cw - 78f, cy + ch - 76f, 64f, 64f),
            trustPill = HitRect(midX - pillW * 0.5f, cy + 178f, pillW, pillH),
            privacyBtn = HitRect(cx + 40f, cy + 30f, btnW, btnH),
            rateBtn = HitRect(cx + 40f + btnW + btnGap, cy + 30f, btnW, btnH),
            logoSize = 84f,
            logoBottomY = cy + 322f,
            appNameY = cy + 288f,
            versionY = cy + 244f,
            footerY = cy + 136f,
        )
    }

    // --- Sandbox Environment Sheet ---
    data class SandboxEnvSpec(
        val card: HitRect,
        val closeBtn: HitRect,
        val gravBtns: List<HitRect>,
        val airBtns: List<HitRect>,
        val bgBtns: List<HitRect>,
        val templateBtns: List<HitRect>,
        val titleX: Float,
        val titleY: Float,
        val gravLabelY: Float,
        val airLabelY: Float,
        val bgLabelY: Float,
        val templateLabelY: Float,
    )

    fun sandboxEnv(
        worldW: Float = WorkshopConstants.VIRTUAL_W,
        worldH: Float = WorkshopConstants.VIRTUAL_H,
        safeInsets: SafeInsets = SafeInsets.ZERO,
    ): SandboxEnvSpec {
        val cw = 820f
        val ch = 508f
        val (cx, cy) = safeCardOrigin(cw, ch, worldW, worldH, safeInsets)
        val x0 = cx + 28f
        return SandboxEnvSpec(
            card = HitRect(cx, cy, cw, ch),
            closeBtn = HitRect(cx + cw - 80f, cy + ch - 72f, 64f, 64f),
            gravBtns = List(4) { i -> HitRect(x0 + i * (182f + 12f), cy + 346f, 182f, 64f) },
            airBtns = List(3) { i -> HitRect(x0 + i * (246f + 13f), cy + 236f, 246f, 64f) },
            bgBtns = List(5) { i -> HitRect(x0 + i * (144f + 11f), cy + 126f, 144f, 64f) },
            templateBtns = List(3) { i -> HitRect(x0 + i * (246f + 13f), cy + 16f, 246f, 64f) },
            titleX = x0,
            titleY = cy + ch - 40f,
            gravLabelY = cy + 426f,
            airLabelY = cy + 318f,
            bgLabelY = cy + 208f,
            templateLabelY = cy + 98f,
        )
    }

    // --- Sandbox Save Slots Sheet ---
    data class SandboxSlotsSpec(
        val card: HitRect,
        val closeBtn: HitRect,
        val infoCards: List<HitRect>,
        val saveBtns: List<HitRect>,
        val loadBtns: List<HitRect>,
        val titleX: Float,
        val titleY: Float,
        val rowTextX: Float,
    )

    fun sandboxSlots(
        worldW: Float = WorkshopConstants.VIRTUAL_W,
        worldH: Float = WorkshopConstants.VIRTUAL_H,
        safeInsets: SafeInsets = SafeInsets.ZERO,
    ): SandboxSlotsSpec {
        val cw = 740f
        val ch = 508f
        val (cx, cy) = safeCardOrigin(cw, ch, worldW, worldH, safeInsets)
        val pad = 28f
        val btnW = 64f
        val btnGap = 10f
        val loadBtns = mutableListOf<HitRect>()
        val saveBtns = mutableListOf<HitRect>()
        val infoCards = mutableListOf<HitRect>()
        for (i in 0 until 6) {
            val y = cy + 358f - i * 68f
            val loadBtn = HitRect(cx + cw - pad - btnW, y, btnW, 64f)
            val saveBtn = HitRect(loadBtn.x - btnGap - btnW, y, btnW, 64f)
            val cardW = saveBtn.x - (cx + pad) - btnGap
            loadBtns += loadBtn
            saveBtns += saveBtn
            infoCards += HitRect(cx + pad, y, cardW, 64f)
        }
        return SandboxSlotsSpec(
            card = HitRect(cx, cy, cw, ch),
            closeBtn = HitRect(cx + cw - 80f, cy + ch - 74f, 64f, 64f),
            infoCards = infoCards,
            saveBtns = saveBtns,
            loadBtns = loadBtns,
            titleX = cx + pad,
            titleY = cy + ch - 42f,
            rowTextX = cx + pad + 16f,
        )
    }
}
