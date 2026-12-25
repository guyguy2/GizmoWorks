package com.happypuppy.gizmoworks.sim

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max

/**
 * Pure-Kotlin Stage 5 mechanism and thermal systems:
 * Candle flame ignition/rope burn/balloon pop/wind extinguishment,
 * Scissors rope cutting, Boxing Glove punch impulse, Bellows burst decay,
 * Goal Basket capture, and Spike Strip balloon pop.
 */
object MechanismSystems {

    fun stepMechanisms(
        parts: List<PlacedPart>,
        connectors: List<ConnectorEdge>,
        dt: Float,
        events: MutableList<SimEvent>,
        scratch: SimScratch? = null,
    ) {
        val byId = if (scratch != null) {
            scratch.byId.clear()
            scratch.byId
        } else {
            HashMap(parts.size * 2)
        }
        val polyX = scratch?.polyX ?: FloatArray(16)
        val polyY = scratch?.polyY ?: FloatArray(16)
        for (p in parts) {
            byId[p.id] = p
            if (p.cooldownTimer > 0f) p.cooldownTimer = max(0f, p.cooldownTimer - dt)
            if (p.popAnimTimer > 0f) p.popAnimTimer = max(0f, p.popAnimTimer - dt)
            if (p.type == PartType.BELLOWS && p.activeTimer > 0f) {
                p.activeTimer = max(0f, p.activeTimer - dt)
            }
        }

        stepCandles(parts, connectors, byId, polyX, polyY, dt, events)
        stepScissors(parts, connectors, byId, polyX, polyY, events)
        stepBoxingGloves(parts, dt, events)
        stepGoalBaskets(parts, events)
        stepSpikeStrips(parts, events)
    }

    private fun stepCandles(
        parts: List<PlacedPart>,
        connectors: List<ConnectorEdge>,
        byId: Map<Int, PlacedPart>,
        polyX: FloatArray,
        polyY: FloatArray,
        dt: Float,
        events: MutableList<SimEvent>,
    ) {
        for (candle in parts) {
            if (!candle.alive || candle.type != PartType.CANDLE) continue

            // Extinguish candle if inside an active ELECTRIC_FAN or BELLOWS wind cone
            if (candle.lit && isInsideWindCone(candle.x, candle.y + 18f, parts)) {
                candle.lit = false
                events.add(SimEvent.BurstFx("smoke_puff", candle.x, candle.y + 20f))
                continue
            }
            if (!candle.lit) continue

            val flameX = candle.x
            val flameY = candle.y + 20f

            // Ignite nearby BOTTLE_ROCKET (0.20 s) or pop nearby BALLOON (0.05 s)
            for (other in parts) {
                if (!other.alive || other.popped || other.shattered) continue
                when (other.type) {
                    PartType.BOTTLE_ROCKET -> if (!other.ignited) {
                        val d = hypot(other.x - flameX, other.y - flameY)
                        if (d <= 44f) {
                            other.fuseTimer += dt
                            if (other.fuseTimer == dt) {
                                events.add(SimEvent.SoundFx("fuse_spark", other.x, other.y))
                            }
                            if (other.fuseTimer >= 0.20f) {
                                other.ignited = true
                                other.activeTimer = 1.30f
                                events.add(SimEvent.SoundFx("rocket_whoosh", other.x, other.y))
                                events.add(SimEvent.BurstFx("rocket_ignition", other.x, other.y))
                                events.add(SimEvent.HapticLight)
                            }
                        }
                    }
                    PartType.BALLOON -> {
                        val d = hypot(other.x - flameX, other.y - flameY)
                        if (d <= other.type.radius + 14f) {
                            other.fuseTimer += dt
                            if (other.fuseTimer >= 0.05f) {
                                other.popped = true
                                other.alive = false
                                other.popAnimTimer = 0.22f
                                events.add(SimEvent.SoundFx("balloon_pop", other.x, other.y))
                                events.add(SimEvent.BurstFx("balloon_pop", other.x, other.y))
                            }
                        }
                    }
                    else -> Unit
                }
            }

            // Burn ROPE segments passing near the candle flame (0.35 s)
            for (edge in connectors) {
                if (!edge.intact || edge.type != ConnectorType.ROPE) continue
                val count = ConnectorGraph.fillPolylineXY(edge, byId, polyX, polyY)
                var touchesFlame = false
                for (i in 0 until count - 1) {
                    val dist = pointToSegmentDistance(
                        flameX, flameY,
                        polyX[i], polyY[i],
                        polyX[i + 1], polyY[i + 1],
                    )
                    if (dist <= 22f) {
                        touchesFlame = true
                        break
                    }
                }
                if (touchesFlame) {
                    edge.burnTimer += dt
                    if (edge.burnTimer >= 0.35f) {
                        edge.intact = false
                        events.add(SimEvent.SoundFx("fuse_spark", flameX, flameY))
                        events.add(SimEvent.BurstFx("smoke_puff", flameX, flameY))
                    }
                }
            }
        }

        // Rocket exhaust/body also pops balloons it passes close to (whether thrusting or coasting)
        for (rocket in parts) {
            if (!rocket.alive || rocket.type != PartType.BOTTLE_ROCKET || !rocket.ignited) continue
            for (balloon in parts) {
                if (!balloon.alive || balloon.popped || balloon.type != PartType.BALLOON) continue
                if (hypot(balloon.x - rocket.x, balloon.y - rocket.y) <= balloon.type.radius + 26f) {
                    balloon.popped = true
                    balloon.alive = false
                    balloon.popAnimTimer = 0.22f
                    events.add(SimEvent.SoundFx("balloon_pop", balloon.x, balloon.y))
                    events.add(SimEvent.BurstFx("balloon_pop", balloon.x, balloon.y))
                }
            }
        }
    }

