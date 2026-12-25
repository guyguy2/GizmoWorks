package com.happypuppy.gizmoworks.render

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.Texture.TextureFilter
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.happypuppy.gizmoworks.sim.BackdropTheme
import com.happypuppy.gizmoworks.sim.PartType

/**
 * Centralized GPU texture & bitmap font loader with deterministic dispose().
 * Uses Nearest filtering for crisp 16-bit pixel-art sprites, backdrops, and UI icons.
 */
class WorkshopSprites {
    val font: BitmapFont = BitmapFont(Gdx.files.internal("fonts/arcade_ui.fnt")).apply {
        region.texture.setFilter(TextureFilter.Linear, TextureFilter.Linear)
        setUseIntegerPositions(false)
    }

    val happyPuppyLogo: Texture = loadSmoothTex("images/happy_puppy_logo.png")

    val backdrops: Map<BackdropTheme, Texture> = mapOf(
        BackdropTheme.WOOD to loadPixelTex("sprites/bg_workshop_wood.png"),
        BackdropTheme.CLOCKWORK to loadPixelTex("sprites/bg_workshop_clockwork.png"),
        BackdropTheme.ATTIC to loadPixelTex("sprites/bg_workshop_attic.png"),
        BackdropTheme.LAB to loadPixelTex("sprites/bg_workshop_lab.png"),
        BackdropTheme.LUNAR to loadPixelTex("sprites/bg_workshop_lunar.png"),
    )

    // 16-bit Interactive Part, Terrain Prop, and FX sprites
    val tennisBall: Texture = loadPixelTex("sprites/part_tennis_ball.png")
    val basketball: Texture = loadPixelTex("sprites/part_basketball.png")
    val bowlingBall: Texture = loadPixelTex("sprites/part_bowling_ball.png")
    val balloon: Texture = loadPixelTex("sprites/part_balloon.png")
    val fxBalloonPop1: Texture = loadPixelTex("sprites/fx_balloon_pop_1.png")
    val fxBalloonPop2: Texture = loadPixelTex("sprites/fx_balloon_pop_2.png")

    val woodPlank: Texture = loadPixelTex("sprites/part_wood_plank.png")
    val conveyorFrame: Texture = loadPixelTex("sprites/part_conveyor_frame.png")
    val trampoline: Texture = loadPixelTex("sprites/part_trampoline.png")
    val seesawPlank: Texture = loadPixelTex("sprites/part_seesaw_plank.png")
    val seesawFulcrum: Texture = loadPixelTex("sprites/part_seesaw_fulcrum.png")
    val domino: Texture = loadPixelTex("sprites/part_domino.png")
    val woodCrate: Texture = loadPixelTex("sprites/part_wood_crate.png")
    val fxCrateSplinter: Texture = loadPixelTex("sprites/fx_crate_splinter.png")

    val pulley: Texture = loadPixelTex("sprites/part_pulley.png")
    val brassGear: Texture = loadPixelTex("sprites/part_brass_gear.png")
    val electricMotor: Texture = loadPixelTex("sprites/part_electric_motor.png")
    val hamsterCage: Texture = loadPixelTex("sprites/part_hamster_cage.png")
    val hamsterRunner1: Texture = loadPixelTex("sprites/part_hamster_runner_1.png")
    val hamsterRunner2: Texture = loadPixelTex("sprites/part_hamster_runner_2.png")

    val electricFan: Texture = loadPixelTex("sprites/part_electric_fan.png")
    val fanBlades: Texture = loadPixelTex("sprites/part_fan_blades.png")
    val bellows: Texture = loadPixelTex("sprites/part_bellows.png")
    val boxingGlove: Texture = loadPixelTex("sprites/part_boxing_glove.png")
    val scissorsOpen: Texture = loadPixelTex("sprites/part_scissors_open.png")
    val scissorsShut: Texture = loadPixelTex("sprites/part_scissors_shut.png")
    val candle: Texture = loadPixelTex("sprites/part_candle.png")
    val fxFlame1: Texture = loadPixelTex("sprites/fx_flame_1.png")
    val fxFlame2: Texture = loadPixelTex("sprites/fx_flame_2.png")
    val bottleRocket: Texture = loadPixelTex("sprites/part_bottle_rocket.png")

