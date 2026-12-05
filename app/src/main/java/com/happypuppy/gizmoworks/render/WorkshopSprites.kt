package com.happypuppy.gizmoworks.render

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.Texture.TextureFilter
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.happypuppy.gizmoworks.sim.BackdropTheme
import com.happypuppy.gizmoworks.sim.PartType

/**
 * Centralized GPU texture & bitmap font loader with deterministic dispose().
 */
class WorkshopSprites {
    val font: BitmapFont = BitmapFont(Gdx.files.internal("fonts/arcade_ui.fnt")).apply {
        region.texture.setFilter(TextureFilter.Linear, TextureFilter.Linear)
        setUseIntegerPositions(false)
    }

    val happyPuppyLogo: Texture = loadTex("images/happy_puppy_logo.png")

    val backdrops: Map<BackdropTheme, Texture> = mapOf(
        BackdropTheme.WOOD to loadTex("sprites/bg_workshop_wood.png"),
        BackdropTheme.CLOCKWORK to loadTex("sprites/bg_workshop_clockwork.png"),
        BackdropTheme.ATTIC to loadTex("sprites/bg_workshop_attic.png"),
        BackdropTheme.LAB to loadTex("sprites/bg_workshop_lab.png"),
        BackdropTheme.LUNAR to loadTex("sprites/bg_workshop_lunar.png"),
    )

    val tennisBall: Texture = loadTex("sprites/part_tennis_ball.png")
    val basketball: Texture = loadTex("sprites/part_basketball.png")
    val bowlingBall: Texture = loadTex("sprites/part_bowling_ball.png")
    val balloon: Texture = loadTex("sprites/part_balloon.png")
    val fxBalloonPop1: Texture = loadTex("sprites/fx_balloon_pop_1.png")
    val fxBalloonPop2: Texture = loadTex("sprites/fx_balloon_pop_2.png")

    val woodPlank: Texture = loadTex("sprites/part_wood_plank.png")
    val conveyorFrame: Texture = loadTex("sprites/part_conveyor_frame.png")
    val trampoline: Texture = loadTex("sprites/part_trampoline.png")
    val seesawPlank: Texture = loadTex("sprites/part_seesaw_plank.png")
    val seesawFulcrum: Texture = loadTex("sprites/part_seesaw_fulcrum.png")
    val domino: Texture = loadTex("sprites/part_domino.png")
    val woodCrate: Texture = loadTex("sprites/part_wood_crate.png")
    val fxCrateSplinter: Texture = loadTex("sprites/fx_crate_splinter.png")

    val pulley: Texture = loadTex("sprites/part_pulley.png")
    val brassGear: Texture = loadTex("sprites/part_brass_gear.png")
    val electricMotor: Texture = loadTex("sprites/part_electric_motor.png")
    val hamsterCage: Texture = loadTex("sprites/part_hamster_cage.png")
    val hamsterRunner1: Texture = loadTex("sprites/part_hamster_runner_1.png")
    val hamsterRunner2: Texture = loadTex("sprites/part_hamster_runner_2.png")

    val electricFan: Texture = loadTex("sprites/part_electric_fan.png")
    val fanBlades: Texture = loadTex("sprites/part_fan_blades.png")
    val bellows: Texture = loadTex("sprites/part_bellows.png")
    val boxingGlove: Texture = loadTex("sprites/part_boxing_glove.png")
    val scissorsOpen: Texture = loadTex("sprites/part_scissors_open.png")
    val scissorsShut: Texture = loadTex("sprites/part_scissors_shut.png")
    val candle: Texture = loadTex("sprites/part_candle.png")
    val fxFlame1: Texture = loadTex("sprites/fx_flame_1.png")
    val fxFlame2: Texture = loadTex("sprites/fx_flame_2.png")
    val bottleRocket: Texture = loadTex("sprites/part_bottle_rocket.png")

    val goalBasket: Texture = loadTex("sprites/part_goal_basket.png")
    val wallSwitch: Texture = loadTex("sprites/part_wall_switch.png")
    val workshopLampOff: Texture = loadTex("sprites/part_workshop_lamp_off.png")
    val workshopLampOn: Texture = loadTex("sprites/part_workshop_lamp_on.png")
    val steelWall: Texture = loadTex("sprites/prop_steel_wall.png")
    val spikeStrip: Texture = loadTex("sprites/prop_spike_strip.png")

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

    private fun loadTex(path: String): Texture =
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