    private fun isInsideWindCone(px: Float, py: Float, parts: List<PlacedPart>): Boolean {
        for (src in parts) {
            if (!src.alive) continue
            val isFan = src.type == PartType.ELECTRIC_FAN && src.powered
            val isBellows = src.type == PartType.BELLOWS && src.activeTimer > 0f
            if (!isFan && !isBellows) continue

            val dirX: Float
            val dirY: Float
            val reach: Float
            if (isFan) {
                val rad = Math.toRadians(src.angleDeg.toDouble())
                dirX = kotlin.math.cos(rad).toFloat()
                dirY = kotlin.math.sin(rad).toFloat()
                reach = 240f
            } else {
                dirX = if (src.flipped) -1f else 1f
                dirY = 0f
                reach = 260f
            }
            val relX = px - src.x
            val relY = py - src.y
            val along = relX * dirX + relY * dirY
            if (along < 8f || along > reach) continue
            val perp = abs(relX * (-dirY) + relY * dirX)
            if (perp <= 44f + along * 0.14f) return true
        }
        return false
    }

    private fun stepScissors(
        parts: List<PlacedPart>,
        connectors: List<ConnectorEdge>,
        byId: Map<Int, PlacedPart>,
        polyX: FloatArray,
        polyY: FloatArray,
        events: MutableList<SimEvent>,
    ) {
        for (scissors in parts) {
            if (!scissors.alive || scissors.type != PartType.SCISSORS || !scissors.triggerFired) continue
            // Sever any ROPE segment passing through the blade zone
            for (edge in connectors) {
                if (!edge.intact || edge.type != ConnectorType.ROPE) continue
                val count = ConnectorGraph.fillPolylineXY(edge, byId, polyX, polyY)
                for (i in 0 until count - 1) {
                    val dist = pointToSegmentDistance(
                        scissors.x, scissors.y,
                        polyX[i], polyY[i],
                        polyX[i + 1], polyY[i + 1],
                    )
                    if (dist <= 28f) {
                        edge.intact = false
                        events.add(SimEvent.SoundFx("scissors_snip", scissors.x, scissors.y))
                        break
                    }
                }
            }
        }
    }

