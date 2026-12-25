package com.happypuppy.gizmoworks.sim

import com.happypuppy.gizmoworks.ui.HitRect
import com.happypuppy.gizmoworks.ui.SafeInsets
import com.happypuppy.gizmoworks.ui.WorkshopModalLayouts
import com.happypuppy.gizmoworks.ui.WorkshopTypography
import com.happypuppy.gizmoworks.ui.WorkshopUiControls
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.abs

/**
 * Pure-Kotlin JVM unit tests verifying ticket #254:
 * - Pure-Kotlin typography tokens within target ranges (all <= 1.00)
 * - Optical vertical centering against actual `arcade_ui.png` glyph ink
 * - Real `arcade_ui.fnt` glyph-advance fit, card containment, zero overlap,
 *   and >= 48 virtual-unit touch targets across Settings, About, Reset Confirm,
 *   Title, Chapter Select, Pause, Solved, How To, Sandbox Env, Sandbox Slots, and HUD.
 */
class WorkshopTypographyAndLayoutTest {

    private data class GlyphDef(
        val id: Int,
        val x: Int,
        val y: Int,
        val width: Int,
        val height: Int,
        val xoffset: Int,
        val yoffset: Int,
        val xadvance: Int,
    )

    private class FontMetrics(
        val base: Int,
        val glyphs: Map<Char, GlyphDef>,
    )

    private val metrics: FontMetrics by lazy { loadFont() }

    private fun appDir(): File {
        val cwd = File(System.getProperty("user.dir") ?: ".")
        return if (File(cwd, "src/main/assets").exists()) cwd else File(cwd, "app")
    }

    private fun loadFont(): FontMetrics {
        val fnt = File(appDir(), "src/main/assets/fonts/arcade_ui.fnt")
        assertTrue("arcade_ui.fnt must exist at ${fnt.absolutePath}", fnt.exists())
        var base = 36
        val glyphs = HashMap<Char, GlyphDef>()
        for (line in fnt.readLines()) {
            if (line.startsWith("common ")) {
                val kv = parseKv(line)
                base = kv["base"]?.toIntOrNull() ?: base
            } else if (line.startsWith("char ")) {
                val kv = parseKv(line)
                val id = kv["id"]?.toIntOrNull() ?: continue
                glyphs[id.toChar()] = GlyphDef(
                    id = id,
                    x = kv["x"]!!.toInt(),
                    y = kv["y"]!!.toInt(),
                    width = kv["width"]!!.toInt(),
                    height = kv["height"]!!.toInt(),
                    xoffset = kv["xoffset"]!!.toInt(),
                    yoffset = kv["yoffset"]!!.toInt(),
                    xadvance = kv["xadvance"]!!.toInt(),
                )
            }
        }
        assertTrue("Expected >= 90 ASCII glyphs in arcade_ui.fnt", glyphs.size >= 90)
        return FontMetrics(base, glyphs)
    }

    private fun parseKv(line: String): Map<String, String> =
        line.split(Regex("\\s+")).mapNotNull { token ->
            val parts = token.split("=")
            if (parts.size == 2) parts[0] to parts[1] else null
        }.toMap()

    /** GlyphLayout single-line width using real `arcade_ui.fnt` advances + 4px overhang (xoffset=-2, w=xadv+4). */
    private fun textWidth(text: String, scale: Float): Float {
        val px = text.sumOf { ch ->
            metrics.glyphs[ch]?.xadvance ?: error("Missing glyph '$ch' (${ch.code}) in arcade_ui.fnt")
        } + 4
        return px * scale
    }

    /** Visible capital-letter ink height (`27 * scale`) centered on `centerY` after `opticalCenterY`. */
    private fun inkHeight(scale: Float): Float = WorkshopTypography.FONT_CAP_INK_PX * scale

    private fun centeredInkBox(text: String, centerX: Float, centerY: Float, scale: Float): HitRect {
        val w = textWidth(text, scale)
        val h = inkHeight(scale)
        return HitRect(centerX - w * 0.5f, centerY - h * 0.5f, w, h)
    }

    private fun leftInkBox(text: String, leftX: Float, centerY: Float, scale: Float): HitRect {
        val h = inkHeight(scale)
        return HitRect(leftX, centerY - h * 0.5f, textWidth(text, scale), h)
    }

    private fun rightInkBox(text: String, rightX: Float, centerY: Float, scale: Float): HitRect {
        val w = textWidth(text, scale)
        val h = inkHeight(scale)
        return HitRect(rightX - w, centerY - h * 0.5f, w, h)
    }

    private fun overlaps(a: HitRect, b: HitRect): Boolean =
        a.w > 0f && a.h > 0f && b.w > 0f && b.h > 0f &&
            a.x < b.right && a.right > b.x && a.y < b.top && a.top > b.y

    private fun inside(inner: HitRect, outer: HitRect, padX: Float = 0f, padY: Float = padX): Boolean =
        inner.x >= outer.x + padX &&
            inner.y >= outer.y + padY &&
            inner.right <= outer.right - padX &&
            inner.top <= outer.top - padY

    private fun assertNoOverlaps(tag: String, boxes: List<Pair<String, HitRect>>) {
        for (i in boxes.indices) {
            for (j in i + 1 until boxes.size) {
                assertFalse(
                    "$tag: '${boxes[i].first}' ${boxes[i].second} overlaps '${boxes[j].first}' ${boxes[j].second}",
                    overlaps(boxes[i].second, boxes[j].second),
                )
            }
        }
    }

