package com.happypuppy.gizmoworks

import com.badlogic.gdx.ApplicationAdapter
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.utils.viewport.ExtendViewport
import com.happypuppy.gizmoworks.audio.WorkshopAudioController
import com.happypuppy.gizmoworks.data.GameRepository
import com.happypuppy.gizmoworks.input.WorkshopInputController
import com.happypuppy.gizmoworks.render.ContraptionRenderer
import com.happypuppy.gizmoworks.render.WorkshopSprites
import com.happypuppy.gizmoworks.sim.ContraptionEngine
import com.happypuppy.gizmoworks.sim.GamePhase
import com.happypuppy.gizmoworks.sim.SimEvent
import com.happypuppy.gizmoworks.sim.WorkshopConstants
import com.happypuppy.gizmoworks.ui.ActiveSheet
import com.happypuppy.gizmoworks.ui.AppBuildInfo
import com.happypuppy.gizmoworks.ui.SafeInsets
import com.happypuppy.gizmoworks.ui.StartupSplashController
import com.happypuppy.gizmoworks.ui.WorkshopHudAndModals

/**
 * Thin libGDX ApplicationAdapter coordinating ExtendViewport(960, 540),
 * pure-Kotlin 60 Hz contraption engine, renderers, input, audio, and lifecycle.
 */