    val goalBasket: Texture = loadPixelTex("sprites/part_goal_basket.png")
    val wallSwitch: Texture = loadPixelTex("sprites/part_wall_switch.png")
    val workshopLampOff: Texture = loadPixelTex("sprites/part_workshop_lamp_off.png")
    val workshopLampOn: Texture = loadPixelTex("sprites/part_workshop_lamp_on.png")
    val steelWall: Texture = loadPixelTex("sprites/prop_steel_wall.png")
    val spikeStrip: Texture = loadPixelTex("sprites/prop_spike_strip.png")

    // 16-bit Pixel-Art UI Icons (white alpha masks tinted dynamically by GameUiPalette)
    val icPlay: Texture = loadPixelTex("sprites/ic_play.png")
    val icStop: Texture = loadPixelTex("sprites/ic_stop.png")
    val icPause: Texture = loadPixelTex("sprites/ic_pause.png")
    val icUndo: Texture = loadPixelTex("sprites/ic_undo.png")
    val icRedo: Texture = loadPixelTex("sprites/ic_redo.png")
    val icGrid: Texture = loadPixelTex("sprites/ic_grid.png")
    val icFit: Texture = loadPixelTex("sprites/ic_fit.png")
    val icHint: Texture = loadPixelTex("sprites/ic_hint.png")
    val icBlueprint: Texture = loadPixelTex("sprites/ic_blueprint.png")
    val icEnv: Texture = loadPixelTex("sprites/ic_env.png")
    val icSlots: Texture = loadPixelTex("sprites/ic_slots.png")
    val icLoad: Texture = loadPixelTex("sprites/ic_load.png")
    val icSpeed: Texture = loadPixelTex("sprites/ic_speed.png")
    val icRotCcw: Texture = loadPixelTex("sprites/ic_rot_ccw.png")
    val icRotCw: Texture = loadPixelTex("sprites/ic_rot_cw.png")
    val icFlip: Texture = loadPixelTex("sprites/ic_flip.png")
    val icArrowLeft: Texture = loadPixelTex("sprites/ic_arrow_left.png")
    val icArrowRight: Texture = loadPixelTex("sprites/ic_arrow_right.png")
    val icArrowUp: Texture = loadPixelTex("sprites/ic_arrow_up.png")
    val icArrowDown: Texture = loadPixelTex("sprites/ic_arrow_down.png")
    val icLink: Texture = loadPixelTex("sprites/ic_link.png")
    val icDelete: Texture = loadPixelTex("sprites/ic_delete.png")
    val icSettings: Texture = loadPixelTex("sprites/ic_settings.png")
    val icHelp: Texture = loadPixelTex("sprites/ic_help.png")
    val icInfo: Texture = loadPixelTex("sprites/ic_info.png")
    val icHome: Texture = loadPixelTex("sprites/ic_home.png")
    val icBack: Texture = loadPixelTex("sprites/ic_back.png")
    val icNext: Texture = loadPixelTex("sprites/ic_next.png")
    val icReset: Texture = loadPixelTex("sprites/ic_reset.png")
    val icChapters: Texture = loadPixelTex("sprites/ic_chapters.png")
    val icClose: Texture = loadPixelTex("sprites/ic_close.png")
    val icCheck: Texture = loadPixelTex("sprites/ic_check.png")
    val icWrench: Texture = loadPixelTex("sprites/ic_wrench.png")
    val icStarFilled: Texture = loadPixelTex("sprites/ic_star_filled.png")
    val icStarEmpty: Texture = loadPixelTex("sprites/ic_star_empty.png")
    val icSoundOn: Texture = loadPixelTex("sprites/ic_sound_on.png")
    val icSoundOff: Texture = loadPixelTex("sprites/ic_sound_off.png")
    val icMusic: Texture = loadPixelTex("sprites/ic_music.png")
    val icMusicOff: Texture = loadPixelTex("sprites/ic_music_off.png")
    val icHaptics: Texture = loadPixelTex("sprites/ic_haptics.png")
    val icToolbox: Texture = loadPixelTex("sprites/ic_toolbox.png")
    val icTrajectory: Texture = loadPixelTex("sprites/ic_trajectory.png")
    val icMotion: Texture = loadPixelTex("sprites/ic_motion.png")