    private fun assertMinTouchTargets(tag: String, targets: List<Pair<String, HitRect>>) {
        for ((name, r) in targets) {
            assertTrue(
                "$tag: '$name' width=${r.w} < ${WorkshopUiControls.MIN_TOUCH_TARGET}",
                r.w >= WorkshopUiControls.MIN_TOUCH_TARGET,
            )
            assertTrue(
                "$tag: '$name' height=${r.h} < ${WorkshopUiControls.MIN_TOUCH_TARGET}",
                r.h >= WorkshopUiControls.MIN_TOUCH_TARGET,
            )
        }
    }

    private val viewport = HitRect(0f, 0f, WorkshopConstants.VIRTUAL_W, WorkshopConstants.VIRTUAL_H)

    @Test
    fun typographyFileHasZeroAndroidOrGdxImports() {
        val src = File(appDir(), "src/main/java/com/happypuppy/gizmoworks/ui/WorkshopTypography.kt").readText()
        assertFalse("WorkshopTypography.kt must not import android.*", src.contains("import android."))
        assertFalse("WorkshopTypography.kt must not import com.badlogic.gdx.*", src.contains("import com.badlogic.gdx."))
    }

    @Test
    fun typographyTokensMeetTargetRangesAndDownsampleAtlas() {
        val allTokens = listOf(
            "HERO_TITLE" to WorkshopTypography.HERO_TITLE,
            "MODAL_TITLE" to WorkshopTypography.MODAL_TITLE,
            "MODAL_TITLE_COMPACT" to WorkshopTypography.MODAL_TITLE_COMPACT,
            "ABOUT_APP_NAME" to WorkshopTypography.ABOUT_APP_NAME,
            "PRIMARY_CTA" to WorkshopTypography.PRIMARY_CTA,
            "ROW_LABEL" to WorkshopTypography.ROW_LABEL,
            "BUTTON_LABEL" to WorkshopTypography.BUTTON_LABEL,
            "SUBTITLE" to WorkshopTypography.SUBTITLE,
            "PILL_LABEL" to WorkshopTypography.PILL_LABEL,
            "BODY_COMPACT" to WorkshopTypography.BODY_COMPACT,
            "DOCK_BADGE" to WorkshopTypography.DOCK_BADGE,
        )
        for ((name, scale) in allTokens) {
            assertTrue("$name ($scale) must be <= 1.00 to downsample 36px atlas", scale <= 1.00f)
            assertTrue("$name ($scale) must be > 0", scale > 0f)
        }

        // Exact ticket #254 target ranges
        assertTrue(WorkshopTypography.MODAL_TITLE in 0.62f..0.68f)
        assertTrue(WorkshopTypography.MODAL_TITLE_COMPACT in 0.62f..0.68f)
        assertTrue(WorkshopTypography.ABOUT_APP_NAME in 0.58f..0.64f)
        assertTrue(WorkshopTypography.PRIMARY_CTA in 0.54f..0.58f)
        assertTrue(WorkshopTypography.ROW_LABEL in 0.48f..0.52f)
        assertTrue(WorkshopTypography.BUTTON_LABEL in 0.48f..0.52f)
        assertTrue(WorkshopTypography.SUBTITLE in 0.40f..0.44f)
        assertTrue(WorkshopTypography.PILL_LABEL in 0.40f..0.44f)
        assertTrue(WorkshopTypography.BODY_COMPACT in 0.40f..0.44f)
        assertTrue(WorkshopTypography.DOCK_BADGE in 0.36f..0.38f)

        // Strict uplift over legacy scales
        assertTrue(WorkshopTypography.MODAL_TITLE >= 0.50f * 1.24f)
        assertTrue(WorkshopTypography.ABOUT_APP_NAME >= 0.46f * 1.30f)
        assertTrue(WorkshopTypography.PRIMARY_CTA >= 0.44f * 1.25f)
        assertTrue(WorkshopTypography.ROW_LABEL >= 0.30f * 1.60f)
        assertTrue(WorkshopTypography.PILL_LABEL >= 0.26f * 1.55f)
        assertTrue(WorkshopTypography.DOCK_BADGE >= 0.24f * 1.50f)
    }

    @Test
    fun opticalCenterYCentersRealArcadeUiCapAndDigitInkWithinOneAtlasPx() {
        val png = File(appDir(), "src/main/assets/fonts/arcade_ui.png")
        assertTrue("arcade_ui.png must exist", png.exists())
        val image = ImageIO.read(png)

        // Simulate libGDX BitmapFontData + GlyphLayout draw at scale=1.0 around centerY=100
        val centerY = 100f
        val capHeight = WorkshopTypography.FONT_CELL_PX // uncropped 48px cell
        val ascent = metrics.base.toFloat() - capHeight // 36 - 48 = -12
        val drawY = WorkshopTypography.opticalCenterY(centerY, 1f) + capHeight * 0.5f
        val yAfterAscent = drawY + ascent

        val capsAndDigits = ('A'..'Z') + ('0'..'9')
        for (ch in capsAndDigits) {
            val g = metrics.glyphs[ch] ?: error("Missing glyph '$ch'")
            val solidRows = (0 until g.height).filter { ry ->
                (0 until g.width).any { rx ->
                    val argb = image.getRGB(g.x + rx, g.y + ry)
                    ((argb ushr 24) and 0xFF) >= 128
                }
            }
            assertTrue("Glyph '$ch' must have visible ink", solidRows.isNotEmpty())
            val inkTopOffset = solidRows.first().toFloat()
            val inkBotOffset = (solidRows.last() + 1).toFloat()

            // libGDX Y-up glyph yoffset = -(height + yoffset_fnt)
            val gdxYOffset = -(g.height + g.yoffset).toFloat()
            val quadBot = yAfterAscent + gdxYOffset
            val quadTop = quadBot + g.height
            val inkTopY = quadTop - inkTopOffset
            val inkBotY = quadTop - inkBotOffset
            val inkMidY = (inkTopY + inkBotY) * 0.5f

            assertTrue(
                "Glyph '$ch' optical inkMidY=$inkMidY must be within 1.0 atlas px of centerY=$centerY (err=${inkMidY - centerY})",
                abs(inkMidY - centerY) <= 1.0f,
            )
        }
    }

