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
    const val DOCK_TILE_H: Float = 56f
    const val DOCK_TILE_GAP_X: Float = 4f
    const val DOCK_TILE_GAP_Y: Float = 8f
    const val DOCK_ICON_MAX: Float = 32f
    const val DOCK_BADGE_OFFSET_Y: Float = 10f
    const val DOCK_PAGER_Y: Float = 16f
    const val DOCK_PAGER_H: Float = 48f

    fun dockTileRect(index: Int, out: HitRect = HitRect()): HitRect {
        val x0 = WorkshopConstants.DOCK_EXPANDED_X + DOCK_PAD_X
        val topY = WorkshopConstants.PLAYFIELD_TOP - DOCK_TILE_H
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
        out.set(WorkshopConstants.DOCK_EXPANDED_X + DOCK_PAD_X, DOCK_PAGER_Y, DOCK_TILE_W, DOCK_PAGER_H)

    fun dockNextPageRect(out: HitRect = HitRect()): HitRect =
        out.set(
            WorkshopConstants.DOCK_EXPANDED_X + DOCK_PAD_X + DOCK_TILE_W + DOCK_TILE_GAP_X,
            DOCK_PAGER_Y,
            DOCK_TILE_W,
            DOCK_PAGER_H,
        )

    // --- Hint Banner ---
    val hintBannerRect: HitRect = HitRect(24f, 418f, 712f, 64f)
    val hintBannerStage2Rect: HitRect = HitRect(620f, 426f, 52f, 48f)
    val hintBannerCloseRect: HitRect = HitRect(680f, 426f, 48f, 48f)
    const val HINT_TEXT_X: Float = 36f
    const val HINT_TEXT_MAX_W: Float = 574f // 36..610, leaves 10u gap before stage2 button at 620
    const val HINT_SINGLE_LINE_Y: Float = 450f
    const val HINT_LINE1_Y: Float = 461f
    const val HINT_LINE2_Y: Float = 439f

    // --- Wiring Prompt Banner ---
    const val WIRING_PROMPT_CX: Float = 402f
    const val WIRING_PROMPT_CY: Float = 462f
    const val WIRING_PILL_PAD_X: Float = 24f
    const val WIRING_PILL_H: Float = 34f

    // --- Floating Tooltip Pill ---
    const val TOOLTIP_MIN_W: Float = 88f
    const val TOOLTIP_PAD_X: Float = 24f
    const val TOOLTIP_H: Float = 34f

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

    fun title(worldW: Float = WorkshopConstants.VIRTUAL_W, worldH: Float = WorkshopConstants.VIRTUAL_H): TitleSpec {
        val cw = 560f
        val ch = 408f
        val cx = (worldW - cw) * 0.5f
        val cy = (worldH - ch) * 0.5f
        val bw = 440f
        val bx = cx + (cw - bw) * 0.5f
        val utilW = 84f
        val utilH = 52f
        val utilGap = 24f
        val rowW = utilW * 3f + utilGap * 2f
        val rowX = cx + (cw - rowW) * 0.5f
        val rowY = cy + 40f
        return TitleSpec(
            card = HitRect(cx, cy, cw, ch),
            campaignBtn = HitRect(bx, cy + 206f, bw, 58f),
            sandboxBtn = HitRect(bx, cy + 132f, bw, 56f),
            howToBtn = HitRect(rowX, rowY, utilW, utilH),
            settingsBtn = HitRect(rowX + utilW + utilGap, rowY, utilW, utilH),
            aboutBtn = HitRect(rowX + (utilW + utilGap) * 2f, rowY, utilW, utilH),
            titleY = cy + 352f,
            subtitleY = cy + 298f,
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
    ): ChapterSelectSpec {
        val cw = 880f
        val ch = 476f
        val cx = (worldW - cw) * 0.5f
        val cy = (worldH - ch) * 0.5f
        val backBtn = HitRect(cx + 20f, cy + ch - 66f, 56f, 48f)

        val tabW = 156f
        val tabGap = 10f
        val tabX0 = cx + 30f
        val tabY = cy + ch - 128f
        val tabs = List(5) { i -> HitRect(tabX0 + i * (tabW + tabGap), tabY, tabW, 48f) }

        val cardW = 264f
        val cardH = 140f
        val gapX = 16f
        val gapY = 16f
        val gridX0 = cx + 28f
        val row0Y = cy + 184f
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
            headerY = cy + ch - 42f,
            cardTextPadX = 12f,
            cardTitleOffsetFromTop = 28f,
            cardGoalOffsetY = 72f,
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
    ): PauseSpec {
        val cw = 440f
        val ch = 288f
        val cx = (worldW - cw) * 0.5f
        val cy = (worldH - ch) * 0.5f
        val resumeBtn = HitRect(cx + (cw - 240f) * 0.5f, cy + 136f, 240f, 56f)
        val sz = 56f
        val gap = 16f
        val rowY = cy + 42f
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
                titleY = cy + 240f,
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
                titleY = cy + 240f,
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

    fun solved(worldW: Float = WorkshopConstants.VIRTUAL_W, worldH: Float = WorkshopConstants.VIRTUAL_H): SolvedSpec {
        val cw = 460f
        val ch = 340f
        val cx = (worldW - cw) * 0.5f
        val cy = (worldH - ch) * 0.5f
        val nextBtn = HitRect(cx + (cw - 240f) * 0.5f, cy + 112f, 240f, 56f)
        val secW = 110f
        val secH = 52f
        val secGap = 20f
        val sx = cx + (cw - (secW * 2f + secGap)) * 0.5f
        return SolvedSpec(
            card = HitRect(cx, cy, cw, ch),
            nextBtn = nextBtn,
            replayBtn = HitRect(sx, cy + 36f, secW, secH),
            editBtn = HitRect(sx + secW + secGap, cy + 36f, secW, secH),
            titleY = cy + 294f,
            starY = cy + 242f,
            starSpacing = 48f,
            statsY = cy + 194f,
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

    fun howTo(worldW: Float = WorkshopConstants.VIRTUAL_W, worldH: Float = WorkshopConstants.VIRTUAL_H): HowToSpec {
        val cw = 860f
        val ch = 416f
        val cx = (worldW - cw) * 0.5f
        val cy = (worldH - ch) * 0.5f
        val cardW = 260f
        val cardGap = 16f
        val stepCards = List(3) { i -> HitRect(cx + 24f + i * (cardW + cardGap), cy + 36f, cardW, 284f) }
        return HowToSpec(
            card = HitRect(cx, cy, cw, ch),
            closeBtn = HitRect(cx + cw - 72f, cy + ch - 64f, 52f, 48f),
            stepCards = stepCards,
            titleY = cy + ch - 40f,
            iconY = cy + 272f,
            stepTitleY = cy + 218f,
            line1Y = cy + 158f,
            line2Y = cy + 112f,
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
            val pw = if (rowIndex == 3) pillAssistW else pillStandardW
            return out.set(r.x + r.w - pw - pillRightPad, r.y + (r.h - pillH) * 0.5f, pw, pillH)
        }
    }

    fun settings(worldW: Float = WorkshopConstants.VIRTUAL_W, worldH: Float = WorkshopConstants.VIRTUAL_H): SettingsSpec {
        val cw = 860f
        val ch = 448f
        val cx = (worldW - cw) * 0.5f
        val cy = (worldH - ch) * 0.5f
        val pad = 28f
        val colGap = 24f
        val rowW = (cw - pad * 2f - colGap) * 0.5f // 390f
        val rowH = 64f
        val stride = 82f
        val rows = List(8) { i ->
            val col = i / 4
            val row = i % 4
            HitRect(cx + pad + col * (rowW + colGap), cy + 282f - row * stride, rowW, rowH)
        }
        return SettingsSpec(
            card = HitRect(cx, cy, cw, ch),
            closeBtn = HitRect(cx + cw - 72f, cy + ch - 64f, 52f, 48f),
            rows = rows,
            titleX = cx + pad,
            titleY = cy + ch - 40f,
            rowIconSize = 26f,
            rowLeftPad = 16f,
            rowIconGap = 12f,
            pillStandardW = 72f,
            pillAssistW = 104f,
            pillH = 36f,
            pillRightPad = 14f,
        )
    }

    // --- Reset Confirm Sheet (widened 420x220 -> 480x250) ---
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
    ): ResetConfirmSpec {
        val cw = 480f
        val ch = 250f
        val cx = (worldW - cw) * 0.5f
        val cy = (worldH - ch) * 0.5f
        val btnW = 200f
        val btnH = 54f
        val gap = 24f
        return ResetConfirmSpec(
            card = HitRect(cx, cy, cw, ch),
            cancelBtn = HitRect(cx + 28f, cy + 30f, btnW, btnH),
            resetBtn = HitRect(cx + 28f + btnW + gap, cy + 30f, btnW, btnH),
            titleY = cy + 196f,
            bodyY = cy + 136f,
            btnIconSize = 22f,
            btnIconGap = 10f,
        )
    }

    // --- About Sheet (widened 500x368 -> 600x410, trust pill 272x26 -> 420x36) ---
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

    fun about(worldW: Float = WorkshopConstants.VIRTUAL_W, worldH: Float = WorkshopConstants.VIRTUAL_H): AboutSpec {
        val cw = 600f
        val ch = 410f
        val cx = (worldW - cw) * 0.5f
        val cy = (worldH - ch) * 0.5f
        val midX = cx + cw * 0.5f
        val pillW = 420f
        val pillH = 36f
        val btnW = 248f
        val btnH = 54f
        val btnGap = 24f
        return AboutSpec(
            card = HitRect(cx, cy, cw, ch),
            closeBtn = HitRect(cx + cw - 70f, cy + ch - 64f, 52f, 48f),
            trustPill = HitRect(midX - pillW * 0.5f, cy + 168f, pillW, pillH),
            privacyBtn = HitRect(cx + 40f, cy + 32f, btnW, btnH),
            rateBtn = HitRect(cx + 40f + btnW + btnGap, cy + 32f, btnW, btnH),
            logoSize = 84f,
            logoBottomY = cy + 308f,
            appNameY = cy + 276f,
            versionY = cy + 232f,
            footerY = cy + 128f,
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
    ): SandboxEnvSpec {
        val cw = 820f
        val ch = 468f
        val cx = (worldW - cw) * 0.5f
        val cy = (worldH - ch) * 0.5f
        val x0 = cx + 28f
        return SandboxEnvSpec(
            card = HitRect(cx, cy, cw, ch),
            closeBtn = HitRect(cx + cw - 72f, cy + ch - 62f, 52f, 48f),
            gravBtns = List(4) { i -> HitRect(x0 + i * (182f + 12f), cy + 314f, 182f, 48f) },
            airBtns = List(3) { i -> HitRect(x0 + i * (246f + 13f), cy + 220f, 246f, 48f) },
            bgBtns = List(5) { i -> HitRect(x0 + i * (144f + 11f), cy + 126f, 144f, 48f) },
            templateBtns = List(3) { i -> HitRect(x0 + i * (246f + 13f), cy + 32f, 246f, 48f) },
            titleX = x0,
            titleY = cy + ch - 38f,
            gravLabelY = cy + 380f,
            airLabelY = cy + 286f,
            bgLabelY = cy + 192f,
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
    ): SandboxSlotsSpec {
        val cw = 740f
        val ch = 456f
        val cx = (worldW - cw) * 0.5f
        val cy = (worldH - ch) * 0.5f
        val pad = 28f
        val btnW = 56f
        val btnGap = 10f
        val loadBtns = mutableListOf<HitRect>()
        val saveBtns = mutableListOf<HitRect>()
        val infoCards = mutableListOf<HitRect>()
        for (i in 0 until 6) {
            val y = cy + ch - 128f - i * 58f
            val loadBtn = HitRect(cx + cw - pad - btnW, y, btnW, 48f)
            val saveBtn = HitRect(loadBtn.x - btnGap - btnW, y, btnW, 48f)
            val cardW = saveBtn.x - (cx + pad) - btnGap
            loadBtns += loadBtn
            saveBtns += saveBtn
            infoCards += HitRect(cx + pad, y, cardW, 48f)
        }
        return SandboxSlotsSpec(
            card = HitRect(cx, cy, cw, ch),
            closeBtn = HitRect(cx + cw - 72f, cy + ch - 62f, 52f, 48f),
            infoCards = infoCards,
            saveBtns = saveBtns,
            loadBtns = loadBtns,
            titleX = cx + pad,
            titleY = cy + ch - 38f,
            rowTextX = cx + pad + 16f,
        )
    }
}