    private val allTextures: List<Texture> = buildList {
        add(happyPuppyLogo)
        addAll(backdrops.values)
        addAll(
            listOf(
                tennisBall, basketball, bowlingBall, balloon, fxBalloonPop1, fxBalloonPop2,
                woodPlank, conveyorFrame, trampoline, seesawPlank, seesawFulcrum, domino,
                woodCrate, fxCrateSplinter, pulley, brassGear, electricMotor, hamsterCage,
                hamsterRunner1, hamsterRunner2, electricFan, fanBlades, bellows, boxingGlove,
                scissorsOpen, scissorsShut, candle, fxFlame1, fxFlame2, bottleRocket,
                goalBasket, wallSwitch, workshopLampOff, workshopLampOn, steelWall, spikeStrip,
                icPlay, icStop, icPause, icUndo, icRedo, icGrid, icFit, icHint, icBlueprint,
                icEnv, icSlots, icLoad, icSpeed, icRotCcw, icRotCw, icFlip, icArrowLeft,
                icArrowRight, icArrowUp, icArrowDown, icLink, icDelete, icSettings, icHelp,
                icInfo, icHome, icBack, icNext, icReset, icChapters, icClose, icCheck,
                icWrench, icStarFilled, icStarEmpty, icSoundOn, icSoundOff, icMusic, icMusicOff,
                icHaptics, icToolbox, icTrajectory, icMotion,
            )
        )
    }

    fun iconFor(type: PartType): Texture = when (type) {
        PartType.TENNIS_BALL -> tennisBall
        PartType.BASKETBALL -> basketball
        PartType.BOWLING_BALL -> bowlingBall
        PartType.BALLOON -> balloon
        PartType.WOOD_PLANK -> woodPlank
        PartType.CONVEYOR_BELT -> conveyorFrame
        PartType.TRAMPOLINE -> trampoline
        PartType.SEESAW -> seesawPlank
        PartType.DOMINO -> domino
        PartType.WOOD_CRATE -> woodCrate
        PartType.ROPE -> pulley
        PartType.PULLEY -> pulley
        PartType.FAN_BELT -> brassGear
        PartType.BRASS_GEAR -> brassGear
        PartType.ELECTRIC_MOTOR -> electricMotor
        PartType.HAMSTER_WHEEL -> hamsterCage
        PartType.ELECTRIC_FAN -> electricFan
        PartType.BELLOWS -> bellows
        PartType.BOXING_GLOVE -> boxingGlove
        PartType.SCISSORS -> scissorsOpen
        PartType.CANDLE -> candle
        PartType.BOTTLE_ROCKET -> bottleRocket
        PartType.GOAL_BASKET -> goalBasket
        PartType.WALL_SWITCH -> wallSwitch
        PartType.WORKSHOP_LAMP -> workshopLampOn
        PartType.STEEL_WALL -> steelWall
        PartType.SPIKE_STRIP -> spikeStrip
    }

    private fun loadPixelTex(path: String): Texture =
        Texture(Gdx.files.internal(path)).apply {
            setFilter(TextureFilter.Nearest, TextureFilter.Nearest)
        }

    private fun loadSmoothTex(path: String): Texture =
        Texture(Gdx.files.internal(path)).apply {
            setFilter(TextureFilter.Linear, TextureFilter.Linear)
        }

    fun dispose() {
        font.dispose()
        for (t in allTextures) {
            t.dispose()
        }
    }
}
