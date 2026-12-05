package com.happypuppy.gizmoworks.audio

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.audio.Music
import com.badlogic.gdx.audio.Sound
import com.happypuppy.gizmoworks.sim.GamePhase
import com.happypuppy.gizmoworks.sim.PlayerSettings
import com.happypuppy.gizmoworks.sim.SimEvent

/**
 * Cooldown-throttled workshop SFX, loop channel lifecycle (motor_hum_loop + fan_whir_loop),
 * 3 original music tracks, and reduced-motion-safe haptic feedback.
 */
class WorkshopAudioController {
    private val sounds = HashMap<String, Sound>(26)
    private val lastPlayedMs = HashMap<String, Long>(26)

    private val motorHumLoop: Sound = Gdx.audio.newSound(Gdx.files.internal("sfx/motor_hum_loop.wav"))
    private val fanWhirLoop: Sound = Gdx.audio.newSound(Gdx.files.internal("sfx/fan_whir_loop.wav"))
    private var motorStreamId: Long = -1L
    private var fanStreamId: Long = -1L

    private val titleMusic: Music = loadMusic("music/title_theme.wav")
    private val workshopMusic: Music = loadMusic("music/workshop_theme.wav")
    private val simMusic: Music = loadMusic("music/sim_run_theme.wav")
    private var activeMusic: Music? = null

    init {
        val sfxNames = listOf(
            "part_pickup", "part_snap", "part_rotate", "part_delete",
            "wire_connect", "lever_play", "lever_stop",
            "bounce_tennis", "bounce_basket", "thud_bowling", "trampoline_boing",
            "domino_clack", "crate_shatter", "balloon_pop", "scissors_snip",
            "glove_boing", "bellows_puff", "switch_click", "lamp_buzz_on",
            "fuse_spark", "rocket_whoosh", "goal_swish", "puzzle_solved", "ui_click",
        )
        for (name in sfxNames) {
            sounds[name] = Gdx.audio.newSound(Gdx.files.internal("sfx/$name.wav"))
        }
    }

    private fun loadMusic(path: String): Music =
        Gdx.audio.newMusic(Gdx.files.internal(path)).apply {
            isLooping = true
            volume = 0.55f
        }

    fun playSfx(id: String, settings: PlayerSettings, volume: Float = 0.85f) {
        if (!settings.soundEnabled) return
        val sound = sounds[id] ?: return
        val now = System.currentTimeMillis()
        val prev = lastPlayedMs[id] ?: 0L
        if (now - prev < SFX_COOLDOWN_MS) return
        lastPlayedMs[id] = now
        sound.play(volume.coerceIn(0f, 1f))
    }

    fun playUiClick(settings: PlayerSettings) {
        playSfx("ui_click", settings, 0.72f)
    }

    fun handleEvents(events: List<SimEvent>, settings: PlayerSettings, reducedMotion: Boolean) {
        for (ev in events) {
            when (ev) {
                is SimEvent.SoundFx -> playSfx(ev.id, settings)
                SimEvent.HapticLight -> if (settings.hapticsEnabled && !reducedMotion) {
                    Gdx.input.vibrate(14)
                }
                SimEvent.HapticMedium -> if (settings.hapticsEnabled && !reducedMotion) {
                    Gdx.input.vibrate(28)
                }
                is SimEvent.BurstFx, is SimEvent.PuzzleWon -> Unit
            }
        }
    }

    fun updateLoopsAndMusic(
        phase: GamePhase,
        motorActive: Boolean,
        fanActive: Boolean,
        settings: PlayerSettings,
    ) {
        // 1. Mechanical loops active only while simulating
        val canLoop = settings.soundEnabled && (phase == GamePhase.SIMULATING || phase == GamePhase.SANDBOX_RUN)
        if (canLoop && motorActive) {
            if (motorStreamId < 0L) {
                motorStreamId = motorHumLoop.loop(0.45f)
            }
        } else if (motorStreamId >= 0L) {
            motorHumLoop.stop(motorStreamId)
            motorStreamId = -1L
        }

        if (canLoop && fanActive) {
            if (fanStreamId < 0L) {
                fanStreamId = fanWhirLoop.loop(0.42f)
            }
        } else if (fanStreamId >= 0L) {
            fanWhirLoop.stop(fanStreamId)
            fanStreamId = -1L
        }

        // 2. Music tracks (suppressed during INTRO splash)
        if (!settings.musicEnabled || phase == GamePhase.INTRO) {
            stopMusic()
            return
        }
        val desired: Music? = when (phase) {
            GamePhase.READY, GamePhase.CHAPTER_SELECT -> titleMusic
            GamePhase.EDITING, GamePhase.SANDBOX_EDIT, GamePhase.PUZZLE_SOLVED -> workshopMusic
            GamePhase.SIMULATING, GamePhase.SANDBOX_RUN -> simMusic
            GamePhase.PAUSED -> activeMusic
            GamePhase.INTRO -> null
        }
        if (desired != null && desired !== activeMusic) {
            activeMusic?.pause()
            activeMusic = desired
        }
        if (activeMusic != null && phase != GamePhase.PAUSED && !activeMusic!!.isPlaying) {
            activeMusic!!.play()
        } else if (phase == GamePhase.PAUSED && activeMusic?.isPlaying == true) {
            activeMusic?.pause()
        }
    }

    fun stopAllLoops() {
        if (motorStreamId >= 0L) {
            motorHumLoop.stop(motorStreamId)
            motorStreamId = -1L
        }
        if (fanStreamId >= 0L) {
            fanWhirLoop.stop(fanStreamId)
            fanStreamId = -1L
        }
    }

    fun stopMusic() {
        if (activeMusic?.isPlaying == true) {
            activeMusic?.pause()
        }
    }

    fun stopAllLoopsAndMusic() {
        stopAllLoops()
        stopMusic()
    }

    fun dispose() {
        stopAllLoopsAndMusic()
        for (s in sounds.values) {
            s.dispose()
        }
        motorHumLoop.dispose()
        fanWhirLoop.dispose()
        titleMusic.dispose()
        workshopMusic.dispose()
        simMusic.dispose()
    }

    companion object {
        private const val SFX_COOLDOWN_MS = 45L
    }
}