    @Test
    fun settingsSheetLayoutFitsWidenedCardWithCleanPillsAndNoOverlap() {
        val spec = WorkshopModalLayouts.settings()
        assertTrue("Settings card width ${spec.card.w} must be in 840..880", spec.card.w in 840f..880f)
        assertTrue("Settings card must fit viewport", inside(spec.card, viewport, 12f))

        val interactive = buildList {
            add("close" to spec.closeBtn)
            spec.rows.forEachIndexed { idx, r -> add("row$idx" to r) }
        }
        assertMinTouchTargets("Settings", interactive)
        for ((name, r) in interactive) {
            assertTrue("Settings '$name' must fit card", inside(r, spec.card, 8f))
        }

        val titleBox = leftInkBox("WORKSHOP SETTINGS", spec.titleX, spec.titleY, WorkshopTypography.MODAL_TITLE)
        assertTrue("Settings title must fit card", inside(titleBox, spec.card, 12f))
        assertNoOverlaps("Settings chrome", interactive + ("title" to titleBox))

        val labels = listOf(
            "SOUND FX", "MUSIC", "HAPTICS", "TRAJECTORY",
            "SNAP GRID", "REDUCED MOTION", "ABOUT", "RESET STARS",
        )
        for (i in 0 until 8) {
            val r = spec.rows[i]
            val textX = r.x + spec.rowLeftPad + spec.rowIconSize + spec.rowIconGap
            val labelBox = leftInkBox(labels[i], textX, r.centerY, WorkshopTypography.ROW_LABEL)
            assertTrue("Settings row '$i' label '${labels[i]}' must fit row $r", inside(labelBox, r, 4f))

            if (i <= 5) {
                val pill = spec.pillRectFor(i)
                assertTrue("Settings pill $i must fit row $r", inside(pill, r, 4f))
                assertTrue(
                    "Settings row $i label (${labelBox.right}) must clear pill (${pill.x}) by >= 16u",
                    labelBox.right <= pill.x - 16f,
                )
                val worstValue = when (i) {
                    3 -> "CLASSIC"
                    5 -> "ON (SYS)"
                    else -> "OFF"
                }
                val valBox = centeredInkBox(worstValue, pill.centerX, pill.centerY, WorkshopTypography.PILL_LABEL)
                assertTrue("Settings pill text '$worstValue' $valBox must fit pill $pill", inside(valBox, pill, 4f, 4f))
            } else if (i == 6) {
                val arrowBox = HitRect(r.right - 39f, r.centerY - 11f, 22f, 22f)
                assertTrue("ABOUT label must clear arrow icon", labelBox.right <= arrowBox.x - 16f)
            } else {
                val clearBox = rightInkBox("CLEAR", r.right - spec.pillRightPad, r.centerY, WorkshopTypography.ROW_LABEL)
                assertTrue("CLEAR must fit row", inside(clearBox, r, 4f))
                assertTrue("RESET STARS must clear CLEAR by >= 16u", labelBox.right <= clearBox.x - 16f)
            }
        }
    }

    @Test
    fun aboutSheetLayoutFits600x410CardAnd420x36TrustPillWithZeroOverlap() {
        val spec = WorkshopModalLayouts.about()
        assertTrue("About card width must be >= 600", spec.card.w >= 600f)
        assertTrue("About card height must be >= 410", spec.card.h >= 410f)
        assertTrue("About trust pill width must be >= 420", spec.trustPill.w >= 420f)
        assertTrue("About trust pill height must be >= 36", spec.trustPill.h >= 36f)
        assertTrue("About card must fit viewport", inside(spec.card, viewport, 12f))

        val interactive = listOf(
            "close" to spec.closeBtn,
            "privacy" to spec.privacyBtn,
            "rate" to spec.rateBtn,
        )
        assertMinTouchTargets("About", interactive)
        for ((name, r) in interactive) {
            assertTrue("About '$name' must fit card", inside(r, spec.card, 8f))
        }

        val cx = spec.card.centerX
        val logoBox = HitRect(cx - spec.logoSize * 0.5f, spec.logoBottomY, spec.logoSize, spec.logoSize)
        val appName = centeredInkBox("CONTRAPTION WORKS", cx, spec.appNameY, WorkshopTypography.ABOUT_APP_NAME)
        val version = centeredInkBox("v10.10.10 (1000)  |  MIT LICENSE", cx, spec.versionY, WorkshopTypography.SUBTITLE)
        val trust = centeredInkBox(
            "Offline - Ad-free - No data collected",
            spec.trustPill.centerX,
            spec.trustPill.centerY,
            WorkshopTypography.PILL_LABEL,
        )
        val footer = centeredInkBox("Happy Puppy Apps", cx, spec.footerY, WorkshopTypography.PILL_LABEL)
        val privacyLabel = centeredInkBox("PRIVACY POLICY", spec.privacyBtn.centerX, spec.privacyBtn.centerY, WorkshopTypography.ROW_LABEL)
        val rateLabel = centeredInkBox("RATE ON PLAY", spec.rateBtn.centerX, spec.rateBtn.centerY, WorkshopTypography.ROW_LABEL)

        for ((name, box) in listOf("logo" to logoBox, "appName" to appName, "version" to version, "trustPill" to spec.trustPill, "footer" to footer)) {
            assertTrue("About $name $box must sit inside card ${spec.card}", inside(box, spec.card, 12f))
        }
        assertTrue("Trust label $trust must fit trust pill ${spec.trustPill}", inside(trust, spec.trustPill, 12f, 4f))
        assertTrue("PRIVACY POLICY must fit button", inside(privacyLabel, spec.privacyBtn, 8f, 4f))
        assertTrue("RATE ON PLAY must fit button", inside(rateLabel, spec.rateBtn, 8f, 4f))

        assertNoOverlaps(
            "About",
            listOf(
                "logo" to logoBox,
                "close" to spec.closeBtn,
                "appName" to appName,
                "version" to version,
                "trustPill" to spec.trustPill,
                "footer" to footer,
                "privacy" to spec.privacyBtn,
                "rate" to spec.rateBtn,
            ),
        )
    }

