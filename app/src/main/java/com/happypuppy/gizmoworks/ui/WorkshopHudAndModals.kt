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
    private var animTime: Float = 0f

    // --- Pressed UI touch feedback (primitive fields, zero allocations) ---
    private var hasPressedUi: Boolean = false
    private var pressedUiX: Float = 0f
    private var pressedUiY: Float = 0f

    // --- Reusable HitRects (zero per-frame allocations) ---
    // Top HUD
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

    // Parts Dock
    private val dockPrevPage = HitRect()
    private val dockNextPage = HitRect()
    private val dockTiles = Array(12) { HitRect() }
    private val dockTileTypes = Array<PartType?>(12) { null }

    // Contextual Selection Bar (packed dynamically for selected part, >= 48x48u buttons, >= 8u gaps)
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

    // Reusable scratch geometry & tooltip state
    private val tooltipRect = HitRect()
    private val settingsPillRect = HitRect()
    private val tmpColor = Color()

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

    fun updateLayout(w: Float, h: Float) {
        worldW = w
        worldH = h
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
        val y = WorkshopConstants.TOP_HUD_Y + 2f
        val sz = WorkshopUiControls.TOP_HUD_BTN_SIZE
        val playW = WorkshopUiControls.TOP_HUD_PLAY_W
        val gap = WorkshopUiControls.TOP_HUD_GAP
        val rightEdge = worldW - WorkshopUiControls.TOP_HUD_RIGHT_MARGIN

        hudPause.set(rightEdge - sz, y, sz, sz)
        hudPlayStop.set(hudPause.x - gap - playW, y, playW, sz)
        hudSpeed.set(hudPlayStop.x - gap - sz, y, sz, sz)
        hudHintOrEnv.set(hudSpeed.x - gap - sz, y, sz, sz)
        hudSlots.set(hudHintOrEnv.x - gap - sz, y, sz, sz)
        val leftOfAction = if (engine.isSandboxMode()) hudSlots.x else hudHintOrEnv.x
        hudGrid.set(leftOfAction - gap - sz, y, sz, sz)
        hudRedo.set(hudGrid.x - gap - sz, y, sz, sz)
        hudUndo.set(hudRedo.x - gap - sz, y, sz, sz)
        hudFit.set(hudUndo.x - gap - sz, y, sz, sz)

        // Compact icon buttons inside the 712u Hint Banner (x=24..736)
        hintBannerClose.set(680f, 433f, 48f, 48f)
        hintBannerStage2.set(620f, 433f, 52f, 48f)
    }

    private fun layoutPartsDock() {
        val x0 = WorkshopConstants.DOCK_EXPANDED_X + 8f
        val tileW = 64f
        val tileH = 56f
        val gap = 8f
        val topY = WorkshopConstants.PLAYFIELD_TOP - tileH
        for (i in 0 until 12) {
            val col = i % 2
            val row = i / 2
            dockTiles[i].set(x0 + col * (tileW + gap), topY - row * (tileH + gap), tileW, tileH)
        }
        dockPrevPage.set(x0, 16f, 64f, 48f)
        dockNextPage.set(x0 + 72f, 16f, 64f, 48f)
    }

    private fun layoutSelectionBar(sel: PlacedPart?) {
        val y = 20f
        val sz = 48f
        val gap = 8f
        val pad = 6f
        var x = 20f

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

        selBarRect.set(20f - pad, y - pad, (x - 20f) + pad * 2f, sz + pad * 2f)
    }

    fun handleTopHudOrSelectionTap(ux: Float, uy: Float, onFitCamera: () -> Unit): Boolean {
        layoutTopHud()
        if (uy >= WorkshopConstants.TOP_HUD_Y) {
            if (hudPause.contains(ux, uy)) {
                onUiClick()
                hasPressedUi = false
                engine.pauseGame()
                return true
            }
            if (hudPlayStop.contains(ux, uy)) {
                engine.togglePlayStop()
                return true
            }
            if (hudSpeed.contains(ux, uy)) {
                onUiClick()
                engine.fastForward = !engine.fastForward
                return true
            }
            if (isZoomed && hudFit.contains(ux, uy)) {
                onUiClick()
                onFitCamera()
                return true
            }
            if (engine.isSandboxMode()) {
                if (hudHintOrEnv.contains(ux, uy)) {
                    onUiClick()
                    hasPressedUi = false
                    activeSheet = ActiveSheet.SANDBOX_ENV
                    return true
                }
                if (hudSlots.contains(ux, uy)) {
                    onUiClick()
                    hasPressedUi = false
                    activeSheet = ActiveSheet.SANDBOX_SLOTS
                    return true
                }
            } else if (!engine.isSimulatingOrSolved() && hudHintOrEnv.contains(ux, uy)) {
                onUiClick()
                engine.advanceHint()
                return true
            }
            if (!engine.isSimulatingOrSolved()) {
                if (hudGrid.contains(ux, uy)) {
                    onUiClick()
                    engine.editor.snapGridEnabled = !engine.editor.snapGridEnabled
                    return true
                }
                if (hudUndo.contains(ux, uy)) {
                    if (engine.editor.undo()) onUiClick()
                    return true
                }
                if (hudRedo.contains(ux, uy)) {
                    if (engine.editor.redo()) onUiClick()
                    return true
                }
            }
            return true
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
                if (engine.hintStage == 2) engine.advanceHint() else {
                    engine.advanceHint()
                    engine.advanceHint()
                }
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
        if (dockCollapsed || ux < WorkshopConstants.DOCK_EXPANDED_X) return null
        val entries = currentDockEntries()
        for (i in entries.indices) {
            if (i < dockTiles.size && dockTiles[i].contains(ux, uy)) {
                return entries[i].first
            }
        }
        return null
    }

    private fun currentDockEntries(): List<Pair<PartType, Int>> {
        val all = engine.editor.availableBinEntries()
        if (!engine.isSandboxMode()) return all.take(12)
        val perPage = 10
        val start = (sandboxBinPage * perPage).coerceIn(0, (all.size - 1).coerceAtLeast(0))
        return all.subList(start, (start + perPage).coerceAtMost(all.size))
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
                        onUiClick()
                        onSaveSettings(s.copy(reducedMotion = !s.reducedMotion))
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
        val bgAlpha = splash.backdropAlpha
        val fgAlpha = splash.contentAlpha
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        tmpColor.set(GameUiPalette.BG_CANVAS.r, GameUiPalette.BG_CANVAS.g, GameUiPalette.BG_CANVAS.b, bgAlpha)
        shapes.color = tmpColor
        shapes.rect(0f, 0f, worldW, worldH)
        if (fgAlpha > 0.02f) {
            val barW = 220f
            val barX = (worldW - barW) * 0.5f
            val barY = 92f
            tmpColor.set(GameUiPalette.BORDER_SUBTLE.r, GameUiPalette.BORDER_SUBTLE.g, GameUiPalette.BORDER_SUBTLE.b, fgAlpha)
            GameUiPrimitives.drawRoundedRectFilled(shapes, barX, barY, barW, 8f, 4f, tmpColor)
            tmpColor.set(GameUiPalette.ACCENT_PRIMARY.r, GameUiPalette.ACCENT_PRIMARY.g, GameUiPalette.ACCENT_PRIMARY.b, fgAlpha)
            GameUiPrimitives.drawRoundedRectFilled(shapes, barX, barY, barW * splash.progress, 8f, 4f, tmpColor)
        }
        shapes.end()

        if (fgAlpha > 0.02f) {
            batch.begin()
            batch.setColor(1f, 1f, 1f, fgAlpha)
            val logo = sprites.happyPuppyLogo
            val s = splash.contentScale
            val lw = 156f * s
            val lh = lw * (logo.height.toFloat() / logo.width.toFloat())
            batch.draw(logo, (worldW - lw) * 0.5f, worldH * 0.54f - lh * 0.3f, lw, lh)
            batch.setColor(1f, 1f, 1f, 1f)

            val cx = worldW * 0.5f
            tmpColor.set(GameUiPalette.TEXT_SECONDARY.r, GameUiPalette.TEXT_SECONDARY.g, GameUiPalette.TEXT_SECONDARY.b, fgAlpha)
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "HAPPY PUPPY APPS PRESENTS", cx, 212f, 0.38f, tmpColor)
            tmpColor.set(GameUiPalette.ACCENT_WARN.r, GameUiPalette.ACCENT_WARN.g, GameUiPalette.ACCENT_WARN.b, fgAlpha)
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "CONTRAPTION WORKS", cx, 166f, 0.72f, tmpColor)
            tmpColor.set(GameUiPalette.TEXT_SECONDARY.r, GameUiPalette.TEXT_SECONDARY.g, GameUiPalette.TEXT_SECONDARY.b, fgAlpha * 0.85f)
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "TAP TO SKIP", cx, 64f, 0.34f, tmpColor)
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
            !isSim && isPressed(hudUndo) -> { anchor = hudUndo; label = WorkshopUiControls.UNDO.contentDescription }
            !isSim && isPressed(hudRedo) -> { anchor = hudRedo; label = WorkshopUiControls.REDO.contentDescription }
            !isSim && isPressed(hudGrid) -> { anchor = hudGrid; label = WorkshopUiControls.GRID.contentDescription }
            isZoomed && isPressed(hudFit) -> { anchor = hudFit; label = WorkshopUiControls.FIT.contentDescription }
            engine.isSandboxMode() && isPressed(hudSlots) -> { anchor = hudSlots; label = WorkshopUiControls.SLOTS.contentDescription }
            engine.isSandboxMode() && isPressed(hudHintOrEnv) -> { anchor = hudHintOrEnv; label = WorkshopUiControls.ENV.contentDescription }
            !engine.isSandboxMode() && !isSim && isPressed(hudHintOrEnv) -> { anchor = hudHintOrEnv; label = WorkshopUiControls.HINT.contentDescription }
            isPressed(hudSpeed) -> { anchor = hudSpeed; label = WorkshopUiControls.SPEED.contentDescription }
            isPressed(hudPlayStop) -> {
                anchor = hudPlayStop
                label = if (isSim) WorkshopUiControls.STOP_SIM.contentDescription else WorkshopUiControls.PLAY_STOP.contentDescription
            }
            isPressed(hudPause) -> { anchor = hudPause; label = WorkshopUiControls.PAUSE.contentDescription }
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

        sprites.font.data.setScale(0.28f)
        layout.setText(sprites.font, label)
        val pillW = (layout.width + 20f).coerceAtLeast(72f)
        val pillH = 26f
        val cx = anchor.x + anchor.w * 0.5f
        val px = (cx - pillW * 0.5f).coerceIn(12f, worldW - pillW - 12f)
        val py = if (above) anchor.y + anchor.h + 12f else anchor.y - pillH - 8f
        tooltipRect.set(px, py, pillW, pillH)
        return label
    }

    private fun renderWorkshopHud(batch: SpriteBatch, shapes: ShapeRenderer) {
        val isSim = engine.isSimulatingOrSolved()
        val puzzle = engine.currentPuzzle
        val sel = if (!isSim) engine.editor.selectedPart() else null
        layoutSelectionBar(sel)

        val tooltipLabel = resolveWorkshopTooltip(isSim, sel)
        val canUndo = engine.editor.canUndo()
        val canRedo = engine.editor.canRedo()

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        // Top HUD Bar
        shapes.color = GameUiPalette.SURFACE_HUD
        shapes.rect(0f, WorkshopConstants.TOP_HUD_Y, worldW, WorkshopConstants.TOP_HUD_H)
        shapes.color = GameUiPalette.BORDER_SUBTLE
        shapes.rect(0f, WorkshopConstants.TOP_HUD_Y, worldW, 2f)

        // Top HUD 16-bit icon buttons
        if (!isSim) {
            GameUiPrimitives.drawButtonFilled(
                shapes, hudUndo, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE,
                pressed = canUndo && isPressed(hudUndo), disabled = !canUndo,
            )
            GameUiPrimitives.drawButtonFilled(
                shapes, hudRedo, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE,
                pressed = canRedo && isPressed(hudRedo), disabled = !canRedo,
            )
            GameUiPrimitives.drawButtonFilled(
                shapes, hudGrid,
                if (engine.editor.snapGridEnabled) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.SURFACE_ELEVATED,
                if (engine.editor.snapGridEnabled) null else GameUiPalette.BORDER_SUBTLE,
                pressed = isPressed(hudGrid),
            )
        }
        if (isZoomed) {
            GameUiPrimitives.drawButtonFilled(
                shapes, hudFit, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_PRIMARY,
                pressed = isPressed(hudFit),
            )
        }
        if (engine.isSandboxMode()) {
            GameUiPrimitives.drawButtonFilled(
                shapes, hudSlots, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE,
                pressed = isPressed(hudSlots),
            )
            GameUiPrimitives.drawButtonFilled(
                shapes, hudHintOrEnv, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_WARN,
                pressed = isPressed(hudHintOrEnv),
            )
        } else if (!isSim) {
            GameUiPrimitives.drawButtonFilled(
                shapes, hudHintOrEnv,
                if (engine.hintStage > 0) GameUiPalette.ACCENT_WARN else GameUiPalette.SURFACE_ELEVATED,
                if (engine.hintStage > 0) null else GameUiPalette.BORDER_SUBTLE,
                pressed = isPressed(hudHintOrEnv),
            )
        }
        GameUiPrimitives.drawButtonFilled(
            shapes, hudSpeed,
            if (engine.fastForward) GameUiPalette.ACCENT_WARN else GameUiPalette.SURFACE_ELEVATED,
            if (engine.fastForward) null else GameUiPalette.BORDER_SUBTLE,
            pressed = isPressed(hudSpeed),
        )
        GameUiPrimitives.drawButtonFilled(
            shapes, hudPlayStop,
            if (isSim) GameUiPalette.ACCENT_DANGER else GameUiPalette.ACCENT_SUCCESS,
            null,
            pressed = isPressed(hudPlayStop),
        )
        GameUiPrimitives.drawButtonFilled(
            shapes, hudPause, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE,
            pressed = isPressed(hudPause),
        )

        // Stage 1/2 Hint banner
        if (!isSim && engine.hintStage >= 1 && puzzle != null) {
            GameUiPrimitives.drawRoundedRectFilled(shapes, 24f, 430f, 712f, 54f, 10f, GameUiPalette.SURFACE_HUD)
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

        // Right Parts Dock
        if (!isSim) {
            if (dockCollapsed) {
                GameUiPrimitives.drawRoundedRectFilled(
                    shapes,
                    worldW - WorkshopConstants.DOCK_COLLAPSED_W,
                    WorkshopConstants.PLAYFIELD_BOTTOM,
                    WorkshopConstants.DOCK_COLLAPSED_W,
                    WorkshopConstants.PLAYFIELD_H,
                    10f,
                    GameUiPalette.SURFACE_HUD,
                )
            } else {
                GameUiPrimitives.drawRoundedRectFilled(
                    shapes,
                    WorkshopConstants.DOCK_EXPANDED_X,
                    WorkshopConstants.PLAYFIELD_BOTTOM,
                    WorkshopConstants.DOCK_EXPANDED_W,
                    WorkshopConstants.PLAYFIELD_H,
                    12f,
                    GameUiPalette.SURFACE_HUD,
                )
                val entries = currentDockEntries()
                for (i in entries.indices) {
                    if (i >= dockTiles.size) break
                    val (pType, rem) = entries[i]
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
        val cy = WorkshopConstants.TOP_HUD_Y + 26f
        val leftLabel = if (puzzle != null) "${puzzle.id} ${puzzle.goalSummary}" else "SANDBOX (${engine.editor.gravity.label})"
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, leftLabel, 14f, cy, 0.35f, GameUiPalette.TEXT_PRIMARY)

        // Top HUD Icons (zero text on buttons)
        if (!isSim) {
            GameUiPrimitives.drawIconCentered(
                batch, sprites.icUndo, hudUndo, 26f,
                tint = if (canUndo) GameUiPalette.TEXT_PRIMARY else GameUiPalette.ICON_DISABLED,
                pressed = canUndo && isPressed(hudUndo),
            )
            GameUiPrimitives.drawIconCentered(
                batch, sprites.icRedo, hudRedo, 26f,
                tint = if (canRedo) GameUiPalette.TEXT_PRIMARY else GameUiPalette.ICON_DISABLED,
                pressed = canRedo && isPressed(hudRedo),
            )
            GameUiPrimitives.drawIconCentered(
                batch, sprites.icGrid, hudGrid, 26f,
                tint = if (engine.editor.snapGridEnabled) GameUiPalette.TEXT_ON_ACCENT else GameUiPalette.TEXT_PRIMARY,
                pressed = isPressed(hudGrid),
            )
        }
        if (isZoomed) {
            GameUiPrimitives.drawIconCentered(
                batch, sprites.icFit, hudFit, 26f,
                tint = GameUiPalette.ACCENT_PRIMARY,
                pressed = isPressed(hudFit),
            )
        }
        if (engine.isSandboxMode()) {
            GameUiPrimitives.drawIconCentered(
                batch, sprites.icSlots, hudSlots, 26f,
                tint = GameUiPalette.TEXT_PRIMARY,
                pressed = isPressed(hudSlots),
            )
            GameUiPrimitives.drawIconCentered(
                batch, sprites.icEnv, hudHintOrEnv, 26f,
                tint = GameUiPalette.ACCENT_WARN,
                pressed = isPressed(hudHintOrEnv),
            )
        } else if (!isSim) {
            GameUiPrimitives.drawIconCentered(
                batch, sprites.icHint, hudHintOrEnv, 26f,
                tint = if (engine.hintStage > 0) GameUiPalette.TEXT_ON_ACCENT else GameUiPalette.TEXT_PRIMARY,
                pressed = isPressed(hudHintOrEnv),
            )
        }
        GameUiPrimitives.drawIconCentered(
            batch, sprites.icSpeed, hudSpeed, 26f,
            tint = if (engine.fastForward) GameUiPalette.TEXT_ON_ACCENT else GameUiPalette.TEXT_SECONDARY,
            pressed = isPressed(hudSpeed),
        )
        GameUiPrimitives.drawIconCentered(
            batch,
            if (isSim) sprites.icStop else sprites.icPlay,
            hudPlayStop,
            if (isSim) 26f else 28f,
            tint = GameUiPalette.TEXT_ON_ACCENT,
            pressed = isPressed(hudPlayStop),
        )
        GameUiPrimitives.drawIconCentered(
            batch, sprites.icPause, hudPause, 24f,
            tint = GameUiPalette.TEXT_PRIMARY,
            pressed = isPressed(hudPause),
        )

        // Hint banner text + icon buttons
        if (!isSim && engine.hintStage >= 1 && puzzle != null) {
            val clue = if (engine.hintStage == 1) puzzle.hintStage1 else "Blueprint Ghost active (max 1 Star). Place parts on cyan outlines."
            GameUiPrimitives.drawLeftText(batch, sprites.font, layout, clue.take(72), 34f, 457f, 0.28f, GameUiPalette.TEXT_PRIMARY)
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
        if (!isSim && engine.editor.isWiringActive()) {
            val wLabel = when (engine.editor.pendingWireType) {
                ConnectorType.ROPE -> "TAP SOURCE -> PULLEY -> TARGET SOCKET"
                ConnectorType.FAN_BELT -> "TAP SOURCE -> TARGET BELT SOCKET"
                ConnectorType.WIRE -> "TAP SWITCH / MOTOR / LAMP SOCKET"
                null -> ""
            }
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, wLabel, 402f, 466f, 0.30f, GameUiPalette.ACCENT_PRIMARY)
        }

        // Parts Dock icons & badges
        if (!isSim && !dockCollapsed) {
            val entries = currentDockEntries()
            for (i in entries.indices) {
                if (i >= dockTiles.size) break
                val (pType, rem) = entries[i]
                val rect = dockTiles[i]
                val tex = sprites.iconFor(pType)
                val maxIcon = 34f
                val aspect = tex.width.toFloat() / tex.height.coerceAtLeast(1).toFloat()
                val dw = if (aspect >= 1f) maxIcon else maxIcon * aspect
                val dh = if (aspect >= 1f) maxIcon / aspect else maxIcon
                val pressShift = if (rem > 0 && isPressed(rect)) 1.5f else 0f
                batch.setColor(1f, 1f, 1f, if (rem > 0) 1f else 0.35f)
                batch.draw(tex, rect.x + (rect.w - dw) * 0.5f, rect.y + 18f + (34f - dh) * 0.5f - pressShift, dw, dh)
                batch.setColor(1f, 1f, 1f, 1f)
                val badge = if (engine.isSandboxMode()) pType.shortCode else "x$rem"
                val badgeColor = if (rem > 0) GameUiPalette.TEXT_PRIMARY else GameUiPalette.TEXT_SECONDARY
                GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, badge, rect.x + rect.w * 0.5f, rect.y + 9f, 0.24f, badgeColor)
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
            GameUiPrimitives.drawIconAt(
                batch,
                sprites.icToolbox,
                worldW - WorkshopConstants.DOCK_COLLAPSED_W * 0.5f,
                WorkshopConstants.PLAYFIELD_BOTTOM + WorkshopConstants.PLAYFIELD_H * 0.5f,
                24f,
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
                tooltipRect.x + tooltipRect.w * 0.5f,
                tooltipRect.y + tooltipRect.h * 0.5f,
                0.28f, GameUiPalette.TEXT_PRIMARY,
            )
        }
        batch.end()
    }

    // --- Modal Layouts & Renderers ---

    private fun layoutTitleCard() {
        val cw = 520f
        val ch = 396f
        val cx = (worldW - cw) * 0.5f
        val cy = (worldH - ch) * 0.5f
        modalCard.set(cx, cy, cw, ch)
        val bw = 420f
        val bx = cx + (cw - bw) * 0.5f
        titleCampaign.set(bx, cy + 206f, bw, 56f)
        titleSandbox.set(bx, cy + 136f, bw, 52f)

        // Centered row of 3 icon-only utility buttons (84x52u, 24u gaps)
        val utilW = 84f
        val utilH = 52f
        val utilGap = 24f
        val rowW = utilW * 3f + utilGap * 2f
        val rowX = cx + (cw - rowW) * 0.5f
        val rowY = cy + 44f
        titleHowTo.set(rowX, rowY, utilW, utilH)
        titleSettings.set(rowX + utilW + utilGap, rowY, utilW, utilH)
        titleAbout.set(rowX + (utilW + utilGap) * 2f, rowY, utilW, utilH)
    }

    private fun renderTitleScreen(batch: SpriteBatch, shapes: ShapeRenderer, progress: PersistedProgress) {
        layoutTitleCard()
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
        val cx = modalCard.x + modalCard.w * 0.5f
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "CONTRAPTION WORKS", cx, modalCard.y + 346f, 0.72f, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawCenteredText(
            batch, sprites.font, layout,
            "16-BIT CONTRAPTION WORKSHOP  |  ${progress.totalStars} / 90",
            cx - 12f, modalCard.y + 296f, 0.34f, GameUiPalette.TEXT_SECONDARY,
        )
        GameUiPrimitives.drawIconAt(
            batch, sprites.icStarFilled,
            cx - 12f + layout.width * 0.5f + 13f, modalCard.y + 296f,
            18f, GameUiPalette.ACCENT_WARN,
        )

        GameUiPrimitives.drawIconLeftOfText(
            batch, sprites.icPlay, sprites.font, layout, "CAMPAIGN (30)",
            titleCampaign, 24f, 0.44f, GameUiPalette.TEXT_ON_ACCENT,
            gap = 12f, centered = true, pressed = isPressed(titleCampaign),
        )
        GameUiPrimitives.drawIconLeftOfText(
            batch, sprites.icWrench, sprites.font, layout, "SANDBOX",
            titleSandbox, 24f, 0.42f, GameUiPalette.TEXT_ON_ACCENT,
            gap = 12f, centered = true, pressed = isPressed(titleSandbox),
        )
        GameUiPrimitives.drawIconCentered(batch, sprites.icHelp, titleHowTo, 28f, GameUiPalette.TEXT_PRIMARY, pressed = isPressed(titleHowTo))
        GameUiPrimitives.drawIconCentered(batch, sprites.icSettings, titleSettings, 28f, GameUiPalette.TEXT_PRIMARY, pressed = isPressed(titleSettings))
        GameUiPrimitives.drawIconCentered(batch, sprites.icInfo, titleAbout, 28f, GameUiPalette.TEXT_PRIMARY, pressed = isPressed(titleAbout))
        batch.end()
    }

    private fun layoutChapterSelect() {
        val cw = 840f
        val ch = 468f
        val cx = (worldW - cw) * 0.5f
        val cy = (worldH - ch) * 0.5f
        modalCard.set(cx, cy, cw, ch)
        chapterBack.set(cx + 20f, cy + ch - 64f, 56f, 48f)

        val tabW = 148f
        val tabGap = 10f
        val tabX0 = cx + 28f
        val tabY = cy + ch - 126f
        for (i in 0 until 5) {
            chapterTabs[i].set(tabX0 + i * (tabW + tabGap), tabY, tabW, 48f)
        }

        val cardW = 248f
        val cardH = 124f
        val gap = 18f
        val gridX0 = cx + 30f
        val gridY0 = cy + 168f
        for (i in 0 until 6) {
            val col = i % 3
            val row = i / 3
            puzzleCards[i].set(gridX0 + col * (cardW + gap), gridY0 - row * (cardH + gap), cardW, cardH)
        }
    }

    private fun renderChapterSelectScreen(batch: SpriteBatch, shapes: ShapeRenderer, progress: PersistedProgress) {
        layoutChapterSelect()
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
        GameUiPrimitives.drawIconCentered(
            batch, sprites.icBack, chapterBack, 26f,
            tint = GameUiPalette.TEXT_PRIMARY, pressed = isPressed(chapterBack),
        )
        val headerCx = modalCard.x + modalCard.w * 0.5f + 10f
        GameUiPrimitives.drawCenteredText(
            batch, sprites.font, layout,
            "CAMPAIGN CHAPTERS  |  ${progress.totalStars} / 90",
            headerCx, modalCard.y + modalCard.h - 40f, 0.44f, GameUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawIconAt(
            batch, sprites.icStarFilled,
            headerCx + layout.width * 0.5f + 14f, modalCard.y + modalCard.h - 40f,
            20f, GameUiPalette.ACCENT_WARN,
        )
        for (i in 0 until 5) {
            val active = (i + 1) == selectedChapter
            GameUiPrimitives.drawCenteredText(
                batch, sprites.font, layout, CHAPTER_TAB_LABELS[i],
                chapterTabs[i].x + 74f, chapterTabs[i].y + 24f, 0.34f,
                if (active) GameUiPalette.TEXT_ON_ACCENT else GameUiPalette.TEXT_PRIMARY,
            )
        }
        for (i in puzzles.indices) {
            val p = puzzles[i]
            val c = puzzleCards[i]
            val stars = progress.records[p.id]?.stars ?: 0
            GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "${p.id} ${p.title}".take(20), c.x + 14f, c.y + c.h - 24f, 0.32f, GameUiPalette.ACCENT_WARN)
            GameUiPrimitives.drawLeftText(batch, sprites.font, layout, p.goalSummary.take(24), c.x + 14f, c.y + 62f, 0.27f, GameUiPalette.TEXT_SECONDARY)
            // 3 crisp 16-bit star icons
            for (s in 0 until 3) {
                val earned = s < stars
                GameUiPrimitives.drawIconAt(
                    batch,
                    if (earned) sprites.icStarFilled else sprites.icStarEmpty,
                    c.x + 26f + s * 28f,
                    c.y + 26f,
                    22f,
                    tint = if (earned) GameUiPalette.ACCENT_WARN else GameUiPalette.TEXT_SECONDARY,
                    alpha = if (earned) 1f else 0.45f,
                )
            }
        }
        batch.end()
    }

    private fun layoutPauseModal() {
        val cw = 420f
        val ch = 280f
        val cx = (worldW - cw) * 0.5f
        val cy = (worldH - ch) * 0.5f
        modalCard.set(cx, cy, cw, ch)

        // Primary centered Play/Resume icon button
        modalBtn1.set(cx + (cw - 240f) * 0.5f, cy + 136f, 240f, 56f)

        // Secondary horizontal icon row (56x56u each, 14u gaps)
        val sz = 56f
        val gap = 14f
        val rowY = cy + 44f
        if (engine.isSandboxMode()) {
            val rowW = sz * 3f + gap * 2f
            val sx = cx + (cw - rowW) * 0.5f
            modalBtn2.set(sx, rowY, sz, sz)
            modalBtn3.set(sx + sz + gap, rowY, sz, sz)
            modalBtn4.set(0f, 0f, 0f, 0f)
            modalBtn5.set(sx + (sz + gap) * 2f, rowY, sz, sz)
        } else {
            val rowW = sz * 4f + gap * 3f
            val sx = cx + (cw - rowW) * 0.5f
            modalBtn2.set(sx, rowY, sz, sz)
            modalBtn3.set(sx + sz + gap, rowY, sz, sz)
            modalBtn4.set(sx + (sz + gap) * 2f, rowY, sz, sz)
            modalBtn5.set(sx + (sz + gap) * 3f, rowY, sz, sz)
        }
    }

    private fun renderPauseModal(batch: SpriteBatch, shapes: ShapeRenderer) {
        layoutPauseModal()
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
        val cx = modalCard.x + modalCard.w * 0.5f
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "WORKSHOP PAUSED", cx, modalCard.y + 236f, 0.50f, GameUiPalette.TEXT_PRIMARY)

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
        val cw = 420f
        val ch = 324f
        val cx = (worldW - cw) * 0.5f
        val cy = (worldH - ch) * 0.5f
        modalCard.set(cx, cy, cw, ch)

        modalBtn1.set(cx + (cw - 240f) * 0.5f, cy + 108f, 240f, 56f)
        val secW = 108f
        val secH = 52f
        val secGap = 20f
        val secRowW = secW * 2f + secGap
        val sx = cx + (cw - secRowW) * 0.5f
        modalBtn2.set(sx, cy + 36f, secW, secH)
        modalBtn3.set(sx + secW + secGap, cy + 36f, secW, secH)
    }

    private fun renderSolvedModal(batch: SpriteBatch, shapes: ShapeRenderer) {
        layoutSolvedModal()
        GameUiPrimitives.drawModalBackdropAndCard(shapes, 0f, 0f, worldW, worldH, modalCard, GameUiPalette.ACCENT_SUCCESS)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, modalBtn1, GameUiPalette.ACCENT_SUCCESS, null, pressed = isPressed(modalBtn1))
        GameUiPrimitives.drawButtonFilled(shapes, modalBtn2, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, pressed = isPressed(modalBtn2))
        GameUiPrimitives.drawButtonFilled(shapes, modalBtn3, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, pressed = isPressed(modalBtn3))
        shapes.end()

        batch.begin()
        val cx = modalCard.x + modalCard.w * 0.5f
        val stars = engine.lastSolvedStars
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "CONTRAPTION SOLVED!", cx, modalCard.y + 282f, 0.48f, GameUiPalette.ACCENT_SUCCESS)

        // 3 large crisp 32x32u star icons
        val starSpacing = 46f
        val starY = modalCard.y + 234f
        for (s in 0 until 3) {
            val earned = s < stars
            GameUiPrimitives.drawIconAt(
                batch,
                if (earned) sprites.icStarFilled else sprites.icStarEmpty,
                cx + (s - 1) * starSpacing,
                starY,
                32f,
                tint = if (earned) GameUiPalette.ACCENT_WARN else GameUiPalette.TEXT_SECONDARY,
                alpha = if (earned) 1f else 0.45f,
            )
        }

        val timeText = String.format(java.util.Locale.US, "TIME: %.1fS  |  PARTS: %d", engine.simTimeSec, engine.lastSolvedPartsUsed)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, timeText, cx, modalCard.y + 190f, 0.34f, GameUiPalette.TEXT_SECONDARY)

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
        val cw = 760f
        val ch = 400f
        val cx = (worldW - cw) * 0.5f
        val cy = (worldH - ch) * 0.5f
        modalCard.set(cx, cy, cw, ch)
        sheetClose.set(cx + cw - 72f, cy + ch - 64f, 52f, 48f)
    }

    private fun renderHowToSheet(batch: SpriteBatch, shapes: ShapeRenderer) {
        layoutHowToSheet()
        GameUiPrimitives.drawModalBackdropAndCard(shapes, 0f, 0f, worldW, worldH, modalCard, GameUiPalette.ACCENT_PRIMARY)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        for (i in 0 until 3) {
            GameUiPrimitives.drawRoundedRectFilled(shapes, modalCard.x + 24f + i * 242f, modalCard.y + 42f, 226f, 260f, 12f, GameUiPalette.SURFACE_ELEVATED)
        }
        GameUiPrimitives.drawButtonFilled(shapes, sheetClose, GameUiPalette.ACCENT_PRIMARY, null, pressed = isPressed(sheetClose))
        shapes.end()

        batch.begin()
        val cx = modalCard.x + modalCard.w * 0.5f
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "HOW TO TINKER", cx, modalCard.y + 356f, 0.50f, GameUiPalette.ACCENT_PRIMARY)
        for (i in 0 until 3) {
            val x = modalCard.x + 137f + i * 242f
            val iconTex = when (i) {
                0 -> sprites.icToolbox
                1 -> sprites.icLink
                else -> sprites.icPlay
            }
            GameUiPrimitives.drawIconAt(batch, iconTex, x, modalCard.y + 258f, 32f, GameUiPalette.ACCENT_PRIMARY)
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, HOW_TO_TITLES[i], x, modalCard.y + 210f, 0.34f, GameUiPalette.ACCENT_WARN)
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, HOW_TO_LINE1[i], x, modalCard.y + 156f, 0.28f, GameUiPalette.TEXT_PRIMARY)
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, HOW_TO_LINE2[i], x, modalCard.y + 114f, 0.27f, GameUiPalette.TEXT_SECONDARY)
        }
        GameUiPrimitives.drawIconCentered(batch, sprites.icCheck, sheetClose, 26f, GameUiPalette.TEXT_ON_ACCENT, pressed = isPressed(sheetClose))
        batch.end()
    }

    private fun layoutSettingsSheet() {
        val cw = 720f
        val ch = 468f
        val cx = (worldW - cw) * 0.5f
        val cy = (worldH - ch) * 0.5f
        modalCard.set(cx, cy, cw, ch)
        sheetClose.set(cx + cw - 72f, cy + ch - 64f, 52f, 48f)
        val rowW = 320f
        for (i in 0 until 8) {
            val col = i / 4
            val row = i % 4
            setRows[i].set(cx + 28f + col * 344f, cy + ch - 134f - row * 72f, rowW, 56f)
        }
    }

    private fun renderSettingsSheet(batch: SpriteBatch, shapes: ShapeRenderer, s: PlayerSettings) {
        layoutSettingsSheet()
        GameUiPrimitives.drawModalBackdropAndCard(shapes, 0f, 0f, worldW, worldH, modalCard, GameUiPalette.ACCENT_PRIMARY)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, sheetClose, GameUiPalette.ACCENT_PRIMARY, null, pressed = isPressed(sheetClose))
        for (i in 0 until 8) {
            val border = if (i == 7) GameUiPalette.ACCENT_DANGER else GameUiPalette.BORDER_SUBTLE
            GameUiPrimitives.drawButtonFilled(shapes, setRows[i], GameUiPalette.SURFACE_ELEVATED, border, pressed = isPressed(setRows[i]))
            // Compact status pill indicator on rows 0..5
            if (i <= 5) {
                val r = setRows[i]
                val pillW = if (i == 3) 86f else 56f
                val pillH = 28f
                settingsPillRect.set(r.x + r.w - pillW - 12f, r.y + (r.h - pillH) * 0.5f, pillW, pillH)
                val isOn = when (i) {
                    0 -> s.soundEnabled
                    1 -> s.musicEnabled
                    2 -> s.hapticsEnabled
                    3 -> s.assistMode == AssistMode.ASSISTED
                    4 -> s.snapGridDefault
                    else -> s.reducedMotion
                }
                GameUiPrimitives.drawRoundedRectFilled(
                    shapes,
                    settingsPillRect.x, settingsPillRect.y, settingsPillRect.w, settingsPillRect.h,
                    6f,
                    if (isOn) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.BG_CANVAS,
                )
            }
        }
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "WORKSHOP SETTINGS", modalCard.x + 28f, modalCard.y + modalCard.h - 40f, 0.46f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawIconCentered(batch, sprites.icClose, sheetClose, 24f, GameUiPalette.TEXT_ON_ACCENT, pressed = isPressed(sheetClose))

        for (i in 0 until 8) {
            val r = setRows[i]
            val icon = when (i) {
                0 -> if (s.soundEnabled) sprites.icSoundOn else sprites.icSoundOff
                1 -> sprites.icMusic
                2 -> sprites.icHaptics
                3 -> sprites.icTrajectory
                4 -> sprites.icGrid
                5 -> sprites.icMotion
                6 -> sprites.icInfo
                else -> sprites.icDelete
            }
            val labelCol = if (i == 7) GameUiPalette.ACCENT_DANGER else GameUiPalette.TEXT_PRIMARY
            GameUiPrimitives.drawIconLeftOfText(
                batch, icon, sprites.font, layout, SETTINGS_LABELS[i], r,
                iconSize = 22f, textScale = 0.30f, color = labelCol,
                gap = 10f, centered = false, leftPad = 14f, pressed = isPressed(r),
            )
            val cy = r.y + r.h * 0.5f - (if (isPressed(r)) 1.5f else 0f)
            if (i <= 5) {
                val pillW = if (i == 3) 86f else 56f
                val pillCx = r.x + r.w - pillW * 0.5f - 12f
                val isOn = when (i) {
                    0 -> s.soundEnabled
                    1 -> s.musicEnabled
                    2 -> s.hapticsEnabled
                    3 -> s.assistMode == AssistMode.ASSISTED
                    4 -> s.snapGridDefault
                    else -> s.reducedMotion
                }
                val valText = when (i) {
                    3 -> if (isOn) "ASSIST" else "CLASSIC"
                    else -> if (isOn) "ON" else "OFF"
                }
                val valCol = if (isOn) GameUiPalette.TEXT_ON_ACCENT else GameUiPalette.TEXT_SECONDARY
                GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, valText, pillCx, cy, 0.26f, valCol)
            } else if (i == 6) {
                GameUiPrimitives.drawIconAt(batch, sprites.icArrowRight, r.x + r.w - 26f, cy, 20f, GameUiPalette.ACCENT_PRIMARY)
            } else {
                GameUiPrimitives.drawRightText(batch, sprites.font, layout, "CLEAR", r.x + r.w - 14f, cy, 0.30f, GameUiPalette.ACCENT_DANGER)
            }
        }
        batch.end()
    }

    private fun layoutResetConfirm() {
        val cw = 420f
        val ch = 220f
        val cx = (worldW - cw) * 0.5f
        val cy = (worldH - ch) * 0.5f
        modalCard.set(cx, cy, cw, ch)
        modalBtn1.set(cx + 28f, cy + 28f, 174f, 52f)
        modalBtn2.set(cx + 218f, cy + 28f, 174f, 52f)
    }

    private fun renderResetConfirmSheet(batch: SpriteBatch, shapes: ShapeRenderer) {
        layoutResetConfirm()
        GameUiPrimitives.drawModalBackdropAndCard(shapes, 0f, 0f, worldW, worldH, modalCard, GameUiPalette.ACCENT_DANGER)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, modalBtn1, GameUiPalette.ACCENT_PRIMARY, null, pressed = isPressed(modalBtn1))
        GameUiPrimitives.drawButtonFilled(shapes, modalBtn2, GameUiPalette.ACCENT_DANGER, null, pressed = isPressed(modalBtn2))
        shapes.end()

        batch.begin()
        val cx = modalCard.x + modalCard.w * 0.5f
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "RESET CAMPAIGN STARS?", cx, modalCard.y + 168f, 0.40f, GameUiPalette.ACCENT_DANGER)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "Clears all puzzle star records.", cx, modalCard.y + 124f, 0.30f, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawIconLeftOfText(
            batch, sprites.icClose, sprites.font, layout, "CANCEL", modalBtn1,
            iconSize = 20f, textScale = 0.34f, color = GameUiPalette.TEXT_ON_ACCENT,
            gap = 8f, centered = true, pressed = isPressed(modalBtn1),
        )
        GameUiPrimitives.drawIconLeftOfText(
            batch, sprites.icDelete, sprites.font, layout, "RESET", modalBtn2,
            iconSize = 20f, textScale = 0.34f, color = GameUiPalette.TEXT_ON_ACCENT,
            gap = 8f, centered = true, pressed = isPressed(modalBtn2),
        )
        batch.end()
    }

    private fun layoutAboutSheet() {
        val cw = 500f
        val ch = 368f
        val cx = (worldW - cw) * 0.5f
        val cy = (worldH - ch) * 0.5f
        modalCard.set(cx, cy, cw, ch)
        sheetClose.set(cx + cw - 72f, cy + ch - 64f, 52f, 48f)
        modalBtn1.set(cx + 40f, cy + 32f, 200f, 48f)
        modalBtn2.set(cx + 260f, cy + 32f, 200f, 48f)
    }

    private fun renderAboutSheet(batch: SpriteBatch, shapes: ShapeRenderer) {
        layoutAboutSheet()
        GameUiPrimitives.drawModalBackdropAndCard(shapes, 0f, 0f, worldW, worldH, modalCard, GameUiPalette.ACCENT_WARN)

        val cx = modalCard.x + modalCard.w * 0.5f

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx - 136f, modalCard.y + 137f, 272f, 26f, 13f, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, sheetClose, GameUiPalette.ACCENT_PRIMARY, null, pressed = isPressed(sheetClose))
        GameUiPrimitives.drawButtonFilled(shapes, modalBtn1, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, pressed = isPressed(modalBtn1))
        GameUiPrimitives.drawButtonFilled(shapes, modalBtn2, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, pressed = isPressed(modalBtn2))
        shapes.end()

        batch.begin()
        val logo = sprites.happyPuppyLogo
        val lw = 88f
        val lh = lw * (logo.height.toFloat() / logo.width.toFloat())
        batch.draw(logo, cx - lw * 0.5f, modalCard.y + 258f, lw, lh)

        GameUiPrimitives.drawIconCentered(batch, sprites.icClose, sheetClose, 24f, GameUiPalette.TEXT_ON_ACCENT, pressed = isPressed(sheetClose))
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "CONTRAPTION WORKS", cx, modalCard.y + 228f, 0.46f, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "v${buildInfo.versionName} (${buildInfo.versionCode})  |  MIT LICENSE", cx, modalCard.y + 186f, 0.30f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "Offline - Ad-free - No data collected", cx, modalCard.y + 150f, 0.30f, GameUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "Happy Puppy Apps", cx, modalCard.y + 116f, 0.28f, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "PRIVACY POLICY", modalBtn1.x + 100f, modalBtn1.y + 24f, 0.30f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "RATE ON PLAY", modalBtn2.x + 100f, modalBtn2.y + 24f, 0.30f, GameUiPalette.TEXT_PRIMARY)
        batch.end()
    }

    private fun layoutSandboxEnvSheet() {
        val cw = 760f
        val ch = 440f
        val cx = (worldW - cw) * 0.5f
        val cy = (worldH - ch) * 0.5f
        modalCard.set(cx, cy, cw, ch)
        sheetClose.set(cx + cw - 72f, cy + ch - 60f, 52f, 48f)

        for (i in 0 until 4) envGravBtns[i].set(cx + 28f + i * 176f, cy + 300f, 166f, 48f)
        for (i in 0 until 3) envAirBtns[i].set(cx + 28f + i * 234f, cy + 216f, 220f, 48f)
        for (i in 0 until 5) envBgBtns[i].set(cx + 28f + i * 140f, cy + 132f, 130f, 48f)
        for (i in 0 until 3) envTemplateBtns[i].set(cx + 28f + i * 234f, cy + 40f, 220f, 48f)
    }

    private fun renderSandboxEnvSheet(batch: SpriteBatch, shapes: ShapeRenderer) {
        layoutSandboxEnvSheet()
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
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "SANDBOX ENVIRONMENT", modalCard.x + 28f, modalCard.y + modalCard.h - 36f, 0.44f, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawIconCentered(batch, sprites.icClose, sheetClose, 24f, GameUiPalette.TEXT_ON_ACCENT, pressed = isPressed(sheetClose))

        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "GRAVITY", modalCard.x + 28f, modalCard.y + 362f, 0.30f, GameUiPalette.TEXT_SECONDARY)
        for (i in GravityPreset.entries.indices) {
            val active = engine.editor.gravity == GravityPreset.entries[i]
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, GravityPreset.entries[i].label.uppercase(), envGravBtns[i].x + 83f, envGravBtns[i].y + 24f, 0.30f, if (active) GameUiPalette.TEXT_ON_ACCENT else GameUiPalette.TEXT_PRIMARY)
        }
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "AIR PRESSURE", modalCard.x + 28f, modalCard.y + 278f, 0.30f, GameUiPalette.TEXT_SECONDARY)
        for (i in AirPressurePreset.entries.indices) {
            val active = engine.editor.airPressure == AirPressurePreset.entries[i]
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, AirPressurePreset.entries[i].label.uppercase(), envAirBtns[i].x + 110f, envAirBtns[i].y + 24f, 0.30f, if (active) GameUiPalette.TEXT_ON_ACCENT else GameUiPalette.TEXT_PRIMARY)
        }
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "WORKSHOP SCENE", modalCard.x + 28f, modalCard.y + 194f, 0.30f, GameUiPalette.TEXT_SECONDARY)
        for (i in BackdropTheme.entries.indices) {
            val active = engine.editor.backdrop == BackdropTheme.entries[i]
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, BACKDROP_SHORT_LABELS[i], envBgBtns[i].x + 65f, envBgBtns[i].y + 24f, 0.30f, if (active) GameUiPalette.TEXT_ON_ACCENT else GameUiPalette.TEXT_PRIMARY)
        }
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "LOAD SAMPLE CONTRAPTION", modalCard.x + 28f, modalCard.y + 104f, 0.30f, GameUiPalette.TEXT_SECONDARY)
        val tmpls = PuzzleCatalog.sandboxTemplates
        for (i in tmpls.indices) {
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, tmpls[i].first.take(18), envTemplateBtns[i].x + 110f, envTemplateBtns[i].y + 24f, 0.27f, GameUiPalette.ACCENT_SUCCESS)
        }
        batch.end()
    }

    private fun layoutSandboxSlotsSheet() {
        val cw = 680f
        val ch = 440f
        val cx = (worldW - cw) * 0.5f
        val cy = (worldH - ch) * 0.5f
        modalCard.set(cx, cy, cw, ch)
        sheetClose.set(cx + cw - 72f, cy + ch - 60f, 52f, 48f)
        for (i in 0 until 6) {
            val y = cy + ch - 130f - i * 54f
            slotLoadBtns[i].set(cx + cw - 28f - 56f, y, 56f, 48f)
            slotSaveBtns[i].set(slotLoadBtns[i].x - 10f - 56f, y, 56f, 48f)
        }
    }

    private fun renderSandboxSlotsSheet(batch: SpriteBatch, shapes: ShapeRenderer, progress: PersistedProgress) {
        layoutSandboxSlotsSheet()
        GameUiPrimitives.drawModalBackdropAndCard(shapes, 0f, 0f, worldW, worldH, modalCard, GameUiPalette.ACCENT_SUCCESS)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, sheetClose, GameUiPalette.ACCENT_PRIMARY, null, pressed = isPressed(sheetClose))
        for (i in 0 until 6) {
            val slot = progress.sandboxSlots[i]
            val cardW = slotSaveBtns[i].x - (modalCard.x + 28f) - 10f
            GameUiPrimitives.drawRoundedRectFilled(shapes, modalCard.x + 28f, slotSaveBtns[i].y, cardW, 48f, 8f, GameUiPalette.SURFACE_ELEVATED)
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
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "SANDBOX SAVE SLOTS", modalCard.x + 28f, modalCard.y + modalCard.h - 36f, 0.44f, GameUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.drawIconCentered(batch, sprites.icClose, sheetClose, 24f, GameUiPalette.TEXT_ON_ACCENT, pressed = isPressed(sheetClose))
        for (i in 0 until 6) {
            val slot = progress.sandboxSlots[i]
            val cy = slotSaveBtns[i].y + 24f
            val info = if (slot.hasData) "${slot.name} (${slot.blueprint?.parts?.size ?: 0} parts)" else "Slot ${i + 1} (Empty)"
            GameUiPrimitives.drawLeftText(batch, sprites.font, layout, info, modalCard.x + 42f, cy, 0.30f, GameUiPalette.TEXT_PRIMARY)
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

    private companion object {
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
        val HOW_TO_LINE2 = arrayOf("+44u thumb offset & 4u pad.", "Tap Source -> Pulley -> Goal.", "Stop resets cleanly at 0 ms.")
    }
}
