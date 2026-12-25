package com.happypuppy.gizmoworks.render

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.happypuppy.gizmoworks.sim.BlueprintPlacement
import com.happypuppy.gizmoworks.sim.ConnectorEdge
import com.happypuppy.gizmoworks.sim.ConnectorGraph
import com.happypuppy.gizmoworks.sim.ConnectorType
import com.happypuppy.gizmoworks.sim.ContraptionEngine
import com.happypuppy.gizmoworks.sim.GamePhase
import com.happypuppy.gizmoworks.sim.PartType
import com.happypuppy.gizmoworks.sim.PlacedPart
import com.happypuppy.gizmoworks.sim.SimEvent
import com.happypuppy.gizmoworks.sim.WorkshopConstants
import com.happypuppy.gizmoworks.ui.GameUiPrimitives
import com.happypuppy.gizmoworks.ui.WorkshopMotionPolicy
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Renders the Contraption Workbench in strict painter's order with zero per-frame allocations:
 * 1. Backdrop + 8u blueprint grid
 * 2. Stage-2 Ghost Hint placements/connectors
 * 3. Connectors (Wires, Fan Belts, Ropes through Pulleys)
 * 4. Parts (Fixed terrain -> Mechanisms/Surfaces -> Dynamic Balls/Floaters -> Pop/Splinter FX)
 * 5. Vector FX (Wind streamlines, rocket exhaust, pooled particles, ASSISTED trajectory arc,
 *    Tap-to-Connect socket highlights, and +44u drag anchor crosshair)
 */