class GizmoWorksGdxGame(
    private val buildInfo: AppBuildInfo,
    private val onRateApp: () -> Unit = {},
    private val onOpenPrivacy: () -> Unit = {},
    private val onFirstFrameRendered: () -> Unit = {},
) : ApplicationAdapter() {

    private lateinit var worldCam: OrthographicCamera
    private lateinit var worldViewport: ExtendViewport
    private lateinit var uiCam: OrthographicCamera
    private lateinit var uiViewport: ExtendViewport

    private lateinit var batch: SpriteBatch
    private lateinit var shapes: ShapeRenderer

    private lateinit var repository: GameRepository
    private lateinit var sprites: WorkshopSprites
    private lateinit var renderer: ContraptionRenderer
    private lateinit var audio: WorkshopAudioController
    private lateinit var engine: ContraptionEngine
    private lateinit var hudAndModals: WorkshopHudAndModals
    private lateinit var inputController: WorkshopInputController

    private val splashController = StartupSplashController()
    private val frameEvents = ArrayList<SimEvent>(16)
    private val safeInsetsPxBuf = IntArray(4)
    private var lastInsetLeftPx: Int = -1
    private var lastInsetRightPx: Int = -1
    private var lastInsetTopPx: Int = -1
    private var lastInsetBottomPx: Int = -1
    private var lastScreenW: Int = 0
    private var lastScreenH: Int = 0
    private var currentSafeInsets: SafeInsets = SafeInsets.ZERO
    private var firstFrameNotified = false

    override fun create() {
        worldCam = OrthographicCamera()
        worldViewport = ExtendViewport(WorkshopConstants.VIRTUAL_W, WorkshopConstants.VIRTUAL_H, worldCam)
        uiCam = OrthographicCamera()
        uiViewport = ExtendViewport(WorkshopConstants.VIRTUAL_W, WorkshopConstants.VIRTUAL_H, uiCam)

        batch = SpriteBatch()
        shapes = ShapeRenderer()

        repository = GameRepository()
        val initialProgress = repository.loadProgress()

        sprites = WorkshopSprites()
        renderer = ContraptionRenderer(sprites)
        audio = WorkshopAudioController()
        engine = ContraptionEngine(initialProgress)

        hudAndModals = WorkshopHudAndModals(
            sprites = sprites,
            buildInfo = buildInfo,
            engine = engine,
            onSaveSettings = { newSettings ->
                engine.progress = repository.saveSettings(engine.progress, newSettings)
            },
            onResetCampaign = {
                engine.progress = repository.resetCampaignProgress(engine.progress)
            },
            onSaveSandboxSlot = { slotIdx, name, bp ->
                engine.progress = repository.saveSandboxSlot(engine.progress, slotIdx, name, bp)
            },
            onSkipSplash = {
                splashController.skip()
                engine.completeIntro()
            },
            onUiClick = {
                audio.playUiClick(engine.progress.settings)
            },
            onPlaySfx = { id ->
                audio.playSfx(id, engine.progress.settings)
            },
            onRateApp = onRateApp,
            onOpenPrivacy = onOpenPrivacy,
        )

        inputController = WorkshopInputController(
            uiViewport = uiViewport,
            worldViewport = worldViewport,
            worldCam = worldCam,
            engine = engine,
            hudAndModals = hudAndModals,
            onPlaySound = { id -> audio.playSfx(id, engine.progress.settings) },
            onBackPressed = ::handleBackKey,
        )

        Gdx.input.inputProcessor = inputController
        Gdx.input.setCatchKey(Input.Keys.BACK, true)
    }

    private fun handleBackKey() {
        when {
            hudAndModals.activeSheet != ActiveSheet.NONE -> hudAndModals.closeSheet()
            engine.phase == GamePhase.CHAPTER_SELECT -> engine.returnToTitle()
            engine.phase == GamePhase.EDITING ||
                engine.phase == GamePhase.SIMULATING ||
                engine.phase == GamePhase.SANDBOX_EDIT ||
                engine.phase == GamePhase.SANDBOX_RUN -> {
                engine.pauseGame()
                audio.stopAllLoops()
            }
            engine.phase == GamePhase.PAUSED -> engine.resumeGame()
            engine.phase == GamePhase.PUZZLE_SOLVED -> engine.openChapterSelect()
            else -> Unit
        }
    }

    override fun resize(width: Int, height: Int) {
        lastScreenW = width
        lastScreenH = height
        worldViewport.update(width, height, true)
        uiViewport.update(width, height, true)
        syncSafeInsetsIfChanged(force = true)
        inputController.resetCameraFit()
    }

    private fun syncSafeInsetsIfChanged(force: Boolean) {
        buildInfo.readSafeInsetsPx(safeInsetsPxBuf)
        val l = safeInsetsPxBuf[0]
        val r = safeInsetsPxBuf[1]
        val t = safeInsetsPxBuf[2]
        val b = safeInsetsPxBuf[3]
        if (!force &&
            l == lastInsetLeftPx &&
            r == lastInsetRightPx &&
            t == lastInsetTopPx &&
            b == lastInsetBottomPx
        ) {
            return
        }
        lastInsetLeftPx = l
        lastInsetRightPx = r
        lastInsetTopPx = t
        lastInsetBottomPx = b

        val sw = lastScreenW.coerceAtLeast(1).toFloat()
        val sh = lastScreenH.coerceAtLeast(1).toFloat()
        val uxPerPx = uiViewport.worldWidth / sw
        val uyPerPx = uiViewport.worldHeight / sh
        currentSafeInsets = SafeInsets(
            left = (l * uxPerPx).coerceIn(0f, uiViewport.worldWidth * 0.25f),
            right = (r * uxPerPx).coerceIn(0f, uiViewport.worldWidth * 0.25f),
            top = (t * uyPerPx).coerceIn(0f, uiViewport.worldHeight * 0.20f),
            bottom = (b * uyPerPx).coerceIn(0f, uiViewport.worldHeight * 0.20f),
        )
        hudAndModals.updateLayout(uiViewport.worldWidth, uiViewport.worldHeight, currentSafeInsets)
        if (!force && inputController.cameraZoom <= 1.02f) {
            inputController.resetCameraFit()
        }
    }

    override fun render() {
        syncSafeInsetsIfChanged(force = false)
        val rawDt = Gdx.graphics.deltaTime.coerceIn(0f, 0.05f)
        val settings = engine.progress.settings
        val reducedMotion = settings.reducedMotion || buildInfo.systemReducedMotionProvider()

        if (engine.phase == GamePhase.INTRO) {
            splashController.step(rawDt, reducedMotion)
            if (!splashController.isActive) {
                engine.completeIntro()
            }
        }

        val prevPhase = engine.phase
        engine.update(rawDt)

        if (engine.phase != prevPhase && engine.phase == GamePhase.PUZZLE_SOLVED) {
            repository.saveProgress(engine.progress)
        }

        frameEvents.clear()
        engine.drainEvents(frameEvents)
        renderer.consumeEvents(frameEvents, engine, reducedMotion)
        renderer.stepVisuals(rawDt, engine, reducedMotion)
        hudAndModals.stepAnimation(rawDt)

        audio.handleEvents(frameEvents, settings, reducedMotion)
        audio.updateLoopsAndMusic(
            phase = engine.phase,
            motorActive = engine.hasActiveMotorOrWheelLoop(),
            fanActive = engine.hasActiveFanLoop(),
            settings = settings,
        )

        Gdx.gl.glClearColor(0.043f, 0.063f, 0.125f, 1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT)

        // 1. World space pass (supports 2-finger pinch-zoom & pan)
        worldCam.update()
        batch.projectionMatrix = worldCam.combined
        shapes.projectionMatrix = worldCam.combined
        val visW = worldViewport.worldWidth * worldCam.zoom
        val visH = worldViewport.worldHeight * worldCam.zoom
        val leftX = worldCam.position.x - visW * 0.5f
        val bottomY = worldCam.position.y - visH * 0.5f
        renderer.renderWorld(
            batch = batch,
            shapes = shapes,
            engine = engine,
            leftX = leftX,
            bottomY = bottomY,
            worldW = visW,
            worldH = visH,
            dragAnchorX = inputController.dragAnchorWorldX,
            dragAnchorY = inputController.dragAnchorWorldY,
            rubberBandX = inputController.rubberBandWorldX,
            rubberBandY = inputController.rubberBandWorldY,
            reducedMotion = reducedMotion,
        )

        // 2. UI / HUD / Modal overlay pass
        uiCam.position.set(uiViewport.worldWidth * 0.5f, uiViewport.worldHeight * 0.5f, 0f)
        uiCam.update()
        batch.projectionMatrix = uiCam.combined
        shapes.projectionMatrix = uiCam.combined
        hudAndModals.renderHudAndOverlays(
            batch = batch,
            shapes = shapes,
            splash = splashController,
            progress = engine.progress,
        )

        if (!firstFrameNotified) {
            firstFrameNotified = true
            onFirstFrameRendered()
        }
    }

    override fun pause() {
        inputController.clearActivePointers()
        engine.pauseGame()
        audio.stopAllLoopsAndMusic()
        repository.saveProgress(engine.progress)
    }

    override fun dispose() {
        repository.saveProgress(engine.progress)
        audio.dispose()
        sprites.dispose()
        batch.dispose()
        shapes.dispose()
    }
}