    @Test
    fun resetConfirmSheetFits480x250CardWithZeroOverlap() {
        val spec = WorkshopModalLayouts.resetConfirm()
        assertTrue("Reset Confirm card width must be >= 480", spec.card.w >= 480f)
        assertTrue("Reset Confirm card height must be >= 250", spec.card.h >= 250f)
        assertTrue("Reset Confirm card must fit viewport", inside(spec.card, viewport, 12f))

        val buttons = listOf("cancel" to spec.cancelBtn, "reset" to spec.resetBtn)
        assertMinTouchTargets("ResetConfirm", buttons)

        val cx = spec.card.centerX
        val title = centeredInkBox("RESET CAMPAIGN STARS?", cx, spec.titleY, WorkshopTypography.MODAL_TITLE_COMPACT)
        val body = centeredInkBox("Clears all puzzle star records.", cx, spec.bodyY, WorkshopTypography.PILL_LABEL)

        assertTrue("Reset title must fit card", inside(title, spec.card, 16f))
        assertTrue("Reset body must fit card", inside(body, spec.card, 16f))

        val cancelContentW = spec.btnIconSize + spec.btnIconGap + textWidth("CANCEL", WorkshopTypography.ROW_LABEL)
        val resetContentW = spec.btnIconSize + spec.btnIconGap + textWidth("RESET", WorkshopTypography.ROW_LABEL)
        assertTrue("CANCEL icon+text ($cancelContentW) must fit button (${spec.cancelBtn.w})", cancelContentW <= spec.cancelBtn.w - 16f)
        assertTrue("RESET icon+text ($resetContentW) must fit button (${spec.resetBtn.w})", resetContentW <= spec.resetBtn.w - 16f)

        assertNoOverlaps("ResetConfirm", listOf("title" to title, "body" to body) + buttons)
    }