    private fun stepBoxingGloves(
        parts: List<PlacedPart>,
        dt: Float,
        events: MutableList<SimEvent>,
    ) {
        for (glove in parts) {
            if (!glove.alive || glove.type != PartType.BOXING_GLOVE) continue
            if (glove.activeTimer > 0f) {
                glove.activeTimer = max(0f, glove.activeTimer - dt)
                glove.extension = 44f
                val punchDir = if (glove.flipped) -1f else 1f
                val punchTipX = glove.x + punchDir * 42f
                val punchTipY = glove.y

                for (target in parts) {
                    if (!target.alive || target.popped || target.shattered || target.inBasket) continue
                    when {
                        target.type.isDynamic -> {
                            val d = hypot(target.x - punchTipX, target.y - punchTipY)
                            val hitDist = (if (target.type.isCircle) target.type.radius else 22f) + 26f
                            if (d <= hitDist) {
                                val expectedMinVx = 460f / target.type.mass.coerceAtLeast(0.6f).coerceAtMost(1.8f)
                                if ((punchDir > 0f && target.vx < expectedMinVx) || (punchDir < 0f && target.vx > -expectedMinVx)) {
                                    target.vx = punchDir * expectedMinVx
                                    target.vy += 65f
                                    events.add(SimEvent.HapticMedium)
                                }
                            }
                        }
                        target.type == PartType.DOMINO && !target.toppled -> {
                            if (hypot(target.x - punchTipX, target.y - punchTipY) <= 44f) {
                                target.toppled = true
                                val leanSign = if (punchDir > 0f) -1f else 1f
                                target.angleDeg = leanSign * 18f
                                target.angVel = leanSign * 160f
                                events.add(SimEvent.SoundFx("domino_clack", target.x, target.y))
                            }
                        }
                        target.type == PartType.WALL_SWITCH && target.cooldownTimer <= 0f -> {
                            if (hypot(target.x - punchTipX, target.y - punchTipY) <= 42f) {
                                target.switchOn = !target.switchOn
                                target.cooldownTimer = 0.35f
                                events.add(SimEvent.SoundFx("switch_click", target.x, target.y))
                            }
                        }
                    }
                }
            } else {
                glove.extension = max(0f, glove.extension - 180f * dt)
            }
        }
    }

    private fun stepGoalBaskets(parts: List<PlacedPart>, events: MutableList<SimEvent>) {
        for (basket in parts) {
            if (!basket.alive || basket.type != PartType.GOAL_BASKET) continue
            for (ball in parts) {
                if (!ball.alive || ball.popped || ball.inBasket) continue
                if (ball.type != PartType.BASKETBALL && ball.type != PartType.TENNIS_BALL && ball.type != PartType.BOWLING_BALL) continue

                val dx = abs(ball.x - basket.x)
                val dy = ball.y - basket.y
                // Top rim sensor funnel capture
                if (dx <= 26f && dy in -18f..24f && ball.vy <= 80f) {
                    ball.inBasket = true
                    ball.x = basket.x
                    ball.y = basket.y - 4f
                    ball.vx = 0f
                    ball.vy = 0f
                    events.add(SimEvent.SoundFx("goal_swish", basket.x, basket.y))
                    events.add(SimEvent.BurstFx("basket_swish", basket.x, basket.y + 8f))
                    events.add(SimEvent.HapticMedium)
                }
            }
        }
    }

    private fun stepSpikeStrips(parts: List<PlacedPart>, events: MutableList<SimEvent>) {
        for (spikes in parts) {
            if (!spikes.alive || spikes.type != PartType.SPIKE_STRIP) continue
            for (balloon in parts) {
                if (!balloon.alive || balloon.popped || balloon.type != PartType.BALLOON) continue
                if (abs(balloon.x - spikes.x) <= spikes.effectiveWidth * 0.5f + balloon.type.radius &&
                    abs(balloon.y - spikes.y) <= spikes.effectiveHeight * 0.5f + balloon.type.radius + 2f
                ) {
                    balloon.popped = true
                    balloon.alive = false
                    balloon.popAnimTimer = 0.22f
                    events.add(SimEvent.SoundFx("balloon_pop", balloon.x, balloon.y))
                    events.add(SimEvent.BurstFx("balloon_pop", balloon.x, balloon.y))
                }
            }
        }
    }

    fun pointToSegmentDistance(
        px: Float,
        py: Float,
        ax: Float,
        ay: Float,
        bx: Float,
        by: Float,
    ): Float {
        val abx = bx - ax
        val aby = by - ay
        val lenSq = abx * abx + aby * aby
        if (lenSq <= 0.0001f) return hypot(px - ax, py - ay)
        val t = (((px - ax) * abx + (py - ay) * aby) / lenSq).coerceIn(0f, 1f)
        val cx = ax + abx * t
        val cy = ay + aby * t
        return hypot(px - cx, py - cy)
    }
}
