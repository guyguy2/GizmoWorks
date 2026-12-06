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
import com.happypuppy.gizmoworks.sim.PlayerSettings
import com.happypuppy.gizmoworks.sim.PuzzleCatalog
import com.happypuppy.gizmoworks.sim.PuzzleDefinition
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
 * HappyPuppyApps Option A dark-first HUD, Auto-Collapsing Parts Dock,
 * Contextual Selection Bar, and all Modal Screens.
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

    // Hint stage 1 banner buttons
    private val hintBannerStage2 = HitRect()
    private val hintBannerClose = HitRect()

    // Parts Dock
    private val dockPrevPage = HitRect()
    private val dockNextPage = HitRect()
    private val dockTiles = Array(12) { HitRect() }
    private val dockTileTypes = Array<PartType?>(12) { null }

    // Contextual Selection Bar (>= 48x48u buttons, >= 8u gaps)
    private val selRotLeft = HitRect()
    private val selRotRight = HitRect()
    private val selFlip = HitRect()
    private val selNudgeL = HitRect()
    private val selNudgeU = HitRect()
    private val selNudgeD = HitRect()
    private val selNudgeR = HitRect()
    private val selLink = HitRect()
    private val selDelete = HitRect()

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

    // Pause / Solved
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

    private val tmpColor = Color()

    fun updateLayout(w: Float, h: Float) {
        worldW = w
        worldH = h
        layoutTopHud()
        layoutPartsDock()
        layoutSelectionBar()
    }

    fun stepAnimation(dt: Float) {
        animTime += dt
    }

    fun closeSheet() {
        activeSheet = ActiveSheet.NONE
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
        val h = 48f
        val rightEdge = worldW - 8f

        hudPause.set(rightEdge - 48f, y, 48f, h)
        hudPlayStop.set(hudPause.x - 94f, y, 86f, h)
        hudSpeed.set(hudPlayStop.x - 56f, y, 48f, h)
        hudHintOrEnv.set(hudSpeed.x - 70f, y, 62f, h)
        hudSlots.set(hudHintOrEnv.x - 70f, y, 62f, h)
        val leftOfAction = if (engine.isSandboxMode()) hudSlots.x else hudHintOrEnv.x
        hudGrid.set(leftOfAction - 60f, y, 52f, h)
        hudRedo.set(hudGrid.x - 56f, y, 48f, h)
        hudUndo.set(hudRedo.x - 56f, y, 48f, h)
        hudFit.set(hudUndo.x - 56f, y, 48f, h)

        hintBannerStage2.set(520f, 434f, 136f, 48f)
        hintBannerClose.set(664f, 434f, 64f, 48f)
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

    private fun layoutSelectionBar() {
        val y = 20f
        val sz = 48f
        val gap = 8f
        var x = 20f
        selRotLeft.set(x, y, sz, sz); x += sz + gap
        selRotRight.set(x, y, sz, sz); x += sz + gap
        selFlip.set(x, y, sz, sz); x += sz + gap
        selNudgeL.set(x, y, sz, sz); x += sz + gap
        selNudgeU.set(x, y, sz, sz); x += sz + gap
        selNudgeD.set(x, y, sz, sz); x += sz + gap
        selNudgeR.set(x, y, sz, sz); x += sz + gap
        selLink.set(x, y, 56f, sz); x += 56f + gap
        selDelete.set(x, y, sz, sz)
    }

    fun handleTopHudOrSelectionTap(ux: Float, uy: Float, onFitCamera: () -> Unit): Boolean {
        layoutTopHud()
        if (uy >= WorkshopConstants.TOP_HUD_Y) {
            if (hudPause.contains(ux, uy)) {
                onUiClick()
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
                    activeSheet = ActiveSheet.SANDBOX_ENV
                    return true
                }
                if (hudSlots.contains(ux, uy)) {
                    onUiClick()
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

        // Contextual selection bar buttons
        val sel = if (!engine.isSimulatingOrSolved()) engine.editor.selectedPart() else null
        if (sel != null && !sel.locked) {
            if (sel.type.rotatable && selRotLeft.contains(ux, uy)) {
                if (engine.editor.rotateSelected(sel.type.angleStep.coerceAtLeast(15f))) onPlaySfx("part_rotate")
                return true
            }
            if (sel.type.rotatable && selRotRight.contains(ux, uy)) {
                if (engine.editor.rotateSelected(-sel.type.angleStep.coerceAtLeast(15f))) onPlaySfx("part_rotate")
                return true
            }
            if (sel.type.flippable && selFlip.contains(ux, uy)) {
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
            if (sel.type.sockets.isNotEmpty() && selLink.contains(ux, uy)) {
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
                if (engine.editor.deleteSelected()) onPlaySfx("part_delete")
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
                engine.openChapterSelect()
            }
            titleSandbox.contains(ux, uy) -> {
                onUiClick()
                engine.startSandbox()
            }
            titleHowTo.contains(ux, uy) -> {
                onUiClick()
                activeSheet = ActiveSheet.HOW_TO_TINKER
            }
            titleSettings.contains(ux, uy) -> {
                onUiClick()
                activeSheet = ActiveSheet.SETTINGS
            }
            titleAbout.contains(ux, uy) -> {
                onUiClick()
                activeSheet = ActiveSheet.ABOUT
            }
        }
    }

    private fun handleChapterSelectTap(ux: Float, uy: Float) {
        layoutChapterSelect()
        if (chapterBack.contains(ux, uy)) {
            onUiClick()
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
                engine.resumeGame()
            }
            modalBtn2.contains(ux, uy) -> {
                onUiClick()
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
                activeSheet = ActiveSheet.SETTINGS
            }
            modalBtn4.contains(ux, uy) -> {
                onUiClick()
                if (engine.isSandboxMode()) {
                    engine.returnToTitle()
                } else {
                    engine.openChapterSelect()
                }
            }
            modalBtn5.contains(ux, uy) -> {
                onUiClick()
                engine.returnToTitle()
            }
        }
    }

    private fun handleSolvedTap(ux: Float, uy: Float) {
        layoutSolvedModal()
        when {
            modalBtn1.contains(ux, uy) -> {
                onUiClick()
                val next = engine.currentPuzzle?.let { PuzzleCatalog.nextPuzzle(it.id) }
                if (next != null) {
                    engine.loadCampaignPuzzle(next)
                } else {
                    engine.openChapterSelect()
                }
            }
            modalBtn2.contains(ux, uy) -> {
                onUiClick()
                engine.currentPuzzle?.let { engine.loadCampaignPuzzle(it) }
            }
            modalBtn3.contains(ux, uy) -> {
                onUiClick()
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
                    activeSheet = ActiveSheet.NONE
                }
            }
            ActiveSheet.SETTINGS -> {
                layoutSettingsSheet()
                val s = engine.progress.settings
                when {
                    sheetClose.contains(ux, uy) -> {
                        onUiClick()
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
                        activeSheet = ActiveSheet.ABOUT
                    }
                    setRows[7].contains(ux, uy) -> {
                        onUiClick()
                        activeSheet = ActiveSheet.RESET_CONFIRM
                    }
                }
            }
            ActiveSheet.RESET_CONFIRM -> {
                layoutResetConfirm()
                if (modalBtn1.contains(ux, uy)) { // Safe Cancel default
                    onUiClick()
                    activeSheet = ActiveSheet.SETTINGS
                } else if (modalBtn2.contains(ux, uy)) {
                    onUiClick()
                    onResetCampaign()
                    activeSheet = ActiveSheet.SETTINGS
                }
            }
            ActiveSheet.ABOUT -> {
                layoutAboutSheet()
                when {
                    sheetClose.contains(ux, uy) -> {
                        onUiClick()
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
        layoutSelectionBar()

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

    private fun renderWorkshopHud(batch: SpriteBatch, shapes: ShapeRenderer) {
        val isSim = engine.isSimulatingOrSolved()
        val puzzle = engine.currentPuzzle

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        // Top HUD Bar
        shapes.color = GameUiPalette.SURFACE_HUD
        shapes.rect(0f, WorkshopConstants.TOP_HUD_Y, worldW, WorkshopConstants.TOP_HUD_H)
        shapes.color = GameUiPalette.BORDER_SUBTLE
        shapes.rect(0f, WorkshopConstants.TOP_HUD_Y, worldW, 2f)

        // HUD buttons
        if (!isSim) {
            GameUiPrimitives.drawButtonFilled(
                shapes, hudUndo,
                if (engine.editor.canUndo()) GameUiPalette.SURFACE_ELEVATED else GameUiPalette.BG_CANVAS,
                GameUiPalette.BORDER_SUBTLE, 8f,
            )
            GameUiPrimitives.drawButtonFilled(
                shapes, hudRedo,
                if (engine.editor.canRedo()) GameUiPalette.SURFACE_ELEVATED else GameUiPalette.BG_CANVAS,
                GameUiPalette.BORDER_SUBTLE, 8f,
            )
            GameUiPrimitives.drawButtonFilled(
                shapes, hudGrid,
                if (engine.editor.snapGridEnabled) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.SURFACE_ELEVATED,
                GameUiPalette.BORDER_SUBTLE, 8f,
            )
        }
        if (isZoomed) {
            GameUiPrimitives.drawButtonFilled(shapes, hudFit, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_PRIMARY, 8f)
        }
        if (engine.isSandboxMode()) {
            GameUiPrimitives.drawButtonFilled(shapes, hudSlots, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 8f)
            GameUiPrimitives.drawButtonFilled(shapes, hudHintOrEnv, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_WARN, 8f)
        } else if (!isSim) {
            GameUiPrimitives.drawButtonFilled(
                shapes, hudHintOrEnv,
                if (engine.hintStage > 0) GameUiPalette.ACCENT_WARN else GameUiPalette.SURFACE_ELEVATED,
                GameUiPalette.BORDER_SUBTLE, 8f,
            )
        }
        GameUiPrimitives.drawButtonFilled(
            shapes, hudSpeed,
            if (engine.fastForward) GameUiPalette.ACCENT_WARN else GameUiPalette.SURFACE_ELEVATED,
            GameUiPalette.BORDER_SUBTLE, 8f,
        )
        GameUiPrimitives.drawButtonFilled(
            shapes, hudPlayStop,
            if (isSim) GameUiPalette.ACCENT_DANGER else GameUiPalette.ACCENT_SUCCESS,
            null, 10f,
        )
        GameUiPrimitives.drawButtonFilled(shapes, hudPause, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 8f)

        // Stage 1/2 Hint banner
        if (!isSim && engine.hintStage >= 1 && puzzle != null) {
            GameUiPrimitives.drawRoundedRectFilled(shapes, 24f, 430f, 712f, 54f, 10f, GameUiPalette.SURFACE_HUD)
            GameUiPrimitives.drawButtonFilled(
                shapes, hintBannerStage2,
                if (engine.hintStage == 1) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.SURFACE_ELEVATED,
                GameUiPalette.BORDER_SUBTLE, 8f,
            )
            GameUiPrimitives.drawButtonFilled(shapes, hintBannerClose, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 8f)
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
                        else -> GameUiPalette.BG_CANVAS
                    }
                    GameUiPrimitives.drawButtonFilled(shapes, dockTiles[i], tileBg, GameUiPalette.BORDER_SUBTLE, 8f)
                }
                if (engine.isSandboxMode()) {
                    GameUiPrimitives.drawButtonFilled(shapes, dockPrevPage, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 8f)
                    GameUiPrimitives.drawButtonFilled(shapes, dockNextPage, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 8f)
                }
            }
        }

        // Contextual Selection Bar
        val sel = if (!isSim) engine.editor.selectedPart() else null
        if (sel != null && !sel.locked) {
            GameUiPrimitives.drawRoundedRectFilled(shapes, 14f, 14f, 526f, 60f, 12f, GameUiPalette.SURFACE_HUD)
            if (sel.type.rotatable) {
                GameUiPrimitives.drawButtonFilled(shapes, selRotLeft, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 8f)
                GameUiPrimitives.drawButtonFilled(shapes, selRotRight, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 8f)
            }
            if (sel.type.flippable) {
                GameUiPrimitives.drawButtonFilled(shapes, selFlip, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 8f)
            }
            GameUiPrimitives.drawButtonFilled(shapes, selNudgeL, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 8f)
            GameUiPrimitives.drawButtonFilled(shapes, selNudgeU, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 8f)
            GameUiPrimitives.drawButtonFilled(shapes, selNudgeD, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 8f)
            GameUiPrimitives.drawButtonFilled(shapes, selNudgeR, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 8f)
            if (sel.type.sockets.isNotEmpty()) {
                GameUiPrimitives.drawButtonFilled(
                    shapes, selLink,
                    if (engine.editor.isWiringActive()) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.SURFACE_ELEVATED,
                    GameUiPalette.ACCENT_PRIMARY, 8f,
                )
            }
            GameUiPrimitives.drawButtonFilled(shapes, selDelete, GameUiPalette.ACCENT_DANGER, null, 8f)
        }
        shapes.end()

        // Text & sprite icons pass
        batch.begin()
        val cy = WorkshopConstants.TOP_HUD_Y + 26f
        val leftLabel = if (puzzle != null) "${puzzle.id} ${puzzle.goalSummary}" else "SANDBOX (${engine.editor.gravity.label})"
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, leftLabel, 14f, cy, 0.36f, GameUiPalette.TEXT_PRIMARY)

        if (!isSim) {
            GameUiPrimitives.drawCenteredText(
                batch, sprites.font, layout, "UNDO", hudUndo.x + hudUndo.w * 0.5f, cy, 0.30f,
                if (engine.editor.canUndo()) GameUiPalette.TEXT_PRIMARY else GameUiPalette.TEXT_SECONDARY,
            )
            GameUiPrimitives.drawCenteredText(
                batch, sprites.font, layout, "REDO", hudRedo.x + hudRedo.w * 0.5f, cy, 0.30f,
                if (engine.editor.canRedo()) GameUiPalette.TEXT_PRIMARY else GameUiPalette.TEXT_SECONDARY,
            )
            GameUiPrimitives.drawCenteredText(
                batch, sprites.font, layout, "GRID", hudGrid.x + hudGrid.w * 0.5f, cy, 0.30f,
                if (engine.editor.snapGridEnabled) GameUiPalette.TEXT_ON_ACCENT else GameUiPalette.TEXT_PRIMARY,
            )
        }
        if (isZoomed) {
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "FIT", hudFit.x + hudFit.w * 0.5f, cy, 0.30f, GameUiPalette.ACCENT_PRIMARY)
        }
        if (engine.isSandboxMode()) {
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "SLOTS", hudSlots.x + hudSlots.w * 0.5f, cy, 0.30f, GameUiPalette.TEXT_PRIMARY)
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "ENV", hudHintOrEnv.x + hudHintOrEnv.w * 0.5f, cy, 0.30f, GameUiPalette.ACCENT_WARN)
        } else if (!isSim) {
            GameUiPrimitives.drawCenteredText(
                batch, sprites.font, layout, "HINT", hudHintOrEnv.x + hudHintOrEnv.w * 0.5f, cy, 0.30f,
                if (engine.hintStage > 0) GameUiPalette.TEXT_ON_ACCENT else GameUiPalette.TEXT_PRIMARY,
            )
        }
        GameUiPrimitives.drawCenteredText(
            batch, sprites.font, layout, if (engine.fastForward) "2X" else "1X", hudSpeed.x + hudSpeed.w * 0.5f, cy, 0.32f,
            if (engine.fastForward) GameUiPalette.TEXT_ON_ACCENT else GameUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, sprites.font, layout, if (isSim) "STOP" else "PLAY",
            hudPlayStop.x + hudPlayStop.w * 0.5f, cy, 0.42f, GameUiPalette.TEXT_ON_ACCENT,
        )
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "II", hudPause.x + hudPause.w * 0.5f, cy, 0.38f, GameUiPalette.TEXT_PRIMARY)

        // Hint banner text
        if (!isSim && engine.hintStage >= 1 && puzzle != null) {
            val clue = if (engine.hintStage == 1) puzzle.hintStage1 else "Blueprint Ghost shown (max 1 Star). Place parts on cyan outlines."
            GameUiPrimitives.drawLeftText(batch, sprites.font, layout, clue.take(62), 34f, 458f, 0.28f, GameUiPalette.TEXT_PRIMARY)
            GameUiPrimitives.drawCenteredText(
                batch, sprites.font, layout,
                if (engine.hintStage == 1) "BLUEPRINT" else "GHOST ON",
                hintBannerStage2.x + hintBannerStage2.w * 0.5f, 458f, 0.28f,
                if (engine.hintStage == 1) GameUiPalette.TEXT_ON_ACCENT else GameUiPalette.TEXT_SECONDARY,
            )
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "HIDE", hintBannerClose.x + hintBannerClose.w * 0.5f, 458f, 0.28f, GameUiPalette.TEXT_PRIMARY)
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
                val maxIcon = 30f
                val aspect = tex.width.toFloat() / tex.height.coerceAtLeast(1).toFloat()
                val dw = if (aspect >= 1f) maxIcon else maxIcon * aspect
                val dh = if (aspect >= 1f) maxIcon / aspect else maxIcon
                batch.setColor(1f, 1f, 1f, if (rem > 0) 1f else 0.35f)
                batch.draw(tex, rect.x + (rect.w - dw) * 0.5f, rect.y + 20f + (30f - dh) * 0.5f, dw, dh)
                batch.setColor(1f, 1f, 1f, 1f)
                val badge = if (engine.isSandboxMode()) pType.shortCode else "${pType.shortCode} x$rem"
                GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, badge, rect.x + rect.w * 0.5f, rect.y + 10f, 0.23f, GameUiPalette.TEXT_PRIMARY)
            }
            if (engine.isSandboxMode()) {
                GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "<", dockPrevPage.x + 32f, dockPrevPage.y + 24f, 0.40f, GameUiPalette.TEXT_PRIMARY)
                GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, ">", dockNextPage.x + 32f, dockNextPage.y + 24f, 0.40f, GameUiPalette.TEXT_PRIMARY)
            }
        } else if (!isSim && dockCollapsed) {
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "BIN", worldW - 18f, 248f, 0.28f, GameUiPalette.ACCENT_PRIMARY)
        }

        // Selection Bar labels
        if (sel != null && !sel.locked) {
            val scy = 44f
            if (sel.type.rotatable) {
                GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "-15", selRotLeft.x + 24f, scy, 0.30f, GameUiPalette.TEXT_PRIMARY)
                GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "+15", selRotRight.x + 24f, scy, 0.30f, GameUiPalette.TEXT_PRIMARY)
            }
            if (sel.type.flippable) {
                GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "FLIP", selFlip.x + 24f, scy, 0.28f, GameUiPalette.TEXT_PRIMARY)
            }
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "<", selNudgeL.x + 24f, scy, 0.34f, GameUiPalette.TEXT_PRIMARY)
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "^", selNudgeU.x + 24f, scy, 0.34f, GameUiPalette.TEXT_PRIMARY)
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "v", selNudgeD.x + 24f, scy, 0.34f, GameUiPalette.TEXT_PRIMARY)
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, ">", selNudgeR.x + 24f, scy, 0.34f, GameUiPalette.TEXT_PRIMARY)
            if (sel.type.sockets.isNotEmpty()) {
                GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "LINK", selLink.x + 28f, scy, 0.30f, GameUiPalette.ACCENT_PRIMARY)
            }
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "DEL", selDelete.x + 24f, scy, 0.30f, GameUiPalette.TEXT_ON_ACCENT)
        }
        batch.end()
    }

    // --- Modal Layouts & Renderers ---

    private fun layoutTitleCard() {
        val cw = 520f
        val ch = 430f
        val cx = (worldW - cw) * 0.5f
        val cy = (worldH - ch) * 0.5f
        modalCard.set(cx, cy, cw, ch)
        val bw = 420f
        val bx = cx + (cw - bw) * 0.5f
        titleCampaign.set(bx, cy + 236f, bw, 56f)
        titleSandbox.set(bx, cy + 168f, bw, 52f)
        titleHowTo.set(bx, cy + 104f, bw, 48f)
        titleSettings.set(bx, cy + 40f, 202f, 48f)
        titleAbout.set(bx + 218f, cy + 40f, 202f, 48f)
    }

    private fun renderTitleScreen(batch: SpriteBatch, shapes: ShapeRenderer, progress: PersistedProgress) {
        layoutTitleCard()
        GameUiPrimitives.drawModalBackdropAndCard(shapes, 0f, 0f, worldW, worldH, modalCard, GameUiPalette.ACCENT_WARN)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, titleCampaign, GameUiPalette.ACCENT_PRIMARY, null, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, titleSandbox, GameUiPalette.ACCENT_SUCCESS, null, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, titleHowTo, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, titleSettings, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, titleAbout, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 12f)
        shapes.end()

        batch.begin()
        val cx = modalCard.x + modalCard.w * 0.5f
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "CONTRAPTION WORKS", cx, modalCard.y + 382f, 0.72f, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawCenteredText(
            batch, sprites.font, layout,
            "16-BIT CONTRAPTION WORKSHOP  |  STARS: ${progress.totalStars} / 90",
            cx, modalCard.y + 334f, 0.34f, GameUiPalette.TEXT_SECONDARY,
        )
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "CAMPAIGN (30 PUZZLES)", cx, titleCampaign.y + 28f, 0.44f, GameUiPalette.TEXT_ON_ACCENT)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "FREEFORM SANDBOX", cx, titleSandbox.y + 26f, 0.42f, GameUiPalette.TEXT_ON_ACCENT)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "HOW TO TINKER", cx, titleHowTo.y + 24f, 0.38f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "SETTINGS", titleSettings.x + 101f, titleSettings.y + 24f, 0.36f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "ABOUT", titleAbout.x + 101f, titleAbout.y + 24f, 0.36f, GameUiPalette.TEXT_PRIMARY)
        batch.end()
    }

    private fun layoutChapterSelect() {
        val cw = 840f
        val ch = 468f
        val cx = (worldW - cw) * 0.5f
        val cy = (worldH - ch) * 0.5f
        modalCard.set(cx, cy, cw, ch)
        chapterBack.set(cx + 20f, cy + ch - 64f, 96f, 48f)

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
        GameUiPrimitives.drawButtonFilled(shapes, chapterBack, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 10f)
        for (i in 0 until 5) {
            val active = (i + 1) == selectedChapter
            GameUiPrimitives.drawButtonFilled(
                shapes, chapterTabs[i],
                if (active) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.SURFACE_ELEVATED,
                GameUiPalette.BORDER_SUBTLE, 10f,
            )
        }
        val puzzles = PuzzleCatalog.puzzlesForChapter(selectedChapter)
        for (i in puzzles.indices) {
            val stars = progress.records[puzzles[i].id]?.stars ?: 0
            GameUiPrimitives.drawButtonFilled(
                shapes, puzzleCards[i],
                GameUiPalette.SURFACE_ELEVATED,
                if (stars > 0) GameUiPalette.ACCENT_SUCCESS else GameUiPalette.BORDER_SUBTLE,
                12f,
            )
        }
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "BACK", chapterBack.x + 48f, chapterBack.y + 24f, 0.34f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(
            batch, sprites.font, layout,
            "CAMPAIGN CHAPTERS  |  STARS: ${progress.totalStars} / 90",
            modalCard.x + modalCard.w * 0.5f + 32f, modalCard.y + modalCard.h - 40f, 0.44f, GameUiPalette.TEXT_PRIMARY,
        )
        for (i in 0 until 5) {
            val active = (i + 1) == selectedChapter
            val label = "CH ${i + 1}"
            GameUiPrimitives.drawCenteredText(
                batch, sprites.font, layout, label,
                chapterTabs[i].x + 74f, chapterTabs[i].y + 24f, 0.34f,
                if (active) GameUiPalette.TEXT_ON_ACCENT else GameUiPalette.TEXT_PRIMARY,
            )
        }
        for (i in puzzles.indices) {
            val p = puzzles[i]
            val c = puzzleCards[i]
            val stars = progress.records[p.id]?.stars ?: 0
            val starStr = "*".repeat(stars) + "-".repeat(3 - stars)
            GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "${p.id} ${p.title}".take(20), c.x + 14f, c.y + c.h - 24f, 0.32f, GameUiPalette.ACCENT_WARN)
            GameUiPrimitives.drawLeftText(batch, sprites.font, layout, p.goalSummary.take(24), c.x + 14f, c.y + 62f, 0.27f, GameUiPalette.TEXT_SECONDARY)
            GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "STARS: [$starStr]", c.x + 14f, c.y + 26f, 0.32f, if (stars > 0) GameUiPalette.ACCENT_SUCCESS else GameUiPalette.TEXT_SECONDARY)
        }
        batch.end()
    }

    private fun layoutPauseModal() {
        val cw = 400f
        val ch = 408f
        val cx = (worldW - cw) * 0.5f
        val cy = (worldH - ch) * 0.5f
        modalCard.set(cx, cy, cw, ch)
        val bw = 320f
        val bx = cx + 40f
        modalBtn1.set(bx, cy + 284f, bw, 50f)
        modalBtn2.set(bx, cy + 222f, bw, 48f)
        modalBtn3.set(bx, cy + 160f, bw, 48f)
        modalBtn4.set(bx, cy + 98f, bw, 48f)
        modalBtn5.set(bx, cy + 36f, bw, 48f)
    }

    private fun renderPauseModal(batch: SpriteBatch, shapes: ShapeRenderer) {
        layoutPauseModal()
        GameUiPrimitives.drawModalBackdropAndCard(shapes, 0f, 0f, worldW, worldH, modalCard, GameUiPalette.ACCENT_PRIMARY)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, modalBtn1, GameUiPalette.ACCENT_PRIMARY, null, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, modalBtn2, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, modalBtn3, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, modalBtn4, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, modalBtn5, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 12f)
        shapes.end()

        batch.begin()
        val cx = modalCard.x + modalCard.w * 0.5f
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "WORKSHOP PAUSED", cx, modalCard.y + 366f, 0.50f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "RESUME", cx, modalBtn1.y + 25f, 0.40f, GameUiPalette.TEXT_ON_ACCENT)
        val btn2Label = if (engine.isSimulatingOrSolved()) "STOP & EDIT" else "RESET BLUEPRINT"
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, btn2Label, cx, modalBtn2.y + 24f, 0.36f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "SETTINGS", cx, modalBtn3.y + 24f, 0.36f, GameUiPalette.TEXT_PRIMARY)
        val btn4Label = if (engine.isSandboxMode()) "MAIN MENU" else "CHAPTER SELECT"
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, btn4Label, cx, modalBtn4.y + 24f, 0.36f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "TITLE SCREEN", cx, modalBtn5.y + 24f, 0.36f, GameUiPalette.TEXT_PRIMARY)
        batch.end()
    }

    private fun layoutSolvedModal() {
        val cw = 420f
        val ch = 356f
        val cx = (worldW - cw) * 0.5f
        val cy = (worldH - ch) * 0.5f
        modalCard.set(cx, cy, cw, ch)
        val bw = 340f
        val bx = cx + 40f
        modalBtn1.set(bx, cy + 160f, bw, 52f)
        modalBtn2.set(bx, cy + 94f, bw, 48f)
        modalBtn3.set(bx, cy + 28f, bw, 48f)
    }

    private fun renderSolvedModal(batch: SpriteBatch, shapes: ShapeRenderer) {
        layoutSolvedModal()
        GameUiPrimitives.drawModalBackdropAndCard(shapes, 0f, 0f, worldW, worldH, modalCard, GameUiPalette.ACCENT_SUCCESS)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, modalBtn1, GameUiPalette.ACCENT_SUCCESS, null, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, modalBtn2, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, modalBtn3, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 12f)
        shapes.end()

        batch.begin()
        val cx = modalCard.x + modalCard.w * 0.5f
        val stars = engine.lastSolvedStars
        val starStr = "*".repeat(stars) + "-".repeat(3 - stars)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "CONTRAPTION SOLVED!", cx, modalCard.y + 314f, 0.48f, GameUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "STARS: [$starStr]", cx, modalCard.y + 266f, 0.44f, GameUiPalette.ACCENT_WARN)
        val timeText = String.format(java.util.Locale.US, "TIME: %.1fS  |  PARTS: %d", engine.simTimeSec, engine.lastSolvedPartsUsed)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, timeText, cx, modalCard.y + 228f, 0.34f, GameUiPalette.TEXT_SECONDARY)
        val hasNext = engine.currentPuzzle?.let { PuzzleCatalog.nextPuzzle(it.id) != null } ?: false
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, if (hasNext) "NEXT PUZZLE" else "CHAPTERS", cx, modalBtn1.y + 26f, 0.42f, GameUiPalette.TEXT_ON_ACCENT)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "REPLAY CLEAN", cx, modalBtn2.y + 24f, 0.36f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "TWEAK BLUEPRINT", cx, modalBtn3.y + 24f, 0.36f, GameUiPalette.TEXT_PRIMARY)
        batch.end()
    }

    private fun layoutHowToSheet() {
        val cw = 760f
        val ch = 400f
        val cx = (worldW - cw) * 0.5f
        val cy = (worldH - ch) * 0.5f
        modalCard.set(cx, cy, cw, ch)
        sheetClose.set(cx + cw - 124f, cy + 20f, 104f, 48f)
    }

    private fun renderHowToSheet(batch: SpriteBatch, shapes: ShapeRenderer) {
        layoutHowToSheet()
        GameUiPrimitives.drawModalBackdropAndCard(shapes, 0f, 0f, worldW, worldH, modalCard, GameUiPalette.ACCENT_PRIMARY)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        for (i in 0 until 3) {
            GameUiPrimitives.drawRoundedRectFilled(shapes, modalCard.x + 24f + i * 242f, modalCard.y + 88f, 226f, 224f, 12f, GameUiPalette.SURFACE_ELEVATED)
        }
        GameUiPrimitives.drawButtonFilled(shapes, sheetClose, GameUiPalette.ACCENT_PRIMARY, null, 12f)
        shapes.end()

        batch.begin()
        val cx = modalCard.x + modalCard.w * 0.5f
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "HOW TO TINKER", cx, modalCard.y + 356f, 0.50f, GameUiPalette.ACCENT_PRIMARY)
        val cards = listOf(
            Triple("1. PLACE & NUDGE", "Drag parts from right bin.", "+44u thumb offset & 4u pad."),
            Triple("2. TAP TO CONNECT", "Tap Rope/Belt or LINK.", "Tap Source -> Pulley -> Goal."),
            Triple("3. PULL PLAY LEVER", "Press PLAY to test physics.", "STOP resets at 0 ms."),
        )
        for (i in cards.indices) {
            val x = modalCard.x + 137f + i * 242f
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, cards[i].first, x, modalCard.y + 266f, 0.34f, GameUiPalette.ACCENT_WARN)
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, cards[i].second, x, modalCard.y + 206f, 0.28f, GameUiPalette.TEXT_PRIMARY)
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, cards[i].third, x, modalCard.y + 162f, 0.27f, GameUiPalette.TEXT_SECONDARY)
        }
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "GOT IT", sheetClose.x + 52f, sheetClose.y + 24f, 0.36f, GameUiPalette.TEXT_ON_ACCENT)
        batch.end()
    }

    private fun layoutSettingsSheet() {
        val cw = 720f
        val ch = 468f
        val cx = (worldW - cw) * 0.5f
        val cy = (worldH - ch) * 0.5f
        modalCard.set(cx, cy, cw, ch)
        sheetClose.set(cx + cw - 124f, cy + ch - 64f, 104f, 48f)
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
        GameUiPrimitives.drawButtonFilled(shapes, sheetClose, GameUiPalette.ACCENT_PRIMARY, null, 10f)
        for (i in 0 until 8) {
            val border = if (i == 7) GameUiPalette.ACCENT_DANGER else GameUiPalette.BORDER_SUBTLE
            GameUiPrimitives.drawButtonFilled(shapes, setRows[i], GameUiPalette.SURFACE_ELEVATED, border, 10f)
        }
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "WORKSHOP SETTINGS", modalCard.x + 28f, modalCard.y + modalCard.h - 40f, 0.46f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "DONE", sheetClose.x + 52f, sheetClose.y + 24f, 0.34f, GameUiPalette.TEXT_ON_ACCENT)

        val items = listOf(
            "SOUND FX" to if (s.soundEnabled) "ON" else "OFF",
            "MUSIC" to if (s.musicEnabled) "ON" else "OFF",
            "HAPTICS" to if (s.hapticsEnabled) "ON" else "OFF",
            "TRAJECTORY" to s.assistMode.label.uppercase(),
            "SNAP GRID" to if (s.snapGridDefault) "ON" else "OFF",
            "REDUCED MOTION" to if (s.reducedMotion) "ON" else "OFF",
            "ABOUT" to "INFO >",
            "RESET STARS" to "CLEAR",
        )
        for (i in items.indices) {
            val r = setRows[i]
            val labelCol = if (i == 7) GameUiPalette.ACCENT_DANGER else GameUiPalette.TEXT_PRIMARY
            val valCol = if (i == 7) GameUiPalette.ACCENT_DANGER else GameUiPalette.ACCENT_PRIMARY
            GameUiPrimitives.drawLeftText(batch, sprites.font, layout, items[i].first, r.x + 14f, r.y + 28f, 0.32f, labelCol)
            GameUiPrimitives.drawRightText(batch, sprites.font, layout, items[i].second, r.x + r.w - 14f, r.y + 28f, 0.32f, valCol)
        }
        batch.end()
    }

    private fun layoutResetConfirm() {
        val cw = 420f
        val ch = 220f
        val cx = (worldW - cw) * 0.5f
        val cy = (worldH - ch) * 0.5f
        modalCard.set(cx, cy, cw, ch)
        modalBtn1.set(cx + 28f, cy + 28f, 174f, 52f) // Cancel (safe default)
        modalBtn2.set(cx + 218f, cy + 28f, 174f, 52f) // Confirm reset
    }

    private fun renderResetConfirmSheet(batch: SpriteBatch, shapes: ShapeRenderer) {
        layoutResetConfirm()
        GameUiPrimitives.drawModalBackdropAndCard(shapes, 0f, 0f, worldW, worldH, modalCard, GameUiPalette.ACCENT_DANGER)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, modalBtn1, GameUiPalette.ACCENT_PRIMARY, null, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, modalBtn2, GameUiPalette.ACCENT_DANGER, null, 10f)
        shapes.end()

        batch.begin()
        val cx = modalCard.x + modalCard.w * 0.5f
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "RESET CAMPAIGN STARS?", cx, modalCard.y + 168f, 0.40f, GameUiPalette.ACCENT_DANGER)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "Clears all puzzle star records.", cx, modalCard.y + 124f, 0.30f, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "CANCEL", modalBtn1.x + 87f, modalBtn1.y + 26f, 0.36f, GameUiPalette.TEXT_ON_ACCENT)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "RESET", modalBtn2.x + 87f, modalBtn2.y + 26f, 0.36f, GameUiPalette.TEXT_ON_ACCENT)
        batch.end()
    }

    private fun layoutAboutSheet() {
        val cw = 500f
        val ch = 390f
        val cx = (worldW - cw) * 0.5f
        val cy = (worldH - ch) * 0.5f
        modalCard.set(cx, cy, cw, ch)
        modalBtn1.set(cx + 40f, cy + 92f, 200f, 48f)
        modalBtn2.set(cx + 260f, cy + 92f, 200f, 48f)
        sheetClose.set(cx + 150f, cy + 24f, 200f, 48f)
    }

    private fun renderAboutSheet(batch: SpriteBatch, shapes: ShapeRenderer) {
        layoutAboutSheet()
        GameUiPrimitives.drawModalBackdropAndCard(shapes, 0f, 0f, worldW, worldH, modalCard, GameUiPalette.ACCENT_WARN)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, modalBtn1, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, modalBtn2, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, sheetClose, GameUiPalette.ACCENT_PRIMARY, null, 12f)
        shapes.end()

        batch.begin()
        val logo = sprites.happyPuppyLogo
        val lw = 88f
        val lh = lw * (logo.height.toFloat() / logo.width.toFloat())
        val cx = modalCard.x + modalCard.w * 0.5f
        batch.draw(logo, cx - lw * 0.5f, modalCard.y + 292f, lw, lh)

        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "CONTRAPTION WORKS", cx, modalCard.y + 264f, 0.46f, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "v${buildInfo.versionName} (${buildInfo.versionCode})  |  MIT LICENSE", cx, modalCard.y + 224f, 0.30f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "Offline-first - No data collected", cx, modalCard.y + 188f, 0.30f, GameUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "HappyPuppyApps", cx, modalCard.y + 158f, 0.28f, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "PRIVACY POLICY", modalBtn1.x + 100f, modalBtn1.y + 24f, 0.30f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "RATE ON PLAY", modalBtn2.x + 100f, modalBtn2.y + 24f, 0.30f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "CLOSE", cx, sheetClose.y + 24f, 0.36f, GameUiPalette.TEXT_ON_ACCENT)
        batch.end()
    }

    private fun layoutSandboxEnvSheet() {
        val cw = 760f
        val ch = 440f
        val cx = (worldW - cw) * 0.5f
        val cy = (worldH - ch) * 0.5f
        modalCard.set(cx, cy, cw, ch)
        sheetClose.set(cx + cw - 124f, cy + ch - 60f, 104f, 48f)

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
        GameUiPrimitives.drawButtonFilled(shapes, sheetClose, GameUiPalette.ACCENT_PRIMARY, null, 10f)
        for (i in GravityPreset.entries.indices) {
            val active = engine.editor.gravity == GravityPreset.entries[i]
            GameUiPrimitives.drawButtonFilled(shapes, envGravBtns[i], if (active) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 8f)
        }
        for (i in AirPressurePreset.entries.indices) {
            val active = engine.editor.airPressure == AirPressurePreset.entries[i]
            GameUiPrimitives.drawButtonFilled(shapes, envAirBtns[i], if (active) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 8f)
        }
        for (i in BackdropTheme.entries.indices) {
            val active = engine.editor.backdrop == BackdropTheme.entries[i]
            GameUiPrimitives.drawButtonFilled(shapes, envBgBtns[i], if (active) GameUiPalette.ACCENT_WARN else GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 8f)
        }
        for (i in 0 until 3) {
            GameUiPrimitives.drawButtonFilled(shapes, envTemplateBtns[i], GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_SUCCESS, 8f)
        }
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "SANDBOX ENVIRONMENT", modalCard.x + 28f, modalCard.y + modalCard.h - 36f, 0.44f, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "DONE", sheetClose.x + 52f, sheetClose.y + 24f, 0.34f, GameUiPalette.TEXT_ON_ACCENT)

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
        val bgShort = listOf("WOOD", "CLOCK", "ATTIC", "LAB", "LUNAR")
        for (i in BackdropTheme.entries.indices) {
            val active = engine.editor.backdrop == BackdropTheme.entries[i]
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, bgShort[i], envBgBtns[i].x + 65f, envBgBtns[i].y + 24f, 0.30f, if (active) GameUiPalette.TEXT_ON_ACCENT else GameUiPalette.TEXT_PRIMARY)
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
        sheetClose.set(cx + cw - 124f, cy + ch - 60f, 104f, 48f)
        for (i in 0 until 6) {
            val y = cy + ch - 130f - i * 54f
            slotSaveBtns[i].set(cx + cw - 244f, y, 100f, 48f)
            slotLoadBtns[i].set(cx + cw - 132f, y, 100f, 48f)
        }
    }

    private fun renderSandboxSlotsSheet(batch: SpriteBatch, shapes: ShapeRenderer, progress: PersistedProgress) {
        layoutSandboxSlotsSheet()
        GameUiPrimitives.drawModalBackdropAndCard(shapes, 0f, 0f, worldW, worldH, modalCard, GameUiPalette.ACCENT_SUCCESS)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, sheetClose, GameUiPalette.ACCENT_PRIMARY, null, 10f)
        for (i in 0 until 6) {
            val slot = progress.sandboxSlots[i]
            GameUiPrimitives.drawRoundedRectFilled(shapes, modalCard.x + 28f, slotSaveBtns[i].y, 388f, 48f, 8f, GameUiPalette.SURFACE_ELEVATED)
            GameUiPrimitives.drawButtonFilled(shapes, slotSaveBtns[i], GameUiPalette.ACCENT_WARN, null, 8f)
            GameUiPrimitives.drawButtonFilled(
                shapes, slotLoadBtns[i],
                if (slot.hasData) GameUiPalette.ACCENT_SUCCESS else GameUiPalette.BG_CANVAS,
                GameUiPalette.BORDER_SUBTLE, 8f,
            )
        }
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "SANDBOX SAVE SLOTS", modalCard.x + 28f, modalCard.y + modalCard.h - 36f, 0.44f, GameUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "DONE", sheetClose.x + 52f, sheetClose.y + 24f, 0.34f, GameUiPalette.TEXT_ON_ACCENT)
        for (i in 0 until 6) {
            val slot = progress.sandboxSlots[i]
            val cy = slotSaveBtns[i].y + 24f
            val info = if (slot.hasData) "${slot.name} (${slot.blueprint?.parts?.size ?: 0} parts)" else "Slot ${i + 1} (Empty)"
            GameUiPrimitives.drawLeftText(batch, sprites.font, layout, info, modalCard.x + 42f, cy, 0.30f, GameUiPalette.TEXT_PRIMARY)
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "SAVE", slotSaveBtns[i].x + 50f, cy, 0.30f, GameUiPalette.TEXT_ON_ACCENT)
            GameUiPrimitives.drawCenteredText(
                batch, sprites.font, layout, "LOAD", slotLoadBtns[i].x + 50f, cy, 0.30f,
                if (slot.hasData) GameUiPalette.TEXT_ON_ACCENT else GameUiPalette.TEXT_SECONDARY,
            )
        }
        batch.end()
    }
}