    @Test
    fun titlePauseSolvedAndHowToScreensFitWithZeroOverlap() {
        // Title screen
        val title = WorkshopModalLayouts.title()
        assertTrue("Title card fits viewport", inside(title.card, viewport, 12f))
        val titleButtons = listOf(
            "campaign" to title.campaignBtn,
            "sandbox" to title.sandboxBtn,
            "howto" to title.howToBtn,
            "settings" to title.settingsBtn,
            "about" to title.aboutBtn,
        )
        assertMinTouchTargets("Title", titleButtons)
        val heroBox = centeredInkBox("CONTRAPTION WORKS", title.card.centerX, title.titleY, WorkshopTypography.HERO_TITLE)
        val subTextW = textWidth("16-BIT CONTRAPTION WORKSHOP  |  90 / 90", WorkshopTypography.SUBTITLE)
        val subWithStar = HitRect(
            title.card.centerX - 12f - subTextW * 0.5f,
            title.subtitleY - 10f,
            subTextW + 24f,
            20f,
        )
        assertTrue("Title hero fits card", inside(heroBox, title.card, 16f))
        assertTrue("Title subtitle+star fits card", inside(subWithStar, title.card, 16f))
        val campContentW = 26f + 12f + textWidth("CAMPAIGN (30)", WorkshopTypography.PRIMARY_CTA)
        assertTrue("CAMPAIGN (30) fits button", campContentW <= title.campaignBtn.w - 24f)
        assertNoOverlaps("Title", titleButtons + listOf("hero" to heroBox, "sub" to subWithStar))

        // Pause modal (both campaign & sandbox)
        for (sandbox in listOf(false, true)) {
            val p = WorkshopModalLayouts.pause(sandbox)
            assertTrue("Pause card fits viewport", inside(p.card, viewport, 12f))
            val btns = buildList {
                add("resume" to p.resumeBtn)
                add("reset" to p.resetBtn)
                add("settings" to p.settingsBtn)
                if (!sandbox) add("chapters" to p.chaptersBtn)
                add("home" to p.homeBtn)
            }
            assertMinTouchTargets("Pause(sandbox=$sandbox)", btns)
            val pTitle = centeredInkBox("WORKSHOP PAUSED", p.card.centerX, p.titleY, WorkshopTypography.MODAL_TITLE)
            assertTrue("Pause title fits card", inside(pTitle, p.card, 16f))
            assertNoOverlaps("Pause(sandbox=$sandbox)", btns + ("title" to pTitle))
        }

        // Solved modal
        val s = WorkshopModalLayouts.solved()
        assertTrue("Solved card fits viewport", inside(s.card, viewport, 12f))
        val solvedBtns = listOf("next" to s.nextBtn, "replay" to s.replayBtn, "edit" to s.editBtn)
        assertMinTouchTargets("Solved", solvedBtns)
        val sTitle = centeredInkBox("CONTRAPTION SOLVED!", s.card.centerX, s.titleY, WorkshopTypography.MODAL_TITLE)
        val sStars = HitRect(s.card.centerX - s.starSpacing - 17f, s.starY - 17f, s.starSpacing * 2f + 34f, 34f)
        val sStats = centeredInkBox("TIME: 99.9S  |  PARTS: 25", s.card.centerX, s.statsY, WorkshopTypography.SUBTITLE)
        assertTrue("Solved title fits card", inside(sTitle, s.card, 16f))
        assertTrue("Solved stats fits card", inside(sStats, s.card, 16f))
        assertNoOverlaps("Solved", solvedBtns + listOf("title" to sTitle, "stars" to sStars, "stats" to sStats))

        // How To Tinker sheet
        val h = WorkshopModalLayouts.howTo()
        assertTrue("HowTo card fits viewport", inside(h.card, viewport, 12f))
        assertMinTouchTargets("HowTo", listOf("close" to h.closeBtn))
        val hTitle = centeredInkBox("HOW TO TINKER", h.card.centerX, h.titleY, WorkshopTypography.MODAL_TITLE)
        assertTrue("HowTo title fits card", inside(hTitle, h.card, 16f))
        assertNoOverlaps("HowTo chrome", h.stepCards.mapIndexed { i, r -> "card$i" to r } + listOf("close" to h.closeBtn, "title" to hTitle))

        val stepTitles = listOf("1. PLACE & NUDGE", "2. TAP TO CONNECT", "3. PULL PLAY LEVER")
        val line1s = listOf("Drag parts from right bin.", "Tap Rope/Belt or Link icon.", "Tap Play to test physics.")
        val line2s = listOf("+44u thumb offset & 4u pad.", "Tap Source, Pulley, then Goal.", "Stop resets cleanly at 0 ms.")
        for (i in 0 until 3) {
            val sc = h.stepCards[i]
            val icon = HitRect(sc.centerX - 18f, h.iconY - 18f, 36f, 36f)
            val st = centeredInkBox(stepTitles[i], sc.centerX, h.stepTitleY, WorkshopTypography.SUBTITLE)
            val l1 = centeredInkBox(line1s[i], sc.centerX, h.line1Y, WorkshopTypography.BODY_COMPACT)
            val l2 = centeredInkBox(line2s[i], sc.centerX, h.line2Y, WorkshopTypography.BODY_COMPACT)
            assertTrue("HowTo step $i title fits card", inside(st, sc, 10f))
            assertTrue("HowTo step $i line1 fits card", inside(l1, sc, 10f))
            assertTrue("HowTo step $i line2 fits card", inside(l2, sc, 10f))
            assertNoOverlaps("HowTo step $i", listOf("icon" to icon, "title" to st, "l1" to l1, "l2" to l2))
        }
    }

