package com.happypuppy.gizmoworks.ui

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.happypuppy.gizmoworks.render.WorkshopSprites
import com.happypuppy.gizmoworks.sim.AirPressurePreset
import com.happypuppy.gizmoworks.sim.AssistMode
import com.happypuppy.gizmoworks.sim.BackdropTheme
import com.happypuppy.gizmoworks.sim.ConnectorType
import com.happypuppy.gizmoworks.sim.ContraptionEngine
import com.happypuppy.gizmoworks.sim.GamePhase
import com.happypuppy.gizmoworks.sim.GravityPreset
import com.happypuppy.gizmoworks.sim.PartType
import com.happypuppy.gizmoworks.sim.PersistedProgress
import com.happypuppy.gizmoworks.sim.PlacedPart
import com.happypuppy.gizmoworks.sim.PlayerSettings
import com.happypuppy.gizmoworks.sim.PuzzleCatalog
import com.happypuppy.gizmoworks.sim.SocketType
import com.happypuppy.gizmoworks.sim.WorkshopBlueprint
import com.happypuppy.gizmoworks.sim.WorkshopConstants

data class AppBuildInfo(
    val versionName: String = "1.0.0",
    val versionCode: Long = 1L,
    val systemReducedMotion: Boolean = false,
    val systemReducedMotionProvider: () -> Boolean = { systemReducedMotion },
    val readSafeInsetsPx: (IntArray) -> Unit = {},
)

enum class ActiveSheet {
    NONE,
    HOW_TO_TINKER,
    SETTINGS,
    ABOUT,
    RESET_CONFIRM,
    SANDBOX_ENV,
    SANDBOX_SLOTS,
}

/**
 * HappyPuppyApps Option A dark-first 16-bit icon-driven HUD, Auto-Collapsing Parts Dock,
 * Compact Contextual Selection Bar, and all Modal Screens (zero-GC render path).
 */