class ContraptionRenderer(
    private val sprites: WorkshopSprites,
) {
    private val backdropRenderer = WorkshopBackdropRenderer(sprites)

    // Pre-allocated particle pool (zero GC in render)
    private data class Particle(
        var active: Boolean = false,
        var x: Float = 0f,
        var y: Float = 0f,
        var vx: Float = 0f,
        var vy: Float = 0f,
        var life: Float = 0f,
        var maxLife: Float = 0.5f,
        var size: Float = 4f,
        val color: Color = Color(1f, 1f, 1f, 1f),
    )

    private val particles = Array(96) { Particle() }
    private val partsById = HashMap<Int, PlacedPart>(48)
    private val compatTargetIds = HashSet<Int>(32)
    private val polyX = FloatArray(16)
    private val polyY = FloatArray(16)

    private var animClock = 0f
    private val tmpColor = Color()
    private val ropeColor = Color(0.87f, 0.72f, 0.44f, 1f)
    private val ropeBurnColor = Color(0.98f, 0.45f, 0.09f, 1f)
    private val beltColor = Color(0.22f, 0.27f, 0.36f, 1f)
    private val beltActiveColor = Color(0.96f, 0.62f, 0.04f, 1f)
    private val wireOffColor = Color(0.39f, 0.45f, 0.55f, 0.9f)
    private val wireOnColor = Color(0.13f, 0.83f, 0.93f, 1f)
    private val ghostColor = Color(0.13f, 0.83f, 0.93f, 0.35f)
    private val selectionRingColor = Color(0.13f, 0.83f, 0.93f, 0.92f)
    private val socketRingColor = Color(0.20f, 0.83f, 0.60f, 0.95f)
    private val windColor = Color(0.58f, 0.88f, 0.98f, 0.32f)
    private val arcColor = Color(0.13f, 0.83f, 0.93f, 0.65f)
    private val crosshairColor = Color(0.13f, 0.83f, 0.93f, 0.90f)

    // Pre-allocated particle palette (zero per-event Color heap allocations)
    private val particleCrateColor = Color(0.72f, 0.48f, 0.25f, 1f)
    private val particleBalloonRed = Color(0.88f, 0.11f, 0.28f, 1f)
    private val particleBalloonYellow = Color(0.98f, 0.80f, 0.08f, 1f)
    private val particleBasketColor = Color(0.20f, 0.83f, 0.60f, 1f)
    private val particleRocketColor = Color(0.96f, 0.62f, 0.04f, 1f)
    private val particleSmokeColor = Color(0.88f, 0.91f, 0.95f, 0.8f)
    private val particleExhaustFire = Color(0.96f, 0.62f, 0.04f, 0.9f)
    private val particleExhaustSmoke = Color(0.85f, 0.88f, 0.92f, 0.7f)

    fun resetPools() {
        for (p in particles) p.active = false
    }

    fun consumeEvents(events: List<SimEvent>, engine: ContraptionEngine, reducedMotion: Boolean = false) {
        if (!WorkshopMotionPolicy.allowParticles(reducedMotion)) return
        for (ev in events) {
            if (ev is SimEvent.BurstFx) {
                val count = when (ev.kind) {
                    "crate_splinter" -> 12
                    "balloon_pop" -> 14
                    "basket_swish" -> 10
                    "rocket_ignition" -> 10
                    else -> 8
                }
                for (i in 0 until count) {
                    val angle = engine.prng.nextFloat() * 2f * PI.toFloat()
                    val speed = 45f + engine.prng.nextFloat() * 140f
                    val col = when (ev.kind) {
                        "crate_splinter" -> particleCrateColor
                        "balloon_pop" -> if (i % 2 == 0) particleBalloonRed else particleBalloonYellow
                        "basket_swish" -> particleBasketColor
                        "rocket_ignition" -> particleRocketColor
                        else -> particleSmokeColor
                    }
                    spawnParticle(
                        x = ev.x,
                        y = ev.y,
                        vx = cos(angle) * speed,
                        vy = sin(angle) * speed,
                        maxLife = 0.35f + engine.prng.nextFloat() * 0.3f,
                        size = 3.5f + engine.prng.nextFloat() * 3.5f,
                        color = col,
                    )
                }
            }
        }
    }

    fun stepVisuals(dt: Float, engine: ContraptionEngine, reducedMotion: Boolean = false) {
        if (!reducedMotion) {
            animClock += dt
        }
        if (!WorkshopMotionPolicy.allowParticles(reducedMotion)) {
            resetPools()
            return
        }
        for (p in particles) {
            if (!p.active) continue
            p.life += dt
            if (p.life >= p.maxLife) {
                p.active = false
            } else {
                p.x += p.vx * dt
                p.y += p.vy * dt
                p.vy -= 220f * dt
            }
        }

        // Emit subtle rocket exhaust smoke during active thrust
        if (engine.isSimulatingOrSolved()) {
            for (part in engine.simParts) {
                if (part.alive && part.type == PartType.BOTTLE_ROCKET && part.ignited && part.activeTimer > 0f) {
                    val rad = (part.angleDeg + 90f) * (PI.toFloat() / 180f)
                    val tailX = part.x - cos(rad) * 20f
                    val tailY = part.y - sin(rad) * 20f
                    spawnParticle(
                        x = tailX + (engine.prng.nextFloat() - 0.5f) * 6f,
                        y = tailY + (engine.prng.nextFloat() - 0.5f) * 6f,
                        vx = -cos(rad) * (90f + engine.prng.nextFloat() * 60f),
                        vy = -sin(rad) * (90f + engine.prng.nextFloat() * 60f),
                        maxLife = 0.26f,
                        size = 4f,
                        color = if (engine.prng.nextFloat() > 0.4f) particleExhaustFire else particleExhaustSmoke,
                    )
                }
            }
        }
    }

    private fun spawnParticle(
        x: Float,
        y: Float,
        vx: Float,
        vy: Float,
        maxLife: Float,
        size: Float,
        color: Color,
    ) {
        for (p in particles) {
            if (!p.active) {
                p.active = true
                p.x = x
                p.y = y
                p.vx = vx
                p.vy = vy
                p.life = 0f
                p.maxLife = maxLife
                p.size = size
                p.color.set(color)
                return
            }
        }
    }

    fun renderWorld(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        engine: ContraptionEngine,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        dragAnchorX: Float? = null,
        dragAnchorY: Float? = null,
        rubberBandX: Float? = null,
        rubberBandY: Float? = null,
        reducedMotion: Boolean = false,
    ) {
        val parts = engine.activeParts
        val connectors = engine.activeConnectors
        partsById.clear()
        for (p in parts) partsById[p.id] = p

        // 1. Backdrop + 8u blueprint grid
        backdropRenderer.renderBackdropAndGrid(
            batch = batch,
            shapes = shapes,
            theme = engine.editor.backdrop,
            leftX = leftX,
            bottomY = bottomY,
            worldW = worldW,
            worldH = worldH,
            showGrid = engine.editor.snapGridEnabled && !engine.isSimulatingOrSolved(),
        )

        // 2. Stage-2 Ghost Hint Blueprint Overlay (translucent cyan)
        val puzzle = engine.currentPuzzle
        if (puzzle != null && engine.hintStage >= 2 && !engine.isSimulatingOrSolved()) {
            renderGhostHints(batch, puzzle.hintStage2Placements)
        }

        // 3. Connectors (Wires, Fan Belts, Ropes)
        renderConnectors(shapes, connectors)

        // 4. Sprites in painter's order (Terrain/Static -> Dynamic/FX)
        batch.begin()
        for (p in parts) {
            if (p.type.category.ordinal >= 1 && !p.type.isDynamic) {
                drawPlacedPartSprite(batch, p, reducedMotion)
            }
        }
        for (p in parts) {
            if (p.type.isDynamic) {
                drawPlacedPartSprite(batch, p, reducedMotion)
            }
        }
        batch.setColor(1f, 1f, 1f, 1f)
        batch.end()

        // 5. Vector FX, Wind Cones, Assisted Trajectory Arc, Selection & Wiring Overlays
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        renderWindCones(shapes, parts, reducedMotion)
        if (WorkshopMotionPolicy.allowParticles(reducedMotion)) {
            renderParticles(shapes)
        }
        if (!engine.isSimulatingOrSolved()) {
            val arcCount = engine.ensureAssistedTrajectoryArc()
            if (arcCount >= 2) {
                shapes.color = arcColor
                val arcX = engine.cachedTrajectoryX
                val arcY = engine.cachedTrajectoryY
                for (i in 0 until arcCount) {
                    val r = 2.6f * (1f - i / (arcCount * 1.4f))
                    shapes.circle(arcX[i], arcY[i], r.coerceAtLeast(1.2f), 8)
                }
            }
        }
        shapes.end()

        // Selection ring, Tap-to-Connect socket rings, & +44u drag anchor crosshair
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Line)
        if (!engine.isSimulatingOrSolved()) {
            val selectedId = engine.editor.selectedPartId
            if (selectedId != null) {
                val sel = partsById[selectedId]
                if (sel != null) {
                    shapes.color = selectionRingColor
                    val rw = maxOf(28f, sel.effectiveWidth * 0.56f)
                    val rh = maxOf(28f, sel.effectiveHeight * 0.56f)
                    shapes.rect(sel.x - rw, sel.y - rh, rw * 2f, rh * 2f)
                }
            }

            if (engine.editor.isWiringActive()) {
                engine.editor.fillCompatibleTargetPartIds(compatTargetIds)
                val pulse = WorkshopMotionPolicy.socketPulseOffset(animClock, reducedMotion)
                for (pid in compatTargetIds) {
                    val target = partsById[pid] ?: continue
                    shapes.color = socketRingColor
                    shapes.circle(target.x, target.y, 26f + pulse, 20)
                }
                val fromId = engine.editor.pendingFromPartId
                if (fromId != null && rubberBandX != null && rubberBandY != null) {
                    val fromPart = partsById[fromId]
                    if (fromPart != null) {
                        val sockName = engine.editor.pendingFromSocket ?: "belt"
                        val sx = fromPart.socketWorldX(sockName)
                        val sy = fromPart.socketWorldY(sockName)
                        shapes.color = wireOnColor
                        shapes.line(sx, sy, rubberBandX, rubberBandY)
                    }
                }
            }

            if (dragAnchorX != null && dragAnchorY != null) {
                shapes.color = crosshairColor
                shapes.circle(dragAnchorX, dragAnchorY, 10f, 16)
                shapes.line(dragAnchorX - 15f, dragAnchorY, dragAnchorX + 15f, dragAnchorY)
                shapes.line(dragAnchorX, dragAnchorY - 15f, dragAnchorX, dragAnchorY + 15f)
                shapes.line(dragAnchorX, dragAnchorY, dragAnchorX, dragAnchorY + WorkshopConstants.DRAG_THUMB_OFFSET_Y)
            }
        }
        shapes.end()
    }

    private fun renderGhostHints(batch: SpriteBatch, placements: List<BlueprintPlacement>) {
        if (placements.isEmpty()) return
        batch.begin()
        batch.setColor(ghostColor.r, ghostColor.g, ghostColor.b, 0.36f)
        for (hp in placements) {
            val tex = sprites.iconFor(hp.type)
            val w = hp.widthOverride ?: hp.type.width
            val h = hp.type.height
            drawCenteredSprite(batch, tex, hp.x, hp.y, w, h, hp.angleDeg, hp.flipped)
        }
        batch.setColor(1f, 1f, 1f, 1f)
        batch.end()
    }

    private fun renderConnectors(shapes: ShapeRenderer, connectors: List<ConnectorEdge>) {
        if (connectors.isEmpty()) return
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        for (edge in connectors) {
            if (!edge.intact) continue
            val a = partsById[edge.fromPartId] ?: continue
            val b = partsById[edge.toPartId] ?: continue
            if (!a.alive || !b.alive || a.popped || b.popped || a.shattered || b.shattered) continue

            when (edge.type) {
                ConnectorType.ROPE -> {
                    val count = ConnectorGraph.fillPolylineXY(edge, partsById, polyX, polyY)
                    shapes.color = if (edge.burnTimer > 0.05f) ropeBurnColor else ropeColor
                    for (i in 0 until count - 1) {
                        shapes.rectLine(polyX[i], polyY[i], polyX[i + 1], polyY[i + 1], 3.2f)
                    }
                }
                ConnectorType.FAN_BELT -> {
                    val ax = a.socketWorldX(edge.fromSocket)
                    val ay = a.socketWorldY(edge.fromSocket)
                    val bx = b.socketWorldX(edge.toSocket)
                    val by = b.socketWorldY(edge.toSocket)
                    val dx = bx - ax
                    val dy = by - ay
                    val len = hypot(dx, dy).coerceAtLeast(1f)
                    val nx = -dy / len
                    val ny = dx / len
                    val offset = 10f
                    shapes.color = if (edge.activeTorque > 0f) beltActiveColor else beltColor
                    shapes.rectLine(ax + nx * offset, ay + ny * offset, bx + nx * offset, by + ny * offset, 3.0f)
                    shapes.rectLine(ax - nx * offset, ay - ny * offset, bx - nx * offset, by - ny * offset, 3.0f)
                }
                ConnectorType.WIRE -> {
                    val ax = a.socketWorldX(edge.fromSocket)
                    val ay = a.socketWorldY(edge.fromSocket)
                    val bx = b.socketWorldX(edge.toSocket)
                    val by = b.socketWorldY(edge.toSocket)
                    shapes.color = if (edge.activeSignal) wireOnColor else wireOffColor
                    shapes.rectLine(ax, ay, bx, by, 2.6f)
                    shapes.circle(ax, ay, 4f, 10)
                    shapes.circle(bx, by, 4f, 10)
                }
            }
        }
        shapes.end()
    }

    private fun renderWindCones(shapes: ShapeRenderer, parts: List<PlacedPart>, reducedMotion: Boolean) {
        for (p in parts) {
            if (!p.alive) continue
            val isFan = p.type == PartType.ELECTRIC_FAN && p.powered
            val isBellows = p.type == PartType.BELLOWS && p.activeTimer > 0f
            if (!isFan && !isBellows) continue

            val dirX: Float
            val dirY: Float
            val reach: Float
            if (isFan) {
                val rad = p.angleDeg * (PI.toFloat() / 180f)
                dirX = cos(rad)
                dirY = sin(rad)
                reach = 220f
            } else {
                dirX = if (p.flipped) -1f else 1f
                dirY = 0f
                reach = 240f
            }
            val perpX = -dirY
            val perpY = dirX
            shapes.color = windColor
            for (s in 1..4) {
                val frac = WorkshopMotionPolicy.windStreamlinePhase(animClock, s, reducedMotion)
                val dist = 28f + frac * reach
                val spread = 14f + frac * 22f
                for (lane in -1..1) {
                    val cx = p.x + dirX * dist + perpX * lane * spread * 0.55f
                    val cy = p.y + dirY * dist + perpY * lane * spread * 0.55f
                    shapes.rectLine(cx, cy, cx + dirX * 16f, cy + dirY * 16f, 2.4f)
                }
            }
        }
    }

    private fun renderParticles(shapes: ShapeRenderer) {
        for (p in particles) {
            if (!p.active) continue
            val alpha = (1f - p.life / p.maxLife).coerceIn(0f, 1f)
            tmpColor.set(p.color.r, p.color.g, p.color.b, p.color.a * alpha)
            shapes.color = tmpColor
            shapes.circle(p.x, p.y, p.size * (0.5f + 0.5f * alpha), 8)
        }
    }

    private fun drawPlacedPartSprite(batch: SpriteBatch, p: PlacedPart, reducedMotion: Boolean) {
        if (p.popped && p.popAnimTimer > 0f) {
            val fxTex = if (p.popAnimTimer > 0.11f) sprites.fxBalloonPop1 else sprites.fxBalloonPop2
            drawCenteredSprite(batch, fxTex, p.x, p.y, 48f, 48f, 0f, false)
            return
        }
        if (p.shattered && p.popAnimTimer > 0f) {
            drawCenteredSprite(batch, sprites.fxCrateSplinter, p.x, p.y, 52f, 52f, 0f, false)
            return
        }
        if (!p.alive || p.popped || p.shattered) return

        batch.setColor(1f, 1f, 1f, 1f)
        when (p.type) {
            PartType.TENNIS_BALL,
            PartType.BASKETBALL,
            PartType.BOWLING_BALL -> {
                val tex = sprites.iconFor(p.type)
                drawCenteredSprite(batch, tex, p.x, p.y, p.effectiveWidth, p.effectiveHeight, p.rotationVisualDeg, false)
            }
            PartType.BALLOON -> {
                val tex = sprites.balloon
                val aspect = tex.width.toFloat() / tex.height.coerceAtLeast(1).toFloat()
                val drawH = 44f
                val drawW = drawH * aspect
                drawCenteredSprite(batch, tex, p.x, p.y - 2f, drawW, drawH, p.angleDeg, false)
            }
            PartType.SEESAW -> {
                drawCenteredSprite(batch, sprites.seesawFulcrum, p.x, p.y - 11f, 30f, 26f, 0f, false)
                drawCenteredSprite(batch, sprites.seesawPlank, p.x, p.y, p.effectiveWidth, p.effectiveHeight, p.angleDeg, p.flipped)
            }
            PartType.BRASS_GEAR,
            PartType.PULLEY -> {
                val tex = sprites.iconFor(p.type)
                drawCenteredSprite(batch, tex, p.x, p.y, p.effectiveWidth, p.effectiveHeight, p.rotationVisualDeg, false)
            }
            PartType.HAMSTER_WHEEL -> {
                drawCenteredSprite(batch, sprites.hamsterCage, p.x, p.y, p.effectiveWidth, p.effectiveHeight, p.rotationVisualDeg, false)
                val runnerTex = if (WorkshopMotionPolicy.isAlternateAnimationFrame(animClock, 10f, p.powered, reducedMotion)) {
                    sprites.hamsterRunner2
                } else {
                    sprites.hamsterRunner1
                }
                drawCenteredSprite(batch, runnerTex, p.x, p.y - 7f, 32f, 20f, 0f, p.flipped)
            }
            PartType.ELECTRIC_FAN -> {
                drawCenteredSprite(batch, sprites.electricFan, p.x, p.y, p.effectiveWidth, p.effectiveHeight * 0.85f, p.angleDeg, false)
                val bladeRot = WorkshopMotionPolicy.fanBladeAngle(p.angleDeg, animClock, p.powered, reducedMotion)
                val rad = p.angleDeg * (PI.toFloat() / 180f)
                drawCenteredSprite(batch, sprites.fanBlades, p.x + cos(rad) * 16f, p.y + sin(rad) * 16f, 28f, 28f, bladeRot, false)
            }
            PartType.SCISSORS -> {
                val tex = if (p.triggerFired) sprites.scissorsShut else sprites.scissorsOpen
                val drawW = 46f
                val drawH = drawW * (tex.height.toFloat() / tex.width.coerceAtLeast(1).toFloat())
                drawCenteredSprite(batch, tex, p.x, p.y, drawW, drawH, p.angleDeg, p.flipped)
            }
            PartType.CANDLE -> {
                drawCenteredSprite(batch, sprites.candle, p.x, p.y, p.effectiveWidth, p.effectiveHeight, 0f, false)
                if (p.lit) {
                    val flameTex = if (WorkshopMotionPolicy.isAlternateAnimationFrame(animClock, 12f, true, reducedMotion)) {
                        sprites.fxFlame2
                    } else {
                        sprites.fxFlame1
                    }
                    drawCenteredSprite(batch, flameTex, p.x, p.y + 25f, 14f, 24f, 0f, false)
                }
            }
            PartType.BOTTLE_ROCKET -> {
                drawCenteredSprite(batch, sprites.bottleRocket, p.x, p.y, 18f, 46f, p.angleDeg, false)
            }
            PartType.GOAL_BASKET -> {
                drawCenteredSprite(batch, sprites.goalBasket, p.x, p.y, 62f, 58f, 0f, false)
            }
            PartType.WORKSHOP_LAMP -> {
                val tex = if (p.lit) sprites.workshopLampOn else sprites.workshopLampOff
                val drawW = if (p.lit) 44f else 32f
                val drawH = if (p.lit) 52f else 48f
                drawCenteredSprite(batch, tex, p.x, p.y, drawW, drawH, 0f, false)
            }
            PartType.BOXING_GLOVE -> {
                val dir = if (p.flipped) -1f else 1f
                drawCenteredSprite(batch, sprites.boxingGlove, p.x + dir * p.extension * 0.5f, p.y, p.effectiveWidth + p.extension * 0.4f, p.effectiveHeight * 0.85f, 0f, p.flipped)
            }
            PartType.WALL_SWITCH -> {
                drawCenteredSprite(batch, sprites.wallSwitch, p.x, p.y, p.effectiveWidth, p.effectiveHeight, 0f, p.switchOn)
            }
            else -> {
                val tex = sprites.iconFor(p.type)
                drawCenteredSprite(batch, tex, p.x, p.y, p.effectiveWidth, p.effectiveHeight, p.angleDeg, p.flipped)
            }
        }
    }

    private fun drawCenteredSprite(
        batch: SpriteBatch,
        tex: Texture,
        cx: Float,
        cy: Float,
        w: Float,
        h: Float,
        angleDeg: Float,
        flipX: Boolean,
    ) {
        batch.draw(
            tex,
            cx - w * 0.5f,
            cy - h * 0.5f,
            w * 0.5f,
            h * 0.5f,
            w,
            h,
            1f,
            1f,
            angleDeg,
            0,
            0,
            tex.width,
            tex.height,
            flipX,
            false,
        )
    }
}