    @Test
    fun chapterSelectAndSandboxModalsFitAll30PuzzlesAndControls() {
        // Chapter Select
        val ch = WorkshopModalLayouts.chapterSelect()
        assertTrue("Chapter card fits viewport", inside(ch.card, viewport, 12f))
        val chInteractive = buildList {
            add("back" to ch.backBtn)
            ch.tabs.forEachIndexed { i, r -> add("tab$i" to r) }
            ch.puzzleCards.forEachIndexed { i, r -> add("puzzle$i" to r) }
        }
        assertMinTouchTargets("ChapterSelect", chInteractive)
        val headerW = textWidth("CAMPAIGN CHAPTERS  |  90 / 90", WorkshopTypography.MODAL_TITLE_COMPACT)
        val headerBox = HitRect(ch.headerCx - headerW * 0.5f, ch.headerY - 10f, headerW + 27f, 20f)
        assertTrue("Chapter header fits card", inside(headerBox, ch.card, 12f))
        assertNoOverlaps("ChapterSelect", chInteractive + ("header" to headerBox))

        for (i in 0 until 5) {
            val tb = centeredInkBox("CH ${i + 1}", ch.tabs[i].centerX, ch.tabs[i].centerY, WorkshopTypography.ROW_LABEL)
            assertTrue("Tab CH ${i + 1} fits tab button", inside(tb, ch.tabs[i], 8f, 4f))
        }
        // Verify ALL 30 puzzles fit without truncation inside puzzleCards[0]
        val sampleCard = ch.puzzleCards[0]
        for (p in PuzzleCatalog.allPuzzles) {
            val titleBox = leftInkBox(
                "${p.id} ${p.title}",
                sampleCard.x + ch.cardTextPadX,
                sampleCard.top - ch.cardTitleOffsetFromTop,
                WorkshopTypography.SUBTITLE,
            )
            val goalBox = leftInkBox(
                p.goalSummary,
                sampleCard.x + ch.cardTextPadX,
                sampleCard.y + ch.cardGoalOffsetY,
                WorkshopTypography.BODY_COMPACT,
            )
            val starsBox = HitRect(sampleCard.x + 15f, sampleCard.y + ch.cardStarYOffset - 11f, 78f, 22f)
            assertTrue("Puzzle '${p.id} ${p.title}' $titleBox must fit card $sampleCard", inside(titleBox, sampleCard, 8f, 4f))
            assertTrue("Puzzle '${p.id}' goal '${p.goalSummary}' $goalBox must fit card $sampleCard", inside(goalBox, sampleCard, 8f, 4f))
            assertNoOverlaps("PuzzleCard ${p.id}", listOf("title" to titleBox, "goal" to goalBox, "stars" to starsBox))
        }

        // Sandbox Environment
        val env = WorkshopModalLayouts.sandboxEnv()
        assertTrue("SandboxEnv card fits viewport", inside(env.card, viewport, 12f))
        val envInteractive = buildList {
            add("close" to env.closeBtn)
            env.gravBtns.forEachIndexed { i, r -> add("grav$i" to r) }
            env.airBtns.forEachIndexed { i, r -> add("air$i" to r) }
            env.bgBtns.forEachIndexed { i, r -> add("bg$i" to r) }
            env.templateBtns.forEachIndexed { i, r -> add("tmpl$i" to r) }
        }
        assertMinTouchTargets("SandboxEnv", envInteractive)
        val envLabels = listOf(
            "title" to leftInkBox("SANDBOX ENVIRONMENT", env.titleX, env.titleY, WorkshopTypography.MODAL_TITLE),
            "gravLbl" to leftInkBox("GRAVITY", env.titleX, env.gravLabelY, WorkshopTypography.BUTTON_LABEL),
            "airLbl" to leftInkBox("AIR PRESSURE", env.titleX, env.airLabelY, WorkshopTypography.BUTTON_LABEL),
            "bgLbl" to leftInkBox("WORKSHOP SCENE", env.titleX, env.bgLabelY, WorkshopTypography.BUTTON_LABEL),
            "tmplLbl" to leftInkBox("LOAD SAMPLE CONTRAPTION", env.titleX, env.templateLabelY, WorkshopTypography.BUTTON_LABEL),
        )
        assertNoOverlaps("SandboxEnv", envInteractive + envLabels)
        for (i in GravityPreset.entries.indices) {
            val box = centeredInkBox(GravityPreset.entries[i].label.uppercase(), env.gravBtns[i].centerX, env.gravBtns[i].centerY, WorkshopTypography.BUTTON_LABEL)
            assertTrue("Gravity btn $i fits", inside(box, env.gravBtns[i], 8f, 4f))
        }
        for (i in AirPressurePreset.entries.indices) {
            val box = centeredInkBox(AirPressurePreset.entries[i].label.uppercase(), env.airBtns[i].centerX, env.airBtns[i].centerY, WorkshopTypography.BUTTON_LABEL)
            assertTrue("Air btn $i fits", inside(box, env.airBtns[i], 8f, 4f))
        }
        val bgShort = listOf("WOOD", "CLOCK", "ATTIC", "LAB", "LUNAR")
        for (i in bgShort.indices) {
            val box = centeredInkBox(bgShort[i], env.bgBtns[i].centerX, env.bgBtns[i].centerY, WorkshopTypography.BUTTON_LABEL)
            assertTrue("Backdrop btn $i fits", inside(box, env.bgBtns[i], 8f, 4f))
        }
        val tmpls = PuzzleCatalog.sandboxTemplates
        for (i in tmpls.indices) {
            val box = centeredInkBox(tmpls[i].first, env.templateBtns[i].centerX, env.templateBtns[i].centerY, WorkshopTypography.BODY_COMPACT)
            assertTrue("Template '${tmpls[i].first}' fits button", inside(box, env.templateBtns[i], 8f, 4f))
        }

        // Sandbox Save Slots
        val slots = WorkshopModalLayouts.sandboxSlots()
        assertTrue("SandboxSlots card fits viewport", inside(slots.card, viewport, 12f))
        val slotInteractive = buildList {
            add("close" to slots.closeBtn)
            slots.saveBtns.forEachIndexed { i, r -> add("save$i" to r) }
            slots.loadBtns.forEachIndexed { i, r -> add("load$i" to r) }
        }
        assertMinTouchTargets("SandboxSlots", slotInteractive)
        val slotsTitle = leftInkBox("SANDBOX SAVE SLOTS", slots.titleX, slots.titleY, WorkshopTypography.MODAL_TITLE)
        assertNoOverlaps("SandboxSlots", slotInteractive + slots.infoCards.mapIndexed { i, r -> "info$i" to r } + ("title" to slotsTitle))
        for (i in 0 until 6) {
            val rowBox = leftInkBox("Workshop ${i + 1} (25 parts)", slots.rowTextX, slots.infoCards[i].centerY, WorkshopTypography.ROW_LABEL)
            assertTrue("Slot row $i label fits info card", inside(rowBox, slots.infoCards[i], 8f, 4f))
        }
    }