class WorkshopHudAndModals(
    private val sprites: WorkshopSprites,
    private val buildInfo: AppBuildInfo,
    private val engine: ContraptionEngine,
    private val onSaveSettings: (PlayerSettings) -> Unit,
    private val onResetCampaign: () -> Unit,
    private val onSaveSandboxSlot: (Int, String, WorkshopBlueprint) -> Unit,
    private val onSkipSplash: () -> Unit,
    private val onUiClick: () -> Unit,
    private val onPlaySfx: (String) -> Unit,
    private val onRateApp: () -> Unit,
    private val onOpenPrivacy: () -> Unit,
) {
    private val layout = GlyphLayout()
    private val modalCard = HitRect()

    var activeSheet: ActiveSheet = ActiveSheet.NONE
        private set
    var selectedChapter: Int = 1
    var sandboxBinPage: Int = 0
    var dockCollapsed: Boolean = false
    var isZoomed: Boolean = false

    private var worldW: Float = WorkshopConstants.VIRTUAL_W
    private var worldH: Float = WorkshopConstants.VIRTUAL_H
    private var safeInsets: SafeInsets = SafeInsets.ZERO
    private var animTime: Float = 0f

    // --- Pressed UI touch feedback (primitive fields, zero allocations) ---
    private var hasPressedUi: Boolean = false
    private var pressedUiX: Float = 0f
    private var pressedUiY: Float = 0f

    // --- Reusable HitRects (zero per-frame allocations) ---
    // Top HUD (visual 64x48u rects; hit-testing expands downward to 64x64u via containsHudHit)
    private val hudUndo = HitRect()
    private val hudRedo = HitRect()
    private val hudGrid = HitRect()
    private val hudFit = HitRect()
    private val hudHintOrEnv = HitRect()
    private val hudSlots = HitRect()
    private val hudSpeed = HitRect()
    private val hudPlayStop = HitRect()
    private val hudPause = HitRect()

    // Hint stage 1/2 banner buttons
    private val hintBannerStage2 = HitRect()
    private val hintBannerClose = HitRect()

    // Parts Dock (zero-allocation cached entries)
    private val dockPrevPage = HitRect()
    private val dockNextPage = HitRect()
    private val dockTiles = Array(12) { HitRect() }
    private val dockTileTypes = Array<PartType?>(12) { null }
    private val dockTileCounts = IntArray(12)
    private var dockTileCount: Int = 0

    // Contextual Selection Bar (packed dynamically for selected part, >= 64x64u buttons, >= 6u gaps)
    private val selBarRect = HitRect()
    private val selRotLeft = HitRect()
    private val selRotRight = HitRect()
    private val selFlip = HitRect()
    private val selNudgeL = HitRect()
    private val selNudgeU = HitRect()
    private val selNudgeD = HitRect()
    private val selNudgeR = HitRect()
    private val selLink = HitRect()
    private val selDelete = HitRect()
    private var selHasRot: Boolean = false
    private var selHasFlip: Boolean = false
    private var selHasLink: Boolean = false

    // Title screen buttons
    private val titleCampaign = HitRect()
    private val titleSandbox = HitRect()
    private val titleHowTo = HitRect()
    private val titleSettings = HitRect()
    private val titleAbout = HitRect()

    // Chapter select
    private val chapterTabs = Array(5) { HitRect() }
    private val puzzleCards = Array(6) { HitRect() }
    private val chapterBack = HitRect()

    // Pause / Solved / Confirm / About
    private val modalBtn1 = HitRect()
    private val modalBtn2 = HitRect()
    private val modalBtn3 = HitRect()
    private val modalBtn4 = HitRect()
    private val modalBtn5 = HitRect()

    // Settings / About / HowTo / Sandbox Env / Sandbox Slots
    private val sheetClose = HitRect()
    private val setRows = Array(8) { HitRect() }
    private val envGravBtns = Array(4) { HitRect() }
    private val envAirBtns = Array(3) { HitRect() }
    private val envBgBtns = Array(5) { HitRect() }
    private val envTemplateBtns = Array(3) { HitRect() }
    private val slotSaveBtns = Array(6) { HitRect() }
    private val slotLoadBtns = Array(6) { HitRect() }

    // Reusable scratch geometry & cached strings (zero per-frame allocations)
    private val tooltipRect = HitRect()
    private val wiringPillRect = HitRect()
    private val settingsPillRect = HitRect()
    private val tmpColor = Color()
    private var cachedHintSource: String? = null
    private var cachedHintLine1: String = ""
    private var cachedHintLine2: String? = null
    private var cachedHintMaxW: Float = -1f
    private val versionLabel: String = "v${buildInfo.versionName} (${buildInfo.versionCode})  |  MIT LICENSE"
    private var cachedTotalStars: Int = -1
    private var cachedTitleStarsLabel: String = ""
    private var cachedChapterStarsLabel: String = ""
    private var cachedSolvedTimeTenths: Int = -1
    private var cachedSolvedParts: Int = -1
    private var cachedSolvedStatsLabel: String = ""
    private val cachedSlotLabels = Array(6) { i -> "Slot ${i + 1} (Empty)" }
    private val cachedSlotParts = IntArray(6) { -1 }
    private val cachedSlotNames = Array<String?>(6) { null }

    // Cached layout specs refreshed only when worldW/worldH/safeInsets change (zero per-frame allocations)
    private var chromeLayout = WorkshopModalLayouts.workshopChrome(worldW, worldH, safeInsets)
    private var introSplashLayout = WorkshopModalLayouts.introSplash(worldW, worldH)
    private var titleLayout = WorkshopModalLayouts.title(worldW, worldH, safeInsets)
    private var chapterLayout = WorkshopModalLayouts.chapterSelect(worldW, worldH, safeInsets)
    private var pauseCampaignLayout = WorkshopModalLayouts.pause(false, worldW, worldH, safeInsets)
    private var pauseSandboxLayout = WorkshopModalLayouts.pause(true, worldW, worldH, safeInsets)
    private var solvedLayout = WorkshopModalLayouts.solved(worldW, worldH, safeInsets)
    private var howToLayout = WorkshopModalLayouts.howTo(worldW, worldH, safeInsets)
    private var settingsLayout = WorkshopModalLayouts.settings(worldW, worldH, safeInsets)
    private var resetConfirmLayout = WorkshopModalLayouts.resetConfirm(worldW, worldH, safeInsets)
    private var aboutLayout = WorkshopModalLayouts.about(worldW, worldH, safeInsets)
    private var sandboxEnvLayout = WorkshopModalLayouts.sandboxEnv(worldW, worldH, safeInsets)
    private var sandboxSlotsLayout = WorkshopModalLayouts.sandboxSlots(worldW, worldH, safeInsets)

    fun setPressedUiPoint(ux: Float?, uy: Float?) {
        if (ux != null && uy != null) {
            hasPressedUi = true
            pressedUiX = ux
            pressedUiY = uy
        } else {
            hasPressedUi = false
        }
    }

    private fun isPressed(rect: HitRect): Boolean =
        hasPressedUi && rect.contains(pressedUiX, pressedUiY)

    private fun containsHudHit(rect: HitRect, ux: Float, uy: Float): Boolean =
        rect.w > 0f && rect.h > 0f &&
            ux >= rect.x && ux <= rect.x + rect.w &&
            uy >= chromeLayout.topHudHitBottom && uy <= chromeLayout.topHudHitBottom + chromeLayout.topHudHitH

    private fun isHudPressed(rect: HitRect): Boolean =
        hasPressedUi && containsHudHit(rect, pressedUiX, pressedUiY)

    fun dockLeftEdge(): Float = chromeLayout.dockExpandedX - 4f

    fun playfieldFitCameraX(viewportWorldW: Float): Float {
        if (viewportWorldW <= WorkshopConstants.VIRTUAL_W + 2f &&
            safeInsets.left == 0f &&
            safeInsets.right == 0f
        ) {
            return viewportWorldW * 0.5f
        }
        val playfieldCenterX = (WorkshopConstants.PLAYFIELD_LEFT + WorkshopConstants.PLAYFIELD_RIGHT) * 0.5f
        val availCenterX = (safeInsets.left + chromeLayout.dockExpandedX) * 0.5f
        return playfieldCenterX + viewportWorldW * 0.5f - availCenterX
    }

    fun playfieldFitCameraY(viewportWorldH: Float): Float {
        if (viewportWorldH <= WorkshopConstants.VIRTUAL_H + 2f &&
            safeInsets.top == 0f &&
            safeInsets.bottom == 0f
        ) {
            return viewportWorldH * 0.5f
        }
        val playfieldCenterY = (WorkshopConstants.PLAYFIELD_BOTTOM + WorkshopConstants.PLAYFIELD_TOP) * 0.5f
        val availCenterY = (safeInsets.bottom + chromeLayout.topHudY) * 0.5f
        return playfieldCenterY + viewportWorldH * 0.5f - availCenterY
    }

    fun updateLayout(w: Float, h: Float, insets: SafeInsets = safeInsets) {
        val changed = w != worldW || h != worldH || insets != safeInsets
        worldW = w
        worldH = h
        safeInsets = insets
        if (changed) {
            chromeLayout = WorkshopModalLayouts.workshopChrome(w, h, insets)
            introSplashLayout = WorkshopModalLayouts.introSplash(w, h)
            titleLayout = WorkshopModalLayouts.title(w, h, insets)
            chapterLayout = WorkshopModalLayouts.chapterSelect(w, h, insets)
            pauseCampaignLayout = WorkshopModalLayouts.pause(false, w, h, insets)
            pauseSandboxLayout = WorkshopModalLayouts.pause(true, w, h, insets)
            solvedLayout = WorkshopModalLayouts.solved(w, h, insets)
            howToLayout = WorkshopModalLayouts.howTo(w, h, insets)
            settingsLayout = WorkshopModalLayouts.settings(w, h, insets)
            resetConfirmLayout = WorkshopModalLayouts.resetConfirm(w, h, insets)
            aboutLayout = WorkshopModalLayouts.about(w, h, insets)
            sandboxEnvLayout = WorkshopModalLayouts.sandboxEnv(w, h, insets)
            sandboxSlotsLayout = WorkshopModalLayouts.sandboxSlots(w, h, insets)
        }
        layoutTopHud()
        layoutPartsDock()
        layoutSelectionBar(engine.editor.selectedPart())
    }

    fun stepAnimation(dt: Float) {
        animTime += dt
    }

    fun closeSheet() {
        activeSheet = ActiveSheet.NONE
        hasPressedUi = false
    }

    fun isModalBlocking(): Boolean =
        activeSheet != ActiveSheet.NONE ||
            engine.phase == GamePhase.INTRO ||
            engine.phase == GamePhase.READY ||
            engine.phase == GamePhase.CHAPTER_SELECT ||
            engine.phase == GamePhase.PAUSED ||
            engine.phase == GamePhase.PUZZLE_SOLVED

    private fun layoutTopHud() {
        val y = chromeLayout.topHudY + 2f
        val bw = WorkshopUiControls.TOP_HUD_BTN_SIZE
        val bh = WorkshopUiControls.TOP_HUD_BTN_VISUAL_H
        val playW = WorkshopUiControls.TOP_HUD_PLAY_W
        val gap = WorkshopUiControls.TOP_HUD_GAP
        val rightEdge = chromeLayout.topHudRightEdge

        hudPause.set(rightEdge - bw, y, bw, bh)
        hudPlayStop.set(hudPause.x - gap - playW, y, playW, bh)
        hudSpeed.set(hudPlayStop.x - gap - bw, y, bw, bh)
        hudHintOrEnv.set(hudSpeed.x - gap - bw, y, bw, bh)
        hudSlots.set(hudHintOrEnv.x - gap - bw, y, bw, bh)
        val leftOfAction = if (engine.isSandboxMode()) hudSlots.x else hudHintOrEnv.x
        hudGrid.set(leftOfAction - gap - bw, y, bw, bh)
        hudRedo.set(hudGrid.x - gap - bw, y, bw, bh)
        hudUndo.set(hudRedo.x - gap - bw, y, bw, bh)
        hudFit.set(hudUndo.x - gap - bw, y, bw, bh)

        hintBannerClose.set(chromeLayout.hintBannerCloseRect)
        hintBannerStage2.set(chromeLayout.hintBannerStage2Rect)
    }

    private fun layoutPartsDock() {
        for (i in 0 until 12) {
            chromeLayout.dockTileRect(i, dockTiles[i])
        }
        chromeLayout.dockPrevPageRect(dockPrevPage)
        chromeLayout.dockNextPageRect(dockNextPage)
    }

    private fun layoutSelectionBar(sel: PlacedPart?) {
        val y = chromeLayout.selectionBarY
        val sz = chromeLayout.selectionBarBtnSize
        val gap = chromeLayout.selectionBarGap
        val pad = 6f
        val startX = chromeLayout.selectionBarStartX
        var x = startX

        val valid = sel != null && !sel.locked
        val showRot = valid && sel.type.rotatable
        val showFlip = valid && sel.type.flippable
        val showLink = valid && sel.type.sockets.isNotEmpty()
        selHasRot = showRot
        selHasFlip = showFlip
        selHasLink = showLink

        if (showRot) {
            selRotLeft.set(x, y, sz, sz); x += sz + gap
            selRotRight.set(x, y, sz, sz); x += sz + gap
        } else {
            selRotLeft.set(0f, 0f, 0f, 0f)
            selRotRight.set(0f, 0f, 0f, 0f)
        }
        if (showFlip) {
            selFlip.set(x, y, sz, sz); x += sz + gap
        } else {
            selFlip.set(0f, 0f, 0f, 0f)
        }
        selNudgeL.set(x, y, sz, sz); x += sz + gap
        selNudgeU.set(x, y, sz, sz); x += sz + gap
        selNudgeD.set(x, y, sz, sz); x += sz + gap
        selNudgeR.set(x, y, sz, sz); x += sz + gap
        if (showLink) {
            selLink.set(x, y, sz, sz); x += sz + gap
        } else {
            selLink.set(0f, 0f, 0f, 0f)
        }
        selDelete.set(x, y, sz, sz); x += sz

        selBarRect.set(startX - pad, y - pad, (x - startX) + pad * 2f, sz + pad * 2f)
    }

    fun handleTopHudOrSelectionTap(ux: Float, uy: Float, onFitCamera: () -> Unit): Boolean {
        layoutTopHud()
        if (uy >= chromeLayout.topHudHitBottom) {
            if (containsHudHit(hudPause, ux, uy)) {
                onUiClick()
                hasPressedUi = false
                engine.pauseGame()
                return true
            }
            if (containsHudHit(hudPlayStop, ux, uy)) {
                engine.togglePlayStop()
                return true
            }
            if (containsHudHit(hudSpeed, ux, uy)) {
                onUiClick()
                engine.fastForward = !engine.fastForward
                return true
            }
            if (isZoomed && containsHudHit(hudFit, ux, uy)) {
                onUiClick()
                onFitCamera()
                return true
            }
            if (engine.isSandboxMode()) {
                if (containsHudHit(hudHintOrEnv, ux, uy)) {
                    onUiClick()
                    hasPressedUi = false
                    activeSheet = ActiveSheet.SANDBOX_ENV
                    return true
                }
                if (containsHudHit(hudSlots, ux, uy)) {
                    onUiClick()
                    hasPressedUi = false
                    activeSheet = ActiveSheet.SANDBOX_SLOTS
                    return true
                }
            } else if (!engine.isSimulatingOrSolved() && containsHudHit(hudHintOrEnv, ux, uy)) {
                onUiClick()
                engine.advanceHint()
                return true
            }
            if (!engine.isSimulatingOrSolved()) {
                if (containsHudHit(hudGrid, ux, uy)) {
                    onUiClick()
                    engine.editor.snapGridEnabled = !engine.editor.snapGridEnabled
                    return true
                }
                if (containsHudHit(hudUndo, ux, uy)) {
                    if (engine.editor.undo()) onUiClick()
                    return true
                }
                if (containsHudHit(hudRedo, ux, uy)) {
                    if (engine.editor.redo()) onUiClick()
                    return true
                }
            }
            if (uy >= chromeLayout.topHudY) {
                return true
            }
        }

        // Stage 1/2 Hint banner controls
        if (!engine.isSimulatingOrSolved() && engine.hintStage >= 1 && engine.currentPuzzle != null) {
            if (hintBannerStage2.contains(ux, uy)) {
                onUiClick()
                if (engine.hintStage == 1) engine.advanceHint()
                return true
            }
            if (hintBannerClose.contains(ux, uy)) {
                onUiClick()
                hasPressedUi = false
                engine.dismissHint()
                return true
            }
        }

        // Sandbox parts dock pagination buttons
        if (!engine.isSimulatingOrSolved() && engine.isSandboxMode() && !dockCollapsed) {
            if (dockPrevPage.contains(ux, uy)) {
                onUiClick()
                val totalPages = (PartType.SANDBOX_PARTS.size + 9) / 10
                sandboxBinPage = (sandboxBinPage - 1 + totalPages) % totalPages
                return true
            }
            if (dockNextPage.contains(ux, uy)) {
                onUiClick()
                val totalPages = (PartType.SANDBOX_PARTS.size + 9) / 10
                sandboxBinPage = (sandboxBinPage + 1) % totalPages
                return true
            }
        }

        // Contextual selection bar buttons (always recompute packed hit rects first)
        val sel = if (!engine.isSimulatingOrSolved()) engine.editor.selectedPart() else null
        layoutSelectionBar(sel)
        if (sel != null && !sel.locked) {
            if (selHasRot && selRotLeft.contains(ux, uy)) {
                if (engine.editor.rotateSelected(sel.type.angleStep.coerceAtLeast(15f))) onPlaySfx("part_rotate")
                return true
            }
            if (selHasRot && selRotRight.contains(ux, uy)) {
                if (engine.editor.rotateSelected(-sel.type.angleStep.coerceAtLeast(15f))) onPlaySfx("part_rotate")
                return true
            }
            if (selHasFlip && selFlip.contains(ux, uy)) {
                if (engine.editor.flipSelected()) onPlaySfx("part_rotate")
                return true
            }
            if (selNudgeL.contains(ux, uy)) {
                if (engine.editor.nudgeSelected(-WorkshopConstants.NUDGE_STEP, 0f)) onPlaySfx("part_snap")
                return true
            }
            if (selNudgeU.contains(ux, uy)) {
                if (engine.editor.nudgeSelected(0f, WorkshopConstants.NUDGE_STEP)) onPlaySfx("part_snap")
                return true
            }
            if (selNudgeD.contains(ux, uy)) {
                if (engine.editor.nudgeSelected(0f, -WorkshopConstants.NUDGE_STEP)) onPlaySfx("part_snap")
                return true
            }
            if (selNudgeR.contains(ux, uy)) {
                if (engine.editor.nudgeSelected(WorkshopConstants.NUDGE_STEP, 0f)) onPlaySfx("part_snap")
                return true
            }
            if (selHasLink && selLink.contains(ux, uy)) {
                val sock = sel.type.sockets.first().type
                val connType = when (sock) {
                    SocketType.ROPE_SOCKET -> ConnectorType.ROPE
                    SocketType.BELT_SOCKET -> ConnectorType.FAN_BELT
                    SocketType.WIRE_SOCKET -> ConnectorType.WIRE
                }
                if (engine.editor.startWiring(connType, sel.id)) onUiClick()
                return true
            }
            if (selDelete.contains(ux, uy)) {
                if (engine.editor.deleteSelected()) {
                    hasPressedUi = false
                    onPlaySfx("part_delete")
                }
                return true
            }
        }

        return false
    }

    fun hitTestPartsDock(ux: Float, uy: Float): PartType? {
        if (dockCollapsed || ux < chromeLayout.dockExpandedX) return null
        refreshDockEntries()
        for (i in 0 until dockTileCount) {
            if (i < dockTiles.size && dockTiles[i].contains(ux, uy)) {
                return dockTileTypes[i]
            }
        }
        return null
    }

    private fun refreshDockEntries() {
        dockTileCount = engine.editor.fillDockEntries(dockTileTypes, dockTileCounts, sandboxBinPage)
    }

    fun handleTap(ux: Float, uy: Float) {
        if (engine.phase == GamePhase.INTRO) {
            hasPressedUi = false
            onSkipSplash()
            return
        }

        if (activeSheet != ActiveSheet.NONE) {
            handleActiveSheetTap(ux, uy)
            return
        }

        when (engine.phase) {
            GamePhase.READY -> handleTitleTap(ux, uy)
            GamePhase.CHAPTER_SELECT -> handleChapterSelectTap(ux, uy)
            GamePhase.PAUSED -> handlePausedTap(ux, uy)
            GamePhase.PUZZLE_SOLVED -> handleSolvedTap(ux, uy)
            else -> Unit
        }
    }

    private fun handleTitleTap(ux: Float, uy: Float) {
        layoutTitleCard()
        when {
            titleCampaign.contains(ux, uy) -> {
                onUiClick()
                hasPressedUi = false
                engine.openChapterSelect()
            }
            titleSandbox.contains(ux, uy) -> {
                onUiClick()
                hasPressedUi = false
                engine.startSandbox()
            }
            titleHowTo.contains(ux, uy) -> {
                onUiClick()
                hasPressedUi = false
                activeSheet = ActiveSheet.HOW_TO_TINKER
            }
            titleSettings.contains(ux, uy) -> {
                onUiClick()
                hasPressedUi = false
                activeSheet = ActiveSheet.SETTINGS
            }
            titleAbout.contains(ux, uy) -> {
                onUiClick()
                hasPressedUi = false
                activeSheet = ActiveSheet.ABOUT
            }
        }
    }

    private fun handleChapterSelectTap(ux: Float, uy: Float) {
        layoutChapterSelect()
        if (chapterBack.contains(ux, uy)) {
            onUiClick()
            hasPressedUi = false
            engine.returnToTitle()
            return
        }
        for (i in 0 until 5) {
            if (chapterTabs[i].contains(ux, uy)) {
                onUiClick()
                selectedChapter = i + 1
                return
            }
        }
        val puzzles = PuzzleCatalog.puzzlesForChapter(selectedChapter)
        for (i in puzzles.indices) {
            if (i < puzzleCards.size && puzzleCards[i].contains(ux, uy)) {
                onUiClick()
                hasPressedUi = false
                engine.loadCampaignPuzzle(puzzles[i])
                return
            }
        }
    }

    private fun handlePausedTap(ux: Float, uy: Float) {
        layoutPauseModal()
        when {
            modalBtn1.contains(ux, uy) -> {
                onUiClick()
                hasPressedUi = false
                engine.resumeGame()
            }
            modalBtn2.contains(ux, uy) -> {
                onUiClick()
                hasPressedUi = false
                if (engine.isSimulatingOrSolved()) {
                    engine.resumeGame()
                    engine.stopSimulation()
                } else if (engine.currentPuzzle != null) {
                    engine.loadCampaignPuzzle(engine.currentPuzzle!!)
                } else {
                    engine.startSandbox()
                }
            }
            modalBtn3.contains(ux, uy) -> {
                onUiClick()
                hasPressedUi = false
                activeSheet = ActiveSheet.SETTINGS
            }
            !engine.isSandboxMode() && modalBtn4.contains(ux, uy) -> {
                onUiClick()
                hasPressedUi = false
                engine.openChapterSelect()
            }
            modalBtn5.contains(ux, uy) -> {
                onUiClick()
                hasPressedUi = false
                engine.returnToTitle()
            }
        }
    }

    private fun handleSolvedTap(ux: Float, uy: Float) {
        layoutSolvedModal()
        when {
            modalBtn1.contains(ux, uy) -> {
                onUiClick()
                hasPressedUi = false
                val next = engine.currentPuzzle?.let { PuzzleCatalog.nextPuzzle(it.id) }
                if (next != null) {
                    engine.loadCampaignPuzzle(next)
                } else {
                    engine.openChapterSelect()
                }
            }
            modalBtn2.contains(ux, uy) -> {
                onUiClick()
                hasPressedUi = false
                engine.currentPuzzle?.let { engine.loadCampaignPuzzle(it) }
            }
            modalBtn3.contains(ux, uy) -> {
                onUiClick()
                hasPressedUi = false
                engine.stopSimulation()
            }
        }
    }

    private fun handleActiveSheetTap(ux: Float, uy: Float) {
        when (activeSheet) {
            ActiveSheet.HOW_TO_TINKER -> {
                layoutHowToSheet()
                if (sheetClose.contains(ux, uy)) {
                    onUiClick()
                    hasPressedUi = false
                    activeSheet = ActiveSheet.NONE
                }
            }
            ActiveSheet.SETTINGS -> {
                layoutSettingsSheet()
                val s = engine.progress.settings
                when {
                    sheetClose.contains(ux, uy) -> {
                        onUiClick()
                        hasPressedUi = false
                        activeSheet = ActiveSheet.NONE
                    }
                    setRows[0].contains(ux, uy) -> {
                        onUiClick()
                        onSaveSettings(s.copy(soundEnabled = !s.soundEnabled))
                    }
                    setRows[1].contains(ux, uy) -> {
                        onUiClick()
                        onSaveSettings(s.copy(musicEnabled = !s.musicEnabled))
                    }
                    setRows[2].contains(ux, uy) -> {
                        onUiClick()
                        onSaveSettings(s.copy(hapticsEnabled = !s.hapticsEnabled))
                    }
                    setRows[3].contains(ux, uy) -> {
                        onUiClick()
                        val nextAssist = if (s.assistMode == AssistMode.ASSISTED) AssistMode.CLASSIC else AssistMode.ASSISTED
                        onSaveSettings(s.copy(assistMode = nextAssist))
                    }
                    setRows[4].contains(ux, uy) -> {
                        onUiClick()
                        val nextGrid = !s.snapGridDefault
                        engine.editor.snapGridEnabled = nextGrid
                        onSaveSettings(s.copy(snapGridDefault = nextGrid))
                    }
                    setRows[5].contains(ux, uy) -> {
                        if (!buildInfo.systemReducedMotionProvider()) {
                            onUiClick()
                            onSaveSettings(s.copy(reducedMotion = !s.reducedMotion))
                        }
                    }
                    setRows[6].contains(ux, uy) -> {
                        onUiClick()
                        hasPressedUi = false
                        activeSheet = ActiveSheet.ABOUT
                    }
                    setRows[7].contains(ux, uy) -> {
                        onUiClick()
                        hasPressedUi = false
                        activeSheet = ActiveSheet.RESET_CONFIRM
                    }
                }
            }
            ActiveSheet.RESET_CONFIRM -> {
                layoutResetConfirm()
                if (modalBtn1.contains(ux, uy)) {
                    onUiClick()
                    hasPressedUi = false
                    activeSheet = ActiveSheet.SETTINGS
                } else if (modalBtn2.contains(ux, uy)) {
                    onUiClick()
                    hasPressedUi = false
                    onResetCampaign()
                    activeSheet = ActiveSheet.SETTINGS
                }
            }
            ActiveSheet.ABOUT -> {
                layoutAboutSheet()
                when {
                    sheetClose.contains(ux, uy) -> {
                        onUiClick()
                        hasPressedUi = false
                        activeSheet = ActiveSheet.NONE
                    }
                    modalBtn1.contains(ux, uy) -> {
                        onUiClick()
                        onOpenPrivacy()
                    }
                    modalBtn2.contains(ux, uy) -> {
                        onUiClick()
                        onRateApp()
                    }
                }
            }
            ActiveSheet.SANDBOX_ENV -> {
                layoutSandboxEnvSheet()
                if (sheetClose.contains(ux, uy)) {
                    onUiClick()
                    hasPressedUi = false
                    activeSheet = ActiveSheet.NONE
                    return
                }
                for (i in GravityPreset.entries.indices) {
                    if (envGravBtns[i].contains(ux, uy)) {
                        onUiClick()
                        engine.editor.gravity = GravityPreset.entries[i]
                        return
                    }
                }
                for (i in AirPressurePreset.entries.indices) {
                    if (envAirBtns[i].contains(ux, uy)) {
                        onUiClick()
                        engine.editor.airPressure = AirPressurePreset.entries[i]
                        return
                    }
                }
                for (i in BackdropTheme.entries.indices) {
                    if (envBgBtns[i].contains(ux, uy)) {
                        onUiClick()
                        engine.editor.backdrop = BackdropTheme.entries[i]
                        return
                    }
                }
                val templates = PuzzleCatalog.sandboxTemplates
                for (i in templates.indices) {
                    if (envTemplateBtns[i].contains(ux, uy)) {
                        onUiClick()
                        hasPressedUi = false
                        engine.startSandbox(templates[i].second)
                        activeSheet = ActiveSheet.NONE
                        return
                    }
                }
            }
            ActiveSheet.SANDBOX_SLOTS -> {
                layoutSandboxSlotsSheet()
                if (sheetClose.contains(ux, uy)) {
                    onUiClick()
                    hasPressedUi = false
                    activeSheet = ActiveSheet.NONE
                    return
                }
                for (i in 0 until 6) {
                    if (slotSaveBtns[i].contains(ux, uy)) {
                        onUiClick()
                        onSaveSandboxSlot(i, "Workshop ${i + 1}", engine.editor.snapshotBlueprint())
                        return
                    }
                    if (slotLoadBtns[i].contains(ux, uy)) {
                        val slot = engine.progress.sandboxSlots.getOrNull(i)
                        if (slot?.hasData == true && slot.blueprint != null) {
                            onUiClick()
                            hasPressedUi = false
                            engine.startSandbox(slot.blueprint)
                            activeSheet = ActiveSheet.NONE
                        }
                        return
                    }
                }
            }
            ActiveSheet.NONE -> Unit
        }
    }

    fun renderHudAndOverlays(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        splash: StartupSplashController,
        progress: PersistedProgress,
    ) {
        layoutTopHud()
        layoutPartsDock()
        layoutSelectionBar(engine.editor.selectedPart())

        if (engine.phase == GamePhase.INTRO) {
            if (splash.isRevealingUnderlying) {
                renderTitleScreen(batch, shapes, progress)
            }
            renderIntroSplash(batch, shapes, splash)
            return
        }

        if (engine.phase == GamePhase.EDITING ||
            engine.phase == GamePhase.SIMULATING ||
            engine.phase == GamePhase.SANDBOX_EDIT ||
            engine.phase == GamePhase.SANDBOX_RUN ||
            engine.phase == GamePhase.PAUSED ||
            engine.phase == GamePhase.PUZZLE_SOLVED
        ) {
            renderWorkshopHud(batch, shapes)
        }

        when {
            activeSheet == ActiveSheet.HOW_TO_TINKER -> renderHowToSheet(batch, shapes)
            activeSheet == ActiveSheet.SETTINGS -> renderSettingsSheet(batch, shapes, progress.settings)
            activeSheet == ActiveSheet.RESET_CONFIRM -> renderResetConfirmSheet(batch, shapes)
            activeSheet == ActiveSheet.ABOUT -> renderAboutSheet(batch, shapes)
            activeSheet == ActiveSheet.SANDBOX_ENV -> renderSandboxEnvSheet(batch, shapes)
            activeSheet == ActiveSheet.SANDBOX_SLOTS -> renderSandboxSlotsSheet(batch, shapes, progress)
            engine.phase == GamePhase.READY -> renderTitleScreen(batch, shapes, progress)
            engine.phase == GamePhase.CHAPTER_SELECT -> renderChapterSelectScreen(batch, shapes, progress)
            engine.phase == GamePhase.PAUSED -> renderPauseModal(batch, shapes)
            engine.phase == GamePhase.PUZZLE_SOLVED -> renderSolvedModal(batch, shapes)
        }
    }

    private fun renderIntroSplash(batch: SpriteBatch, shapes: ShapeRenderer, splash: StartupSplashController) {
        val spec = introSplashLayout
        val bgAlpha = splash.backdropAlpha
        val fgAlpha = splash.contentAlpha
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        tmpColor.set(GameUiPalette.BG_CANVAS.r, GameUiPalette.BG_CANVAS.g, GameUiPalette.BG_CANVAS.b, bgAlpha)
        shapes.color = tmpColor
        shapes.rect(0f, 0f, worldW, worldH)
        if (fgAlpha > 0.02f) {
            tmpColor.set(GameUiPalette.BORDER_SUBTLE.r, GameUiPalette.BORDER_SUBTLE.g, GameUiPalette.BORDER_SUBTLE.b, fgAlpha)
            GameUiPrimitives.drawRoundedRectFilled(shapes, spec.barX, spec.barY, spec.barW, 8f, 4f, tmpColor)
            tmpColor.set(GameUiPalette.ACCENT_PRIMARY.r, GameUiPalette.ACCENT_PRIMARY.g, GameUiPalette.ACCENT_PRIMARY.b, fgAlpha)
            GameUiPrimitives.drawRoundedRectFilled(shapes, spec.barX, spec.barY, spec.barW * splash.progress, 8f, 4f, tmpColor)
        }
        shapes.end()

        if (fgAlpha > 0.02f) {
            batch.begin()
            batch.setColor(1f, 1f, 1f, fgAlpha)
            val logo = sprites.happyPuppyLogo
            val s = splash.contentScale
            val lw = 156f * s
            val lh = lw * (logo.height.toFloat() / logo.width.toFloat())
            batch.draw(logo, spec.cx - lw * 0.5f, spec.logoAnchorY - lh * 0.3f, lw, lh)
            batch.setColor(1f, 1f, 1f, 1f)

            val cx = spec.cx
            tmpColor.set(GameUiPalette.TEXT_SECONDARY.r, GameUiPalette.TEXT_SECONDARY.g, GameUiPalette.TEXT_SECONDARY.b, fgAlpha)
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "HAPPY PUPPY APPS PRESENTS", cx, spec.presentsY, WorkshopTypography.SUBTITLE, tmpColor)
            tmpColor.set(GameUiPalette.ACCENT_WARN.r, GameUiPalette.ACCENT_WARN.g, GameUiPalette.ACCENT_WARN.b, fgAlpha)
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "CONTRAPTION WORKS", cx, spec.titleY, WorkshopTypography.HERO_TITLE, tmpColor)
            tmpColor.set(GameUiPalette.TEXT_SECONDARY.r, GameUiPalette.TEXT_SECONDARY.g, GameUiPalette.TEXT_SECONDARY.b, fgAlpha * 0.85f)
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "TAP TO SKIP", cx, spec.skipY, WorkshopTypography.PILL_LABEL, tmpColor)
            batch.end()
        }
    }

    /**
     * Resolves an accessible tooltip label and anchor for any held icon-only workshop button.
     */
    private fun resolveWorkshopTooltip(isSim: Boolean, sel: PlacedPart?): String? {
        if (!hasPressedUi || isModalBlocking()) return null
        val anchor: HitRect
        val label: String
        var above = false
        when {
            !isSim && isHudPressed(hudUndo) -> { anchor = hudUndo; label = WorkshopUiControls.UNDO.contentDescription }
            !isSim && isHudPressed(hudRedo) -> { anchor = hudRedo; label = WorkshopUiControls.REDO.contentDescription }
            !isSim && isHudPressed(hudGrid) -> { anchor = hudGrid; label = WorkshopUiControls.GRID.contentDescription }
            isZoomed && isHudPressed(hudFit) -> { anchor = hudFit; label = WorkshopUiControls.FIT.contentDescription }
            engine.isSandboxMode() && isHudPressed(hudSlots) -> { anchor = hudSlots; label = WorkshopUiControls.SLOTS.contentDescription }
            engine.isSandboxMode() && isHudPressed(hudHintOrEnv) -> { anchor = hudHintOrEnv; label = WorkshopUiControls.ENV.contentDescription }
            !engine.isSandboxMode() && !isSim && isHudPressed(hudHintOrEnv) -> { anchor = hudHintOrEnv; label = WorkshopUiControls.HINT.contentDescription }
            isHudPressed(hudSpeed) -> { anchor = hudSpeed; label = WorkshopUiControls.SPEED.contentDescription }
            isHudPressed(hudPlayStop) -> {
                anchor = hudPlayStop
                label = if (isSim) WorkshopUiControls.STOP_SIM.contentDescription else WorkshopUiControls.PLAY_STOP.contentDescription
            }
            isHudPressed(hudPause) -> { anchor = hudPause; label = WorkshopUiControls.PAUSE.contentDescription }
            !isSim && engine.hintStage >= 1 && engine.currentPuzzle != null && isPressed(hintBannerStage2) -> {
                anchor = hintBannerStage2; label = WorkshopUiControls.BLUEPRINT.contentDescription
            }
            !isSim && engine.hintStage >= 1 && engine.currentPuzzle != null && isPressed(hintBannerClose) -> {
                anchor = hintBannerClose; label = WorkshopUiControls.DISMISS_HINT.contentDescription
            }
            !isSim && engine.isSandboxMode() && !dockCollapsed && isPressed(dockPrevPage) -> {
                anchor = dockPrevPage; label = WorkshopUiControls.DOCK_PREV.contentDescription; above = true
            }
            !isSim && engine.isSandboxMode() && !dockCollapsed && isPressed(dockNextPage) -> {
                anchor = dockNextPage; label = WorkshopUiControls.DOCK_NEXT.contentDescription; above = true
            }
            sel != null && !sel.locked && selHasRot && isPressed(selRotLeft) -> {
                anchor = selRotLeft; label = WorkshopUiControls.ROT_CCW.contentDescription; above = true
            }
            sel != null && !sel.locked && selHasRot && isPressed(selRotRight) -> {
                anchor = selRotRight; label = WorkshopUiControls.ROT_CW.contentDescription; above = true
            }
            sel != null && !sel.locked && selHasFlip && isPressed(selFlip) -> {
                anchor = selFlip; label = WorkshopUiControls.FLIP.contentDescription; above = true
            }
            sel != null && !sel.locked && isPressed(selNudgeL) -> {
                anchor = selNudgeL; label = WorkshopUiControls.NUDGE_LEFT.contentDescription; above = true
            }
            sel != null && !sel.locked && isPressed(selNudgeU) -> {
                anchor = selNudgeU; label = WorkshopUiControls.NUDGE_UP.contentDescription; above = true
            }
            sel != null && !sel.locked && isPressed(selNudgeD) -> {
                anchor = selNudgeD; label = WorkshopUiControls.NUDGE_DOWN.contentDescription; above = true
            }
            sel != null && !sel.locked && isPressed(selNudgeR) -> {
                anchor = selNudgeR; label = WorkshopUiControls.NUDGE_RIGHT.contentDescription; above = true
            }
            sel != null && !sel.locked && selHasLink && isPressed(selLink) -> {
                anchor = selLink; label = WorkshopUiControls.LINK.contentDescription; above = true
            }
            sel != null && !sel.locked && isPressed(selDelete) -> {
                anchor = selDelete; label = WorkshopUiControls.DELETE.contentDescription; above = true
            }
            else -> return null
        }

        sprites.font.data.setScale(WorkshopTypography.PILL_LABEL)
        layout.setText(sprites.font, label)
        val pillW = (layout.width + WorkshopModalLayouts.TOOLTIP_PAD_X).coerceAtLeast(WorkshopModalLayouts.TOOLTIP_MIN_W)
        val pillH = WorkshopModalLayouts.TOOLTIP_H
        val cx = anchor.x + anchor.w * 0.5f
        val px = (cx - pillW * 0.5f).coerceIn(12f, worldW - pillW - 12f)
        val py = if (above) anchor.y + anchor.h + 12f else anchor.y - pillH - 8f
        tooltipRect.set(px, py, pillW, pillH)
        return label
    }

    private fun updateCachedHintLines(clue: String) {
        val maxW = chromeLayout.hintTextMaxW
        if (cachedHintSource == clue && cachedHintMaxW == maxW) return
        cachedHintSource = clue
        cachedHintMaxW = maxW
        sprites.font.data.setScale(WorkshopTypography.BODY_COMPACT)
        val wrapped = WorkshopTypography.wrapTwoLines(clue, maxW) { candidate ->
            layout.setText(sprites.font, candidate)
            layout.width
        }
        cachedHintLine1 = wrapped.first
        cachedHintLine2 = wrapped.second
    }

    private fun ensureStarLabelsCached(totalStars: Int) {
        if (cachedTotalStars == totalStars) return
        cachedTotalStars = totalStars
        cachedTitleStarsLabel = "16-BIT CONTRAPTION WORKSHOP  |  $totalStars / 90"
        cachedChapterStarsLabel = "CAMPAIGN CHAPTERS  |  $totalStars / 90"
    }

    private fun ensureSolvedStatsCached(timeSec: Float, partsUsed: Int) {
        val tenths = (timeSec * 10f + 0.5f).toInt()
        if (cachedSolvedTimeTenths == tenths && cachedSolvedParts == partsUsed) return
        cachedSolvedTimeTenths = tenths
        cachedSolvedParts = partsUsed
        cachedSolvedStatsLabel = String.format(java.util.Locale.US, "TIME: %.1fS  |  PARTS: %d", timeSec, partsUsed)
    }

    private fun renderWorkshopHud(batch: SpriteBatch, shapes: ShapeRenderer) {
        val isSim = engine.isSimulatingOrSolved()
        val puzzle = engine.currentPuzzle
        val sel = if (!isSim) engine.editor.selectedPart() else null
        layoutSelectionBar(sel)
        if (!isSim && !dockCollapsed) {
            refreshDockEntries()
        }

        val tooltipLabel = resolveWorkshopTooltip(isSim, sel)
        val canUndo = engine.editor.canUndo()
        val canRedo = engine.editor.canRedo()
        val topHudY = chromeLayout.topHudY
        val topHudH = chromeLayout.topHudH

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        // Top HUD Bar (full-bleed width, anchored to top safe edge)
        shapes.color = GameUiPalette.SURFACE_HUD
        shapes.rect(0f, topHudY, worldW, worldH - topHudY)
        shapes.color = GameUiPalette.BORDER_SUBTLE
        shapes.rect(0f, topHudY, worldW, 2f)

        // Top HUD 16-bit icon buttons
        if (!isSim) {
            GameUiPrimitives.drawButtonFilled(
                shapes, hudUndo, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE,
                pressed = canUndo && isHudPressed(hudUndo), disabled = !canUndo,
            )
            GameUiPrimitives.drawButtonFilled(
                shapes, hudRedo, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE,
                pressed = canRedo && isHudPressed(hudRedo), disabled = !canRedo,
            )
            GameUiPrimitives.drawButtonFilled(
                shapes, hudGrid,
                if (engine.editor.snapGridEnabled) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.SURFACE_ELEVATED,
                if (engine.editor.snapGridEnabled) null else GameUiPalette.BORDER_SUBTLE,
                pressed = isHudPressed(hudGrid),
            )
        }
        if (isZoomed) {
            GameUiPrimitives.drawButtonFilled(
                shapes, hudFit, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_PRIMARY,
                pressed = isHudPressed(hudFit),
            )
        }
        if (engine.isSandboxMode()) {
            GameUiPrimitives.drawButtonFilled(
                shapes, hudSlots, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE,
                pressed = isHudPressed(hudSlots),
            )
            GameUiPrimitives.drawButtonFilled(
                shapes, hudHintOrEnv, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_WARN,
                pressed = isHudPressed(hudHintOrEnv),
            )
        } else if (!isSim) {
            GameUiPrimitives.drawButtonFilled(
                shapes, hudHintOrEnv,
                if (engine.hintStage > 0) GameUiPalette.ACCENT_WARN else GameUiPalette.SURFACE_ELEVATED,
                if (engine.hintStage > 0) null else GameUiPalette.BORDER_SUBTLE,
                pressed = isHudPressed(hudHintOrEnv),
            )
        }
        GameUiPrimitives.drawButtonFilled(
            shapes, hudSpeed,
            if (engine.fastForward) GameUiPalette.ACCENT_WARN else GameUiPalette.SURFACE_ELEVATED,
            if (engine.fastForward) null else GameUiPalette.BORDER_SUBTLE,
            pressed = isHudPressed(hudSpeed),
        )
        GameUiPrimitives.drawButtonFilled(
            shapes, hudPlayStop,
            if (isSim) GameUiPalette.ACCENT_DANGER else GameUiPalette.ACCENT_SUCCESS,
            null,
            pressed = isHudPressed(hudPlayStop),
        )
        GameUiPrimitives.drawButtonFilled(
            shapes, hudPause, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE,
            pressed = isHudPressed(hudPause),
        )

        // Stage 1/2 Hint banner
        if (!isSim && engine.hintStage >= 1 && puzzle != null) {
            val hb = chromeLayout.hintBannerRect
            GameUiPrimitives.drawRoundedRectFilled(shapes, hb.x, hb.y, hb.w, hb.h, 10f, GameUiPalette.SURFACE_HUD)
            GameUiPrimitives.drawButtonFilled(
                shapes, hintBannerStage2,
                if (engine.hintStage == 1) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.SURFACE_ELEVATED,
                if (engine.hintStage == 1) null else GameUiPalette.ACCENT_PRIMARY,
                pressed = engine.hintStage == 1 && isPressed(hintBannerStage2),
                disabled = engine.hintStage >= 2,
            )
            GameUiPrimitives.drawButtonFilled(
                shapes, hintBannerClose, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE,
                pressed = isPressed(hintBannerClose),
            )
        }

        // Wiring prompt backdrop pill (high-contrast over every workshop scene)
        val wiringLabel = if (!isSim && engine.editor.isWiringActive()) {
            when (engine.editor.pendingWireType) {
                ConnectorType.ROPE -> "TAP SOURCE, PULLEY, THEN TARGET"
                ConnectorType.FAN_BELT -> "TAP SOURCE, THEN TARGET SOCKET"
                ConnectorType.WIRE -> "TAP SWITCH / MOTOR / LAMP SOCKET"
                null -> null
            }
        } else {
            null
        }
        val wiringCy = if (!isSim && engine.hintStage >= 1 && puzzle != null) {
            chromeLayout.hintBannerRect.y - 22f
        } else {
            chromeLayout.wiringPromptCy
        }
        if (wiringLabel != null) {
            sprites.font.data.setScale(WorkshopTypography.PILL_LABEL)
            layout.setText(sprites.font, wiringLabel)
            val wpW = layout.width + WorkshopModalLayouts.WIRING_PILL_PAD_X
            val wpH = WorkshopModalLayouts.WIRING_PILL_H
            wiringPillRect.set(
                chromeLayout.wiringPromptCx - wpW * 0.5f,
                wiringCy - wpH * 0.5f,
                wpW,
                wpH,
            )
            GameUiPrimitives.drawRoundedRectFilled(
                shapes, wiringPillRect.x - 1.5f, wiringPillRect.y - 1.5f, wiringPillRect.w + 3f, wiringPillRect.h + 3f,
                8f, GameUiPalette.ACCENT_PRIMARY,
            )
            GameUiPrimitives.drawRoundedRectFilled(
                shapes, wiringPillRect.x, wiringPillRect.y, wiringPillRect.w, wiringPillRect.h,
                7f, GameUiPalette.TOOLTIP_BG,
            )
        }

        // Right Parts Dock (consistently anchored to right safe edge whether expanded or collapsed)
        if (!isSim) {
            if (dockCollapsed) {
                val dc = chromeLayout.dockCollapsedPanel
                GameUiPrimitives.drawRoundedRectFilled(
                    shapes,
                    dc.x, dc.y, dc.w, dc.h,
                    10f,
                    GameUiPalette.SURFACE_HUD,
                )
            } else {
                val dp = chromeLayout.dockPanel
                GameUiPrimitives.drawRoundedRectFilled(
                    shapes,
                    dp.x, dp.y, dp.w, dp.h,
                    12f,
                    GameUiPalette.SURFACE_HUD,
                )
                for (i in 0 until dockTileCount) {
                    if (i >= dockTiles.size) break
                    val pType = dockTileTypes[i] ?: continue
                    val rem = dockTileCounts[i]
                    val activeWire = pType.isConnectorTool && engine.editor.pendingWireType == pType.connectorToolType
                    val tileBg = when {
                        activeWire -> GameUiPalette.ACCENT_PRIMARY
                        rem > 0 -> GameUiPalette.SURFACE_ELEVATED
                        else -> GameUiPalette.SURFACE_DISABLED
                    }
                    GameUiPrimitives.drawButtonFilled(
                        shapes, dockTiles[i], tileBg,
                        if (activeWire) null else GameUiPalette.BORDER_SUBTLE,
                        pressed = rem > 0 && isPressed(dockTiles[i]),
                        disabled = rem <= 0 && !activeWire,
                    )
                }
                if (engine.isSandboxMode()) {
                    GameUiPrimitives.drawButtonFilled(
                        shapes, dockPrevPage, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE,
                        pressed = isPressed(dockPrevPage),
                    )
                    GameUiPrimitives.drawButtonFilled(
                        shapes, dockNextPage, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE,
                        pressed = isPressed(dockNextPage),
                    )
                }
            }
        }

        // Compact & Packed Contextual Selection Bar
        if (sel != null && !sel.locked) {
            GameUiPrimitives.drawRoundedRectFilled(
                shapes, selBarRect.x, selBarRect.y, selBarRect.w, selBarRect.h, 10f, GameUiPalette.SURFACE_HUD,
            )
            if (selHasRot) {
                GameUiPrimitives.drawButtonFilled(
                    shapes, selRotLeft, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE,
                    pressed = isPressed(selRotLeft),
                )
                GameUiPrimitives.drawButtonFilled(
                    shapes, selRotRight, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE,
                    pressed = isPressed(selRotRight),
                )
            }
            if (selHasFlip) {
                GameUiPrimitives.drawButtonFilled(
                    shapes, selFlip, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE,
                    pressed = isPressed(selFlip),
                )
            }
            GameUiPrimitives.drawButtonFilled(
                shapes, selNudgeL, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE,
                pressed = isPressed(selNudgeL),
            )
            GameUiPrimitives.drawButtonFilled(
                shapes, selNudgeU, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE,
                pressed = isPressed(selNudgeU),
            )
            GameUiPrimitives.drawButtonFilled(
                shapes, selNudgeD, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE,
                pressed = isPressed(selNudgeD),
            )
            GameUiPrimitives.drawButtonFilled(
                shapes, selNudgeR, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE,
                pressed = isPressed(selNudgeR),
            )
            if (selHasLink) {
                val wiring = engine.editor.isWiringActive()
                GameUiPrimitives.drawButtonFilled(
                    shapes, selLink,
                    if (wiring) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.SURFACE_ELEVATED,
                    if (wiring) null else GameUiPalette.ACCENT_PRIMARY,
                    pressed = isPressed(selLink),
                )
            }
            GameUiPrimitives.drawButtonFilled(
                shapes, selDelete, GameUiPalette.ACCENT_DANGER, null,
                pressed = isPressed(selDelete),
            )
        }

        // Crisp floating accessibility tooltip pill when an icon button is held
        if (tooltipLabel != null) {
            GameUiPrimitives.drawRoundedRectFilled(
                shapes, tooltipRect.x - 1.5f, tooltipRect.y - 1.5f, tooltipRect.w + 3f, tooltipRect.h + 3f,
                7f, GameUiPalette.ACCENT_PRIMARY,
            )
            GameUiPrimitives.drawRoundedRectFilled(
                shapes, tooltipRect.x, tooltipRect.y, tooltipRect.w, tooltipRect.h,
                6f, GameUiPalette.TOOLTIP_BG,
            )
        }
        shapes.end()

        // Icons & text pass
        batch.begin()
        val cy = topHudY + topHudH * 0.5f
        val leftLabel = puzzle?.hudLabel ?: SANDBOX_HUD_LABELS[engine.editor.gravity.ordinal]
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, leftLabel, chromeLayout.topHudLeftLabelX, cy, WorkshopTypography.PILL_LABEL, GameUiPalette.TEXT_PRIMARY)

        // Top HUD Icons (zero text on buttons)
        if (!isSim) {
            GameUiPrimitives.drawIconCentered(
                batch, sprites.icUndo, hudUndo, 26f,
                tint = if (canUndo) GameUiPalette.TEXT_PRIMARY else GameUiPalette.ICON_DISABLED,
                pressed = canUndo && isHudPressed(hudUndo),
            )
            GameUiPrimitives.drawIconCentered(
                batch, sprites.icRedo, hudRedo, 26f,
                tint = if (canRedo) GameUiPalette.TEXT_PRIMARY else GameUiPalette.ICON_DISABLED,
                pressed = canRedo && isHudPressed(hudRedo),
            )
            GameUiPrimitives.drawIconCentered(
                batch, sprites.icGrid, hudGrid, 26f,
                tint = if (engine.editor.snapGridEnabled) GameUiPalette.TEXT_ON_ACCENT else GameUiPalette.TEXT_PRIMARY,
                pressed = isHudPressed(hudGrid),
            )
        }
        if (isZoomed) {
            GameUiPrimitives.drawIconCentered(
                batch, sprites.icFit, hudFit, 26f,
                tint = GameUiPalette.ACCENT_PRIMARY,
                pressed = isHudPressed(hudFit),
            )
        }
        if (engine.isSandboxMode()) {
            GameUiPrimitives.drawIconCentered(
                batch, sprites.icSlots, hudSlots, 26f,
                tint = GameUiPalette.TEXT_PRIMARY,
                pressed = isHudPressed(hudSlots),
            )
            GameUiPrimitives.drawIconCentered(
                batch, sprites.icEnv, hudHintOrEnv, 26f,
                tint = GameUiPalette.ACCENT_WARN,
                pressed = isHudPressed(hudHintOrEnv),
            )
        } else if (!isSim) {
            GameUiPrimitives.drawIconCentered(
                batch, sprites.icHint, hudHintOrEnv, 26f,
                tint = if (engine.hintStage > 0) GameUiPalette.TEXT_ON_ACCENT else GameUiPalette.TEXT_PRIMARY,
                pressed = isHudPressed(hudHintOrEnv),
            )
        }
        GameUiPrimitives.drawIconCentered(
            batch, sprites.icSpeed, hudSpeed, 26f,
            tint = if (engine.fastForward) GameUiPalette.TEXT_ON_ACCENT else GameUiPalette.TEXT_SECONDARY,
            pressed = isHudPressed(hudSpeed),
        )
        GameUiPrimitives.drawIconCentered(
            batch,
            if (isSim) sprites.icStop else sprites.icPlay,
            hudPlayStop,
            if (isSim) 26f else 28f,
            tint = GameUiPalette.TEXT_ON_ACCENT,
            pressed = isHudPressed(hudPlayStop),
        )
        GameUiPrimitives.drawIconCentered(
            batch, sprites.icPause, hudPause, 24f,
            tint = GameUiPalette.TEXT_PRIMARY,
            pressed = isHudPressed(hudPause),
        )

        // Hint banner text + icon buttons
        if (!isSim && engine.hintStage >= 1 && puzzle != null) {
            val clue = if (engine.hintStage == 1) puzzle.hintStage1 else HINT_STAGE2_TEXT
            updateCachedHintLines(clue)
            val line2 = cachedHintLine2
            if (line2 == null) {
                GameUiPrimitives.drawLeftText(
                    batch, sprites.font, layout, cachedHintLine1,
                    chromeLayout.hintTextX, chromeLayout.hintSingleLineY,
                    WorkshopTypography.BODY_COMPACT, GameUiPalette.TEXT_PRIMARY,
                )
            } else {
                GameUiPrimitives.drawLeftText(
                    batch, sprites.font, layout, cachedHintLine1,
                    chromeLayout.hintTextX, chromeLayout.hintLine1Y,
                    WorkshopTypography.BODY_COMPACT, GameUiPalette.TEXT_PRIMARY,
                )
                GameUiPrimitives.drawLeftText(
                    batch, sprites.font, layout, line2,
                    chromeLayout.hintTextX, chromeLayout.hintLine2Y,
                    WorkshopTypography.BODY_COMPACT, GameUiPalette.TEXT_PRIMARY,
                )
            }
            GameUiPrimitives.drawIconCentered(
                batch,
                if (engine.hintStage == 1) sprites.icBlueprint else sprites.icCheck,
                hintBannerStage2,
                26f,
                tint = if (engine.hintStage == 1) GameUiPalette.TEXT_ON_ACCENT else GameUiPalette.ACCENT_PRIMARY,
                pressed = engine.hintStage == 1 && isPressed(hintBannerStage2),
                alpha = if (engine.hintStage == 1) 1f else 0.78f,
            )
            GameUiPrimitives.drawIconCentered(
                batch, sprites.icClose, hintBannerClose, 24f,
                tint = GameUiPalette.TEXT_PRIMARY,
                pressed = isPressed(hintBannerClose),
            )
        }

        // Wiring prompt banner
        if (wiringLabel != null) {
            GameUiPrimitives.drawCenteredText(
                batch, sprites.font, layout, wiringLabel,
                chromeLayout.wiringPromptCx, wiringCy,
                WorkshopTypography.PILL_LABEL, GameUiPalette.ACCENT_PRIMARY,
            )
        }

        // Parts Dock icons & badges
        if (!isSim && !dockCollapsed) {
            for (i in 0 until dockTileCount) {
                if (i >= dockTiles.size) break
                val pType = dockTileTypes[i] ?: continue
                val rem = dockTileCounts[i]
                val rect = dockTiles[i]
                val activeWire = pType.isConnectorTool && engine.editor.pendingWireType == pType.connectorToolType
                val tex = sprites.iconFor(pType)
                val maxIcon = WorkshopModalLayouts.DOCK_ICON_MAX
                val aspect = tex.width.toFloat() / tex.height.coerceAtLeast(1).toFloat()
                val dw = if (aspect >= 1f) maxIcon else maxIcon * aspect
                val dh = if (aspect >= 1f) maxIcon / aspect else maxIcon
                val pressShift = if (rem > 0 && isPressed(rect)) 1.5f else 0f
                batch.setColor(1f, 1f, 1f, if (rem > 0) 1f else 0.35f)
                batch.draw(tex, rect.x + (rect.w - dw) * 0.5f, rect.y + 22f + (36f - dh) * 0.5f - pressShift, dw, dh)
                batch.setColor(1f, 1f, 1f, 1f)
                val badge = if (engine.isSandboxMode()) pType.shortCode else countBadgeFor(rem)
                val badgeColor = when {
                    activeWire -> GameUiPalette.TEXT_ON_ACCENT
                    rem > 0 -> GameUiPalette.TEXT_PRIMARY
                    else -> GameUiPalette.TEXT_SECONDARY
                }
                GameUiPrimitives.drawCenteredText(
                    batch, sprites.font, layout, badge,
                    rect.centerX, rect.y + WorkshopModalLayouts.DOCK_BADGE_OFFSET_Y,
                    WorkshopTypography.DOCK_BADGE, badgeColor,
                )
            }
            if (engine.isSandboxMode()) {
                GameUiPrimitives.drawIconCentered(
                    batch, sprites.icArrowLeft, dockPrevPage, 24f,
                    tint = GameUiPalette.TEXT_PRIMARY, pressed = isPressed(dockPrevPage),
                )
                GameUiPrimitives.drawIconCentered(
                    batch, sprites.icArrowRight, dockNextPage, 24f,
                    tint = GameUiPalette.TEXT_PRIMARY, pressed = isPressed(dockNextPage),
                )
            }
        } else if (!isSim && dockCollapsed) {
            val dc = chromeLayout.dockCollapsedPanel
            GameUiPrimitives.drawIconAt(
                batch,
                sprites.icToolbox,
                dc.centerX,
                dc.centerY,
                28f,
                tint = GameUiPalette.ACCENT_PRIMARY,
            )
        }

        // Selection Bar 16-bit Icons
        if (sel != null && !sel.locked) {
            if (selHasRot) {
                GameUiPrimitives.drawIconCentered(
                    batch, sprites.icRotCcw, selRotLeft, 26f,
                    tint = GameUiPalette.TEXT_PRIMARY, pressed = isPressed(selRotLeft),
                )
                GameUiPrimitives.drawIconCentered(
                    batch, sprites.icRotCw, selRotRight, 26f,
                    tint = GameUiPalette.TEXT_PRIMARY, pressed = isPressed(selRotRight),
                )
            }
            if (selHasFlip) {
                GameUiPrimitives.drawIconCentered(
                    batch, sprites.icFlip, selFlip, 26f,
                    tint = GameUiPalette.TEXT_PRIMARY, pressed = isPressed(selFlip),
                )
            }
            GameUiPrimitives.drawIconCentered(
                batch, sprites.icArrowLeft, selNudgeL, 24f,
                tint = GameUiPalette.TEXT_PRIMARY, pressed = isPressed(selNudgeL),
            )
            GameUiPrimitives.drawIconCentered(
                batch, sprites.icArrowUp, selNudgeU, 24f,
                tint = GameUiPalette.TEXT_PRIMARY, pressed = isPressed(selNudgeU),
            )
            GameUiPrimitives.drawIconCentered(
                batch, sprites.icArrowDown, selNudgeD, 24f,
                tint = GameUiPalette.TEXT_PRIMARY, pressed = isPressed(selNudgeD),
            )
            GameUiPrimitives.drawIconCentered(
                batch, sprites.icArrowRight, selNudgeR, 24f,
                tint = GameUiPalette.TEXT_PRIMARY, pressed = isPressed(selNudgeR),
            )
            if (selHasLink) {
                val wiring = engine.editor.isWiringActive()
                GameUiPrimitives.drawIconCentered(
                    batch, sprites.icLink, selLink, 26f,
                    tint = if (wiring) GameUiPalette.TEXT_ON_ACCENT else GameUiPalette.ACCENT_PRIMARY,
                    pressed = isPressed(selLink),
                )
            }
            GameUiPrimitives.drawIconCentered(
                batch, sprites.icDelete, selDelete, 26f,
                tint = GameUiPalette.TEXT_ON_ACCENT, pressed = isPressed(selDelete),
            )
        }

        // Tooltip text
        if (tooltipLabel != null) {
            GameUiPrimitives.drawCenteredText(
                batch, sprites.font, layout, tooltipLabel,
                tooltipRect.centerX,
                tooltipRect.centerY,
                WorkshopTypography.PILL_LABEL, GameUiPalette.TEXT_PRIMARY,
            )
        }
        batch.end()
    }

    // --- Modal Layouts & Renderers ---

    private fun layoutTitleCard() {
        val spec = titleLayout
        modalCard.set(spec.card)
        titleCampaign.set(spec.campaignBtn)
        titleSandbox.set(spec.sandboxBtn)
        titleHowTo.set(spec.howToBtn)
        titleSettings.set(spec.settingsBtn)
        titleAbout.set(spec.aboutBtn)
    }

    private fun renderTitleScreen(batch: SpriteBatch, shapes: ShapeRenderer, progress: PersistedProgress) {
        layoutTitleCard()
        val spec = titleLayout
        GameUiPrimitives.drawModalBackdropAndCard(shapes, 0f, 0f, worldW, worldH, modalCard, GameUiPalette.ACCENT_WARN)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, titleCampaign, GameUiPalette.ACCENT_PRIMARY, null, pressed = isPressed(titleCampaign))
        GameUiPrimitives.drawButtonFilled(shapes, titleSandbox, GameUiPalette.ACCENT_SUCCESS, null, pressed = isPressed(titleSandbox))
        GameUiPrimitives.drawButtonFilled(shapes, titleHowTo, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, pressed = isPressed(titleHowTo))
        GameUiPrimitives.drawButtonFilled(shapes, titleSettings, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, pressed = isPressed(titleSettings))
        GameUiPrimitives.drawButtonFilled(shapes, titleAbout, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, pressed = isPressed(titleAbout))
        shapes.end()

        batch.begin()
        val cx = modalCard.centerX
        ensureStarLabelsCached(progress.totalStars)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "CONTRAPTION WORKS", cx, spec.titleY, WorkshopTypography.HERO_TITLE, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawCenteredText(
            batch, sprites.font, layout,
            cachedTitleStarsLabel,
            cx - 12f, spec.subtitleY, WorkshopTypography.SUBTITLE, GameUiPalette.TEXT_SECONDARY,
        )
        GameUiPrimitives.drawIconAt(
            batch, sprites.icStarFilled,
            cx - 12f + layout.width * 0.5f + 14f, spec.subtitleY,
            20f, GameUiPalette.ACCENT_WARN,
        )

        GameUiPrimitives.drawIconLeftOfText(
            batch, sprites.icPlay, sprites.font, layout, "CAMPAIGN (30)",
            titleCampaign, 26f, WorkshopTypography.PRIMARY_CTA, GameUiPalette.TEXT_ON_ACCENT,
            gap = 12f, centered = true, pressed = isPressed(titleCampaign),
        )
        GameUiPrimitives.drawIconLeftOfText(
            batch, sprites.icWrench, sprites.font, layout, "SANDBOX",
            titleSandbox, 26f, WorkshopTypography.PRIMARY_CTA, GameUiPalette.TEXT_ON_ACCENT,
            gap = 12f, centered = true, pressed = isPressed(titleSandbox),
        )
        GameUiPrimitives.drawIconCentered(batch, sprites.icHelp, titleHowTo, 28f, GameUiPalette.TEXT_PRIMARY, pressed = isPressed(titleHowTo))
        GameUiPrimitives.drawIconCentered(batch, sprites.icSettings, titleSettings, 28f, GameUiPalette.TEXT_PRIMARY, pressed = isPressed(titleSettings))
        GameUiPrimitives.drawIconCentered(batch, sprites.icInfo, titleAbout, 28f, GameUiPalette.TEXT_PRIMARY, pressed = isPressed(titleAbout))
        batch.end()
    }

    private fun layoutChapterSelect() {
        val spec = chapterLayout
        modalCard.set(spec.card)
        chapterBack.set(spec.backBtn)
        for (i in 0 until 5) {
            chapterTabs[i].set(spec.tabs[i])
        }
        for (i in 0 until 6) {
            puzzleCards[i].set(spec.puzzleCards[i])
        }
    }

    private fun renderChapterSelectScreen(batch: SpriteBatch, shapes: ShapeRenderer, progress: PersistedProgress) {
        layoutChapterSelect()
        val spec = chapterLayout
        GameUiPrimitives.drawModalBackdropAndCard(shapes, 0f, 0f, worldW, worldH, modalCard, GameUiPalette.ACCENT_PRIMARY)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(
            shapes, chapterBack, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE,
            pressed = isPressed(chapterBack),
        )
        for (i in 0 until 5) {
            val active = (i + 1) == selectedChapter
            GameUiPrimitives.drawButtonFilled(
                shapes, chapterTabs[i],
                if (active) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.SURFACE_ELEVATED,
                if (active) null else GameUiPalette.BORDER_SUBTLE,
                pressed = isPressed(chapterTabs[i]),
            )
        }
        val puzzles = PuzzleCatalog.puzzlesForChapter(selectedChapter)
        for (i in puzzles.indices) {
            val stars = progress.records[puzzles[i].id]?.stars ?: 0
            GameUiPrimitives.drawButtonFilled(
                shapes, puzzleCards[i],
                GameUiPalette.SURFACE_ELEVATED,
                if (stars > 0) GameUiPalette.ACCENT_SUCCESS else GameUiPalette.BORDER_SUBTLE,
                pressed = isPressed(puzzleCards[i]),
            )
        }
        shapes.end()

        batch.begin()
        ensureStarLabelsCached(progress.totalStars)
        GameUiPrimitives.drawIconCentered(
            batch, sprites.icBack, chapterBack, 26f,
            tint = GameUiPalette.TEXT_PRIMARY, pressed = isPressed(chapterBack),
        )
        GameUiPrimitives.drawCenteredText(
            batch, sprites.font, layout,
            cachedChapterStarsLabel,
            spec.headerCx, spec.headerY, WorkshopTypography.MODAL_TITLE_COMPACT, GameUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawIconAt(
            batch, sprites.icStarFilled,
            spec.headerCx + layout.width * 0.5f + 16f, spec.headerY,
            22f, GameUiPalette.ACCENT_WARN,
        )
        for (i in 0 until 5) {
            val active = (i + 1) == selectedChapter
            GameUiPrimitives.drawCenteredText(
                batch, sprites.font, layout, CHAPTER_TAB_LABELS[i],
                chapterTabs[i].centerX, chapterTabs[i].centerY, WorkshopTypography.ROW_LABEL,
                if (active) GameUiPalette.TEXT_ON_ACCENT else GameUiPalette.TEXT_PRIMARY,
            )
        }
        for (i in puzzles.indices) {
            val p = puzzles[i]
            val c = puzzleCards[i]
            val stars = progress.records[p.id]?.stars ?: 0
            GameUiPrimitives.drawLeftText(
                batch, sprites.font, layout, p.idAndTitle,
                c.x + spec.cardTextPadX, c.y + c.h - spec.cardTitleOffsetFromTop,
                WorkshopTypography.SUBTITLE, GameUiPalette.ACCENT_WARN,
            )
            GameUiPrimitives.drawLeftText(
                batch, sprites.font, layout, p.goalSummary,
                c.x + spec.cardTextPadX, c.y + spec.cardGoalOffsetY,
                WorkshopTypography.BODY_COMPACT, GameUiPalette.TEXT_SECONDARY,
            )
            // 3 crisp 16-bit star icons
            for (s in 0 until 3) {
                val earned = s < stars
                GameUiPrimitives.drawIconAt(
                    batch,
                    if (earned) sprites.icStarFilled else sprites.icStarEmpty,
                    c.x + 26f + s * 28f,
                    c.y + spec.cardStarYOffset,
                    22f,
                    tint = if (earned) GameUiPalette.ACCENT_WARN else GameUiPalette.TEXT_SECONDARY,
                    alpha = if (earned) 1f else 0.45f,
                )
            }
        }
        batch.end()
    }

    private fun layoutPauseModal() {
        val spec = if (engine.isSandboxMode()) pauseSandboxLayout else pauseCampaignLayout
        modalCard.set(spec.card)
        modalBtn1.set(spec.resumeBtn)
        modalBtn2.set(spec.resetBtn)
        modalBtn3.set(spec.settingsBtn)
        modalBtn4.set(spec.chaptersBtn)
        modalBtn5.set(spec.homeBtn)
    }

    private fun renderPauseModal(batch: SpriteBatch, shapes: ShapeRenderer) {
        layoutPauseModal()
        val spec = if (engine.isSandboxMode()) pauseSandboxLayout else pauseCampaignLayout
        GameUiPrimitives.drawModalBackdropAndCard(shapes, 0f, 0f, worldW, worldH, modalCard, GameUiPalette.ACCENT_PRIMARY)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, modalBtn1, GameUiPalette.ACCENT_PRIMARY, null, pressed = isPressed(modalBtn1))
        GameUiPrimitives.drawButtonFilled(shapes, modalBtn2, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, pressed = isPressed(modalBtn2))
        GameUiPrimitives.drawButtonFilled(shapes, modalBtn3, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, pressed = isPressed(modalBtn3))
        if (!engine.isSandboxMode()) {
            GameUiPrimitives.drawButtonFilled(shapes, modalBtn4, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, pressed = isPressed(modalBtn4))
        }
        GameUiPrimitives.drawButtonFilled(shapes, modalBtn5, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, pressed = isPressed(modalBtn5))
        shapes.end()

        batch.begin()
        val cx = modalCard.centerX
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "WORKSHOP PAUSED", cx, spec.titleY, WorkshopTypography.MODAL_TITLE, GameUiPalette.TEXT_PRIMARY)

        GameUiPrimitives.drawIconCentered(batch, sprites.icPlay, modalBtn1, 30f, GameUiPalette.TEXT_ON_ACCENT, pressed = isPressed(modalBtn1))
        GameUiPrimitives.drawIconCentered(
            batch,
            if (engine.isSimulatingOrSolved()) sprites.icStop else sprites.icReset,
            modalBtn2, 28f,
            tint = if (engine.isSimulatingOrSolved()) GameUiPalette.ACCENT_DANGER else GameUiPalette.TEXT_PRIMARY,
            pressed = isPressed(modalBtn2),
        )
        GameUiPrimitives.drawIconCentered(batch, sprites.icSettings, modalBtn3, 28f, GameUiPalette.TEXT_PRIMARY, pressed = isPressed(modalBtn3))
        if (!engine.isSandboxMode()) {
            GameUiPrimitives.drawIconCentered(batch, sprites.icChapters, modalBtn4, 28f, GameUiPalette.TEXT_PRIMARY, pressed = isPressed(modalBtn4))
        }
        GameUiPrimitives.drawIconCentered(batch, sprites.icHome, modalBtn5, 28f, GameUiPalette.TEXT_PRIMARY, pressed = isPressed(modalBtn5))
        batch.end()
    }

    private fun layoutSolvedModal() {
        val spec = solvedLayout
        modalCard.set(spec.card)
        modalBtn1.set(spec.nextBtn)
        modalBtn2.set(spec.replayBtn)
        modalBtn3.set(spec.editBtn)
    }

    private fun renderSolvedModal(batch: SpriteBatch, shapes: ShapeRenderer) {
        layoutSolvedModal()
        val spec = solvedLayout
        GameUiPrimitives.drawModalBackdropAndCard(shapes, 0f, 0f, worldW, worldH, modalCard, GameUiPalette.ACCENT_SUCCESS)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, modalBtn1, GameUiPalette.ACCENT_SUCCESS, null, pressed = isPressed(modalBtn1))
        GameUiPrimitives.drawButtonFilled(shapes, modalBtn2, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, pressed = isPressed(modalBtn2))
        GameUiPrimitives.drawButtonFilled(shapes, modalBtn3, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, pressed = isPressed(modalBtn3))
        shapes.end()

        batch.begin()
        val cx = modalCard.centerX
        val stars = engine.lastSolvedStars
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "CONTRAPTION SOLVED!", cx, spec.titleY, WorkshopTypography.MODAL_TITLE, GameUiPalette.ACCENT_SUCCESS)

        // 3 large crisp 34x34u star icons
        for (s in 0 until 3) {
            val earned = s < stars
            GameUiPrimitives.drawIconAt(
                batch,
                if (earned) sprites.icStarFilled else sprites.icStarEmpty,
                cx + (s - 1) * spec.starSpacing,
                spec.starY,
                34f,
                tint = if (earned) GameUiPalette.ACCENT_WARN else GameUiPalette.TEXT_SECONDARY,
                alpha = if (earned) 1f else 0.45f,
            )
        }

        ensureSolvedStatsCached(engine.simTimeSec, engine.lastSolvedPartsUsed)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, cachedSolvedStatsLabel, cx, spec.statsY, WorkshopTypography.SUBTITLE, GameUiPalette.TEXT_SECONDARY)

        val hasNext = engine.currentPuzzle?.let { PuzzleCatalog.nextPuzzle(it.id) != null } ?: false
        GameUiPrimitives.drawIconCentered(
            batch,
            if (hasNext) sprites.icNext else sprites.icChapters,
            modalBtn1, 30f, GameUiPalette.TEXT_ON_ACCENT, pressed = isPressed(modalBtn1),
        )
        GameUiPrimitives.drawIconCentered(batch, sprites.icReset, modalBtn2, 28f, GameUiPalette.TEXT_PRIMARY, pressed = isPressed(modalBtn2))
        GameUiPrimitives.drawIconCentered(batch, sprites.icWrench, modalBtn3, 28f, GameUiPalette.TEXT_PRIMARY, pressed = isPressed(modalBtn3))
        batch.end()
    }

    private fun layoutHowToSheet() {
        val spec = howToLayout
        modalCard.set(spec.card)
        sheetClose.set(spec.closeBtn)
    }

    private fun renderHowToSheet(batch: SpriteBatch, shapes: ShapeRenderer) {
        layoutHowToSheet()
        val spec = howToLayout
        GameUiPrimitives.drawModalBackdropAndCard(shapes, 0f, 0f, worldW, worldH, modalCard, GameUiPalette.ACCENT_PRIMARY)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        for (i in 0 until 3) {
            val sc = spec.stepCards[i]
            GameUiPrimitives.drawRoundedRectFilled(shapes, sc.x, sc.y, sc.w, sc.h, 12f, GameUiPalette.SURFACE_ELEVATED)
        }
        GameUiPrimitives.drawButtonFilled(shapes, sheetClose, GameUiPalette.ACCENT_PRIMARY, null, pressed = isPressed(sheetClose))
        shapes.end()

        batch.begin()
        val cx = modalCard.centerX
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "HOW TO TINKER", cx, spec.titleY, WorkshopTypography.MODAL_TITLE, GameUiPalette.ACCENT_PRIMARY)
        for (i in 0 until 3) {
            val x = spec.stepCards[i].centerX
            val iconTex = when (i) {
                0 -> sprites.icToolbox
                1 -> sprites.icLink
                else -> sprites.icPlay
            }
            GameUiPrimitives.drawIconAt(batch, iconTex, x, spec.iconY, 36f, GameUiPalette.ACCENT_PRIMARY)
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, HOW_TO_TITLES[i], x, spec.stepTitleY, WorkshopTypography.SUBTITLE, GameUiPalette.ACCENT_WARN)
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, HOW_TO_LINE1[i], x, spec.line1Y, WorkshopTypography.BODY_COMPACT, GameUiPalette.TEXT_PRIMARY)
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, HOW_TO_LINE2[i], x, spec.line2Y, WorkshopTypography.BODY_COMPACT, GameUiPalette.TEXT_SECONDARY)
        }
        GameUiPrimitives.drawIconCentered(batch, sprites.icCheck, sheetClose, 26f, GameUiPalette.TEXT_ON_ACCENT, pressed = isPressed(sheetClose))
        batch.end()
    }

    private fun layoutSettingsSheet() {
        val spec = settingsLayout
        modalCard.set(spec.card)
        sheetClose.set(spec.closeBtn)
        for (i in 0 until 8) {
            setRows[i].set(spec.rows[i])
        }
    }

    private fun renderSettingsSheet(batch: SpriteBatch, shapes: ShapeRenderer, s: PlayerSettings) {
        layoutSettingsSheet()
        val spec = settingsLayout
        val sysReduced = buildInfo.systemReducedMotionProvider()
        GameUiPrimitives.drawModalBackdropAndCard(shapes, 0f, 0f, worldW, worldH, modalCard, GameUiPalette.ACCENT_PRIMARY)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, sheetClose, GameUiPalette.ACCENT_PRIMARY, null, pressed = isPressed(sheetClose))
        for (i in 0 until 8) {
            val border = if (i == 7) GameUiPalette.ACCENT_DANGER else GameUiPalette.BORDER_SUBTLE
            val rowDisabled = i == 5 && sysReduced
            GameUiPrimitives.drawButtonFilled(
                shapes, setRows[i], GameUiPalette.SURFACE_ELEVATED, border,
                pressed = !rowDisabled && isPressed(setRows[i]),
            )
            // Cleanly sized status pill indicator on rows 0..5
            if (i <= 5) {
                spec.pillRectFor(i, settingsPillRect)
                val isOn = when (i) {
                    0 -> s.soundEnabled
                    1 -> s.musicEnabled
                    2 -> s.hapticsEnabled
                    3 -> s.assistMode == AssistMode.ASSISTED
                    4 -> s.snapGridDefault
                    else -> s.reducedMotion || sysReduced
                }
                GameUiPrimitives.drawRoundedRectFilled(
                    shapes,
                    settingsPillRect.x, settingsPillRect.y, settingsPillRect.w, settingsPillRect.h,
                    8f,
                    if (isOn) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.BG_CANVAS,
                )
            }
        }
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "WORKSHOP SETTINGS", spec.titleX, spec.titleY, WorkshopTypography.MODAL_TITLE, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawIconCentered(batch, sprites.icClose, sheetClose, 24f, GameUiPalette.TEXT_ON_ACCENT, pressed = isPressed(sheetClose))

        for (i in 0 until 8) {
            val r = setRows[i]
            val icon = when (i) {
                0 -> if (s.soundEnabled) sprites.icSoundOn else sprites.icSoundOff
                1 -> if (s.musicEnabled) sprites.icMusic else sprites.icMusicOff
                2 -> sprites.icHaptics
                3 -> sprites.icTrajectory
                4 -> sprites.icGrid
                5 -> sprites.icMotion
                6 -> sprites.icInfo
                else -> sprites.icDelete
            }
            val labelCol = if (i == 7) GameUiPalette.ACCENT_DANGER else GameUiPalette.TEXT_PRIMARY
            val rowPressed = !(i == 5 && sysReduced) && isPressed(r)
            GameUiPrimitives.drawIconLeftOfText(
                batch, icon, sprites.font, layout, SETTINGS_LABELS[i], r,
                iconSize = spec.rowIconSize, textScale = WorkshopTypography.ROW_LABEL, color = labelCol,
                gap = spec.rowIconGap, centered = false, leftPad = spec.rowLeftPad, pressed = rowPressed,
            )
            val cy = r.centerY - (if (rowPressed) 1.5f else 0f)
            if (i <= 5) {
                spec.pillRectFor(i, settingsPillRect)
                val isOn = when (i) {
                    0 -> s.soundEnabled
                    1 -> s.musicEnabled
                    2 -> s.hapticsEnabled
                    3 -> s.assistMode == AssistMode.ASSISTED
                    4 -> s.snapGridDefault
                    else -> s.reducedMotion || sysReduced
                }
                val valText = when (i) {
                    3 -> if (isOn) "ASSIST" else "CLASSIC"
                    5 -> when {
                        sysReduced -> "ON (SYS)"
                        s.reducedMotion -> "ON"
                        else -> "OFF"
                    }
                    else -> if (isOn) "ON" else "OFF"
                }
                val valCol = if (isOn) GameUiPalette.TEXT_ON_ACCENT else GameUiPalette.TEXT_SECONDARY
                GameUiPrimitives.drawCenteredText(
                    batch, sprites.font, layout, valText,
                    settingsPillRect.centerX, cy, WorkshopTypography.PILL_LABEL, valCol,
                )
            } else if (i == 6) {
                GameUiPrimitives.drawIconAt(batch, sprites.icArrowRight, r.right - 28f, cy, 22f, GameUiPalette.ACCENT_PRIMARY)
            } else {
                GameUiPrimitives.drawRightText(
                    batch, sprites.font, layout, "CLEAR",
                    r.right - spec.pillRightPad, cy, WorkshopTypography.ROW_LABEL, GameUiPalette.ACCENT_DANGER,
                )
            }
        }
        batch.end()
    }

    private fun layoutResetConfirm() {
        val spec = resetConfirmLayout
        modalCard.set(spec.card)
        modalBtn1.set(spec.cancelBtn)
        modalBtn2.set(spec.resetBtn)
    }

    private fun renderResetConfirmSheet(batch: SpriteBatch, shapes: ShapeRenderer) {
        layoutResetConfirm()
        val spec = resetConfirmLayout
        GameUiPrimitives.drawModalBackdropAndCard(shapes, 0f, 0f, worldW, worldH, modalCard, GameUiPalette.ACCENT_DANGER)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, modalBtn1, GameUiPalette.ACCENT_PRIMARY, null, pressed = isPressed(modalBtn1))
        GameUiPrimitives.drawButtonFilled(shapes, modalBtn2, GameUiPalette.ACCENT_DANGER, null, pressed = isPressed(modalBtn2))
        shapes.end()

        batch.begin()
        val cx = modalCard.centerX
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "RESET CAMPAIGN STARS?", cx, spec.titleY, WorkshopTypography.MODAL_TITLE_COMPACT, GameUiPalette.ACCENT_DANGER)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "Clears all puzzle star records.", cx, spec.bodyY, WorkshopTypography.PILL_LABEL, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawIconLeftOfText(
            batch, sprites.icClose, sprites.font, layout, "CANCEL", modalBtn1,
            iconSize = spec.btnIconSize, textScale = WorkshopTypography.ROW_LABEL, color = GameUiPalette.TEXT_ON_ACCENT,
            gap = spec.btnIconGap, centered = true, pressed = isPressed(modalBtn1),
        )
        GameUiPrimitives.drawIconLeftOfText(
            batch, sprites.icDelete, sprites.font, layout, "RESET", modalBtn2,
            iconSize = spec.btnIconSize, textScale = WorkshopTypography.ROW_LABEL, color = GameUiPalette.TEXT_ON_ACCENT,
            gap = spec.btnIconGap, centered = true, pressed = isPressed(modalBtn2),
        )
        batch.end()
    }

    private fun layoutAboutSheet() {
        val spec = aboutLayout
        modalCard.set(spec.card)
        sheetClose.set(spec.closeBtn)
        modalBtn1.set(spec.privacyBtn)
        modalBtn2.set(spec.rateBtn)
    }

    private fun renderAboutSheet(batch: SpriteBatch, shapes: ShapeRenderer) {
        layoutAboutSheet()
        val spec = aboutLayout
        GameUiPrimitives.drawModalBackdropAndCard(shapes, 0f, 0f, worldW, worldH, modalCard, GameUiPalette.ACCENT_WARN)

        val cx = modalCard.centerX
        val pill = spec.trustPill

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawRoundedRectFilled(shapes, pill.x, pill.y, pill.w, pill.h, 18f, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, sheetClose, GameUiPalette.ACCENT_PRIMARY, null, pressed = isPressed(sheetClose))
        GameUiPrimitives.drawButtonFilled(shapes, modalBtn1, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, pressed = isPressed(modalBtn1))
        GameUiPrimitives.drawButtonFilled(shapes, modalBtn2, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, pressed = isPressed(modalBtn2))
        shapes.end()

        batch.begin()
        val logo = sprites.happyPuppyLogo
        val lw = spec.logoSize
        val lh = lw * (logo.height.toFloat() / logo.width.toFloat())
        batch.draw(logo, cx - lw * 0.5f, spec.logoBottomY, lw, lh)

        GameUiPrimitives.drawIconCentered(batch, sprites.icClose, sheetClose, 24f, GameUiPalette.TEXT_ON_ACCENT, pressed = isPressed(sheetClose))
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "CONTRAPTION WORKS", cx, spec.appNameY, WorkshopTypography.ABOUT_APP_NAME, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, versionLabel, cx, spec.versionY, WorkshopTypography.SUBTITLE, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "Offline - Ad-free - No data collected", pill.centerX, pill.centerY, WorkshopTypography.PILL_LABEL, GameUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "Happy Puppy Apps", cx, spec.footerY, WorkshopTypography.PILL_LABEL, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "PRIVACY POLICY", modalBtn1.centerX, modalBtn1.centerY, WorkshopTypography.ROW_LABEL, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "RATE ON PLAY", modalBtn2.centerX, modalBtn2.centerY, WorkshopTypography.ROW_LABEL, GameUiPalette.TEXT_PRIMARY)
        batch.end()
    }

    private fun layoutSandboxEnvSheet() {
        val spec = sandboxEnvLayout
        modalCard.set(spec.card)
        sheetClose.set(spec.closeBtn)
        for (i in 0 until 4) envGravBtns[i].set(spec.gravBtns[i])
        for (i in 0 until 3) envAirBtns[i].set(spec.airBtns[i])
        for (i in 0 until 5) envBgBtns[i].set(spec.bgBtns[i])
        for (i in 0 until 3) envTemplateBtns[i].set(spec.templateBtns[i])
    }

    private fun renderSandboxEnvSheet(batch: SpriteBatch, shapes: ShapeRenderer) {
        layoutSandboxEnvSheet()
        val spec = sandboxEnvLayout
        GameUiPrimitives.drawModalBackdropAndCard(shapes, 0f, 0f, worldW, worldH, modalCard, GameUiPalette.ACCENT_WARN)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, sheetClose, GameUiPalette.ACCENT_PRIMARY, null, pressed = isPressed(sheetClose))
        for (i in GravityPreset.entries.indices) {
            val active = engine.editor.gravity == GravityPreset.entries[i]
            GameUiPrimitives.drawButtonFilled(
                shapes, envGravBtns[i],
                if (active) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.SURFACE_ELEVATED,
                if (active) null else GameUiPalette.BORDER_SUBTLE,
                pressed = isPressed(envGravBtns[i]),
            )
        }
        for (i in AirPressurePreset.entries.indices) {
            val active = engine.editor.airPressure == AirPressurePreset.entries[i]
            GameUiPrimitives.drawButtonFilled(
                shapes, envAirBtns[i],
                if (active) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.SURFACE_ELEVATED,
                if (active) null else GameUiPalette.BORDER_SUBTLE,
                pressed = isPressed(envAirBtns[i]),
            )
        }
        for (i in BackdropTheme.entries.indices) {
            val active = engine.editor.backdrop == BackdropTheme.entries[i]
            GameUiPrimitives.drawButtonFilled(
                shapes, envBgBtns[i],
                if (active) GameUiPalette.ACCENT_WARN else GameUiPalette.SURFACE_ELEVATED,
                if (active) null else GameUiPalette.BORDER_SUBTLE,
                pressed = isPressed(envBgBtns[i]),
            )
        }
        for (i in 0 until 3) {
            GameUiPrimitives.drawButtonFilled(
                shapes, envTemplateBtns[i], GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_SUCCESS,
                pressed = isPressed(envTemplateBtns[i]),
            )
        }
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "SANDBOX ENVIRONMENT", spec.titleX, spec.titleY, WorkshopTypography.MODAL_TITLE, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawIconCentered(batch, sprites.icClose, sheetClose, 24f, GameUiPalette.TEXT_ON_ACCENT, pressed = isPressed(sheetClose))

        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "GRAVITY", spec.titleX, spec.gravLabelY, WorkshopTypography.BUTTON_LABEL, GameUiPalette.TEXT_SECONDARY)
        for (i in GravityPreset.entries.indices) {
            val active = engine.editor.gravity == GravityPreset.entries[i]
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, GRAVITY_UPPER_LABELS[i], envGravBtns[i].centerX, envGravBtns[i].centerY, WorkshopTypography.BUTTON_LABEL, if (active) GameUiPalette.TEXT_ON_ACCENT else GameUiPalette.TEXT_PRIMARY)
        }
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "AIR PRESSURE", spec.titleX, spec.airLabelY, WorkshopTypography.BUTTON_LABEL, GameUiPalette.TEXT_SECONDARY)
        for (i in AirPressurePreset.entries.indices) {
            val active = engine.editor.airPressure == AirPressurePreset.entries[i]
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, AIR_UPPER_LABELS[i], envAirBtns[i].centerX, envAirBtns[i].centerY, WorkshopTypography.BUTTON_LABEL, if (active) GameUiPalette.TEXT_ON_ACCENT else GameUiPalette.TEXT_PRIMARY)
        }
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "WORKSHOP SCENE", spec.titleX, spec.bgLabelY, WorkshopTypography.BUTTON_LABEL, GameUiPalette.TEXT_SECONDARY)
        for (i in BackdropTheme.entries.indices) {
            val active = engine.editor.backdrop == BackdropTheme.entries[i]
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, BACKDROP_SHORT_LABELS[i], envBgBtns[i].centerX, envBgBtns[i].centerY, WorkshopTypography.BUTTON_LABEL, if (active) GameUiPalette.TEXT_ON_ACCENT else GameUiPalette.TEXT_PRIMARY)
        }
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "LOAD SAMPLE CONTRAPTION", spec.titleX, spec.templateLabelY, WorkshopTypography.BUTTON_LABEL, GameUiPalette.TEXT_SECONDARY)
        val tmpls = PuzzleCatalog.sandboxTemplates
        for (i in tmpls.indices) {
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, tmpls[i].first, envTemplateBtns[i].centerX, envTemplateBtns[i].centerY, WorkshopTypography.BODY_COMPACT, GameUiPalette.ACCENT_SUCCESS)
        }
        batch.end()
    }

    private fun layoutSandboxSlotsSheet() {
        val spec = sandboxSlotsLayout
        modalCard.set(spec.card)
        sheetClose.set(spec.closeBtn)
        for (i in 0 until 6) {
            slotLoadBtns[i].set(spec.loadBtns[i])
            slotSaveBtns[i].set(spec.saveBtns[i])
        }
    }

    private fun renderSandboxSlotsSheet(batch: SpriteBatch, shapes: ShapeRenderer, progress: PersistedProgress) {
        layoutSandboxSlotsSheet()
        val spec = sandboxSlotsLayout
        GameUiPrimitives.drawModalBackdropAndCard(shapes, 0f, 0f, worldW, worldH, modalCard, GameUiPalette.ACCENT_SUCCESS)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, sheetClose, GameUiPalette.ACCENT_PRIMARY, null, pressed = isPressed(sheetClose))
        for (i in 0 until 6) {
            val slot = progress.sandboxSlots[i]
            val ic = spec.infoCards[i]
            GameUiPrimitives.drawRoundedRectFilled(shapes, ic.x, ic.y, ic.w, ic.h, 8f, GameUiPalette.SURFACE_ELEVATED)
            GameUiPrimitives.drawButtonFilled(
                shapes, slotSaveBtns[i], GameUiPalette.ACCENT_WARN, null,
                pressed = isPressed(slotSaveBtns[i]),
            )
            GameUiPrimitives.drawButtonFilled(
                shapes, slotLoadBtns[i],
                if (slot.hasData) GameUiPalette.ACCENT_SUCCESS else GameUiPalette.SURFACE_DISABLED,
                if (slot.hasData) null else GameUiPalette.BORDER_SUBTLE,
                pressed = slot.hasData && isPressed(slotLoadBtns[i]),
                disabled = !slot.hasData,
            )
        }
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "SANDBOX SAVE SLOTS", spec.titleX, spec.titleY, WorkshopTypography.MODAL_TITLE, GameUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.drawIconCentered(batch, sprites.icClose, sheetClose, 24f, GameUiPalette.TEXT_ON_ACCENT, pressed = isPressed(sheetClose))
        for (i in 0 until 6) {
            val slot = progress.sandboxSlots[i]
            val cy = slotSaveBtns[i].centerY
            val partCount = if (slot.hasData) (slot.blueprint?.parts?.size ?: 0) else -1
            val slotName = if (slot.hasData) slot.name else null
            if (cachedSlotParts[i] != partCount || cachedSlotNames[i] != slotName) {
                cachedSlotParts[i] = partCount
                cachedSlotNames[i] = slotName
                cachedSlotLabels[i] = if (slot.hasData) "${slot.name} ($partCount parts)" else "Slot ${i + 1} (Empty)"
            }
            GameUiPrimitives.drawLeftText(batch, sprites.font, layout, cachedSlotLabels[i], spec.rowTextX, cy, WorkshopTypography.ROW_LABEL, GameUiPalette.TEXT_PRIMARY)
            GameUiPrimitives.drawIconCentered(
                batch, sprites.icSlots, slotSaveBtns[i], 26f,
                tint = GameUiPalette.TEXT_ON_ACCENT, pressed = isPressed(slotSaveBtns[i]),
            )
            GameUiPrimitives.drawIconCentered(
                batch, sprites.icLoad, slotLoadBtns[i], 26f,
                tint = if (slot.hasData) GameUiPalette.TEXT_ON_ACCENT else GameUiPalette.ICON_DISABLED,
                pressed = slot.hasData && isPressed(slotLoadBtns[i]),
            )
        }
        batch.end()
    }

    private fun countBadgeFor(rem: Int): String =
        if (rem in COUNT_BADGES.indices) COUNT_BADGES[rem] else "x$rem"

    private companion object {
        const val HINT_STAGE2_TEXT = "Blueprint Ghost active (max 1 Star). Place parts on cyan outlines."
        val COUNT_BADGES = Array(20) { "x$it" }
        val GRAVITY_UPPER_LABELS = GravityPreset.entries.map { it.label.uppercase() }.toTypedArray()
        val AIR_UPPER_LABELS = AirPressurePreset.entries.map { it.label.uppercase() }.toTypedArray()
        val SANDBOX_HUD_LABELS = GravityPreset.entries.map { "SANDBOX (${it.label})" }.toTypedArray()
        val CHAPTER_TAB_LABELS = arrayOf("CH 1", "CH 2", "CH 3", "CH 4", "CH 5")
        val BACKDROP_SHORT_LABELS = arrayOf("WOOD", "CLOCK", "ATTIC", "LAB", "LUNAR")
        val SETTINGS_LABELS = arrayOf(
            "SOUND FX",
            "MUSIC",
            "HAPTICS",
            "TRAJECTORY",
            "SNAP GRID",
            "REDUCED MOTION",
            "ABOUT",
            "RESET STARS",
        )
        val HOW_TO_TITLES = arrayOf("1. PLACE & NUDGE", "2. TAP TO CONNECT", "3. PULL PLAY LEVER")
        val HOW_TO_LINE1 = arrayOf("Drag parts from right bin.", "Tap Rope/Belt or Link icon.", "Tap Play to test physics.")
        val HOW_TO_LINE2 = arrayOf("+44u thumb offset & 4u pad.", "Tap Source, Pulley, then Goal.", "Stop resets cleanly at 0 ms.")
    }
}