    @Test
    fun hudTitleHintsWiringPromptsTooltipsAndDockBadgesFitCleanly() {
        // Top HUD left label clears leftmost button in both Campaign (zoomed) and Sandbox (zoomed)
        val leftmostCampaignHudX = WorkshopUiControls.topHudLeftmostButtonX(WorkshopConstants.VIRTUAL_W, sandboxMode = false, isZoomed = true)
        for (p in PuzzleCatalog.allPuzzles) {
            val box = leftInkBox(p.hudLabel, 14f, WorkshopConstants.TOP_HUD_Y + 26f, WorkshopTypography.PILL_LABEL)
            assertTrue(
                "Campaign HUD label '${p.hudLabel}' right=${box.right} must clear leftmost HUD button $leftmostCampaignHudX by >= 12u",
                box.right <= leftmostCampaignHudX - 12f,
            )
        }
        val leftmostSandboxHudX = WorkshopUiControls.topHudLeftmostButtonX(WorkshopConstants.VIRTUAL_W, sandboxMode = true, isZoomed = true)
        for (g in GravityPreset.entries) {
            val lbl = "SANDBOX (${g.label})"
            val box = leftInkBox(lbl, 14f, WorkshopConstants.TOP_HUD_Y + 26f, WorkshopTypography.PILL_LABEL)
            assertTrue(
                "Sandbox HUD label '$lbl' right=${box.right} must clear leftmost HUD button $leftmostSandboxHudX by >= 12u",
                box.right <= leftmostSandboxHudX - 12f,
            )
        }

        // Hint banner: all 30 Stage-1 hints + Stage-2 hint wrap cleanly into <= 2 lines without overlapping buttons
        val hb = WorkshopModalLayouts.hintBannerRect
        val stage2Btn = WorkshopModalLayouts.hintBannerStage2Rect
        val closeBtn = WorkshopModalLayouts.hintBannerCloseRect
        assertMinTouchTargets("HintBanner", listOf("stage2" to stage2Btn, "close" to closeBtn))
        assertTrue("stage2 inside hint banner", inside(stage2Btn, hb, 4f))
        assertTrue("close inside hint banner", inside(closeBtn, hb, 4f))
        assertNoOverlaps("HintBanner buttons", listOf("stage2" to stage2Btn, "close" to closeBtn))

        val allHints = PuzzleCatalog.allPuzzles.map { it.hintStage1 } +
            "Blueprint Ghost active (max 1 Star). Place parts on cyan outlines."
        for (clue in allHints) {
            val (line1, line2) = WorkshopTypography.wrapTwoLines(clue, WorkshopModalLayouts.HINT_TEXT_MAX_W) {
                textWidth(it, WorkshopTypography.BODY_COMPACT)
            }
            if (line2 == null) {
                val b1 = leftInkBox(line1, WorkshopModalLayouts.HINT_TEXT_X, WorkshopModalLayouts.HINT_SINGLE_LINE_Y, WorkshopTypography.BODY_COMPACT)
                assertTrue("Hint '$line1' fits banner", inside(b1, hb, 4f))
                assertTrue("Hint clears stage2 button", b1.right <= stage2Btn.x - 8f)
            } else {
                val b1 = leftInkBox(line1, WorkshopModalLayouts.HINT_TEXT_X, WorkshopModalLayouts.HINT_LINE1_Y, WorkshopTypography.BODY_COMPACT)
                val b2 = leftInkBox(line2, WorkshopModalLayouts.HINT_TEXT_X, WorkshopModalLayouts.HINT_LINE2_Y, WorkshopTypography.BODY_COMPACT)
                assertTrue("Hint line1 '$line1' fits banner", inside(b1, hb, 4f))
                assertTrue("Hint line2 '$line2' fits banner (width=${b2.w})", inside(b2, hb, 4f))
                assertTrue("Hint line1 clears stage2", b1.right <= stage2Btn.x - 8f)
                assertTrue("Hint line2 clears stage2 (right=${b2.right}, btn=${stage2Btn.x})", b2.right <= stage2Btn.x - 8f)
                assertNoOverlaps("Hint lines", listOf("line1" to b1, "line2" to b2))
            }
        }

        // Wiring prompt pills stay inside playfield
        val wiringPrompts = listOf(
            "TAP SOURCE, PULLEY, THEN TARGET",
            "TAP SOURCE, THEN TARGET SOCKET",
            "TAP SWITCH / MOTOR / LAMP SOCKET",
        )
        for (prompt in wiringPrompts) {
            val w = textWidth(prompt, WorkshopTypography.PILL_LABEL) + WorkshopModalLayouts.WIRING_PILL_PAD_X
            val pill = HitRect(
                WorkshopModalLayouts.WIRING_PROMPT_CX - w * 0.5f,
                WorkshopModalLayouts.WIRING_PROMPT_CY - WorkshopModalLayouts.WIRING_PILL_H * 0.5f,
                w,
                WorkshopModalLayouts.WIRING_PILL_H,
            )
            assertTrue("Wiring pill '$prompt' fits inside playfield", pill.x >= WorkshopConstants.PLAYFIELD_LEFT && pill.right <= WorkshopConstants.PLAYFIELD_RIGHT)
        }

        // Floating tooltip pills fit every registered control description inside viewport
        for (spec in WorkshopUiControls.ALL) {
            val tw = textWidth(spec.contentDescription, WorkshopTypography.PILL_LABEL)
            val pillW = (tw + WorkshopModalLayouts.TOOLTIP_PAD_X).coerceAtLeast(WorkshopModalLayouts.TOOLTIP_MIN_W)
            assertTrue("Tooltip '${spec.contentDescription}' pillW=$pillW fits viewport", pillW <= WorkshopConstants.VIRTUAL_W - 24f)
            assertTrue("Tooltip height holds ink with padding", inkHeight(WorkshopTypography.PILL_LABEL) <= WorkshopModalLayouts.TOOLTIP_H - 12f)
        }

        // Parts dock tiles & pager buttons: inside dock, >= 48u, all 25 sandbox shortCodes & campaign counts fit cleanly
        val dockPanel = HitRect(
            WorkshopConstants.DOCK_EXPANDED_X,
            WorkshopConstants.PLAYFIELD_BOTTOM,
            WorkshopConstants.DOCK_EXPANDED_W,
            WorkshopConstants.PLAYFIELD_H,
        )
        assertTrue("Dock panel clears playfield right", dockPanel.x >= WorkshopConstants.PLAYFIELD_RIGHT + 4f)
        assertTrue("Dock panel stays inside 960u viewport", dockPanel.right <= WorkshopConstants.VIRTUAL_W)

        val tile0 = WorkshopModalLayouts.dockTileRect(0)
        val tile1 = WorkshopModalLayouts.dockTileRect(1)
        val prevBtn = WorkshopModalLayouts.dockPrevPageRect()
        val nextBtn = WorkshopModalLayouts.dockNextPageRect()
        assertMinTouchTargets("Dock", listOf("tile0" to tile0, "tile1" to tile1, "prev" to prevBtn, "next" to nextBtn))
        assertTrue("Dock tile0 inside dock", inside(tile0, dockPanel, 4f, 0f))
        assertTrue("Dock tile1 inside dock", inside(tile1, dockPanel, 4f, 0f))
        assertNoOverlaps("Dock row0 + pager", listOf("tile0" to tile0, "tile1" to tile1, "prev" to prevBtn, "next" to nextBtn))

        val dockBadges = PartType.SANDBOX_PARTS.map { it.shortCode } + listOf("x1", "x3", "x12")
        for (badge in dockBadges) {
            val box = centeredInkBox(badge, tile0.centerX, tile0.y + WorkshopModalLayouts.DOCK_BADGE_OFFSET_Y, WorkshopTypography.DOCK_BADGE)
            assertTrue("Dock badge '$badge' $box must fit tile $tile0", inside(box, tile0, 2f, 2f))
            // Ensure badge top clears part icon bottom at tile0.y + 19f
            assertTrue("Dock badge '$badge' top=${box.top} must clear part icon bottom=${tile0.y + 19f}", box.top <= tile0.y + 19f - 2f)
        }
    }

    @Test
    fun extendViewportAnchorsHudDockAndSplashConsistentlyAcrossPhoneAndTabletAspects() {
        val viewports = listOf(
            "20:9 phone" to (1200f to 540f),
            "16:9 phone" to (960f to 540f),
            "16:10 tablet" to (960f to 600f),
            "4:3 tablet" to (960f to 720f),
        )
        val baselineSplash = WorkshopModalLayouts.introSplash(960f, 540f)
        val expectedLogoToTitle = baselineSplash.logoAnchorY - baselineSplash.titleY
        val expectedLogoToPresents = baselineSplash.logoAnchorY - baselineSplash.presentsY
        val expectedLogoToBar = baselineSplash.logoAnchorY - baselineSplash.barY

        for ((label, dims) in viewports) {
            val (w, h) = dims
            val chrome = WorkshopModalLayouts.workshopChrome(w, h, SafeInsets.ZERO)
            assertEquals("$label: Top HUD must hug top edge", h - WorkshopConstants.TOP_HUD_H, chrome.topHudY, 0.01f)
            assertEquals(
                "$label: Expanded and collapsed dock must share the same right anchor",
                w,
                chrome.dockCollapsedPanel.right,
                0.01f,
            )
            assertEquals(
                "$label: Expanded dock must hug right edge without dead void",
                w - 4f,
                chrome.dockPanel.right,
                0.01f,
            )
            assertTrue(
                "$label: Collapsed dock width must meet >= 64u (48dp on Pixel_10)",
                chrome.dockCollapsedPanel.w >= WorkshopUiControls.MIN_TOUCH_TARGET,
            )
            assertTrue(
                "$label: Top HUD hit target height must meet >= 64u",
                chrome.topHudHitH >= WorkshopUiControls.MIN_TOUCH_TARGET,
            )

            val splash = WorkshopModalLayouts.introSplash(w, h)
            assertEquals("$label: Splash logo-to-presents offset constant", expectedLogoToPresents, splash.logoAnchorY - splash.presentsY, 0.01f)
            assertEquals("$label: Splash logo-to-title offset constant", expectedLogoToTitle, splash.logoAnchorY - splash.titleY, 0.01f)
            assertEquals("$label: Splash logo-to-bar offset constant", expectedLogoToBar, splash.logoAnchorY - splash.barY, 0.01f)
        }
    }

    @Test
    fun displayCutoutAndGestureSafeInsetsShiftHudDockSelectionBarAndModalsClearOfEdges() {
        val w = 1200f
        val h = 540f
        val insets = SafeInsets(left = 56f, right = 44f, top = 16f, bottom = 28f)
        val chrome = WorkshopModalLayouts.workshopChrome(w, h, insets)

        assertTrue("Top HUD left label clears left cutout", chrome.topHudLeftLabelX >= insets.left + 12f)
        assertTrue("Top HUD right edge clears right cutout", chrome.topHudRightEdge <= w - insets.right)
        assertTrue("Top HUD clears top cutout", chrome.topHudY + chrome.topHudH <= h - insets.top + 0.01f)
        assertTrue("Expanded dock clears right cutout", chrome.dockPanel.right <= w - insets.right)
        assertTrue("Collapsed dock clears right cutout", chrome.dockCollapsedPanel.right <= w - insets.right)
        assertTrue("Dock bottom clears bottom gesture inset", chrome.dockPanel.y >= insets.bottom)
        assertTrue("Hint banner clears left cutout", chrome.hintBannerRect.x >= insets.left)
        assertTrue("Selection bar clears left cutout", chrome.selectionBarStartX >= insets.left)
        assertTrue("Selection bar clears bottom gesture inset", chrome.selectionBarY >= insets.bottom)

        val settings = WorkshopModalLayouts.settings(w, h, insets)
        assertTrue("Settings modal clears left cutout", settings.card.x >= insets.left)
        assertTrue("Settings modal clears right cutout", settings.card.right <= w - insets.right)
    }
}
