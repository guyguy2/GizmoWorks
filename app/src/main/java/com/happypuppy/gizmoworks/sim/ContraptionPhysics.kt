package com.happypuppy.gizmoworks.sim

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

/**
 * Pure-Kotlin 60 Hz 2D physics solver (Stage 2 forces + Stage 3 rigid-body/OBB/surface collisions).
 */
object ContraptionPhysics {

    fun stepForces(
        parts: List<PlacedPart>,
        gravity: GravityPreset,
        airPressure: AirPressurePreset,
        dt: Float,
    ) {
        val gAccel = -WorkshopConstants.BASE_GRAVITY * gravity.scale
        val drag = 0.992.pow(dt.toDouble()).toFloat()

        // Apply gravity, balloon buoyancy, and rocket thrust to dynamic parts
        for (p in parts) {
            if (!p.alive || p.popped || p.shattered || p.inBasket) continue

            if (p.type == PartType.BOTTLE_ROCKET) {
                if (p.ignited) {
                    p.activeTimer = max(0f, p.activeTimer - dt)
                    val thrustAngleRad = (p.angleDeg + 90f) * (PI.toFloat() / 180f)
                    val tx = cos(thrustAngleRad)
                    val ty = sin(thrustAngleRad)
                    if (p.activeTimer > 0f) {
                        val thrust = 720f
                        p.vx = (p.vx + tx * thrust * dt).coerceIn(-520f, 520f)
                        p.vy = (p.vy + ty * thrust * dt).coerceIn(-520f, 520f)
                    } else {
                        p.vy += gAccel * dt
                    }
                    p.vx *= drag
                    p.vy *= drag
                } else {
                    // Unignited bottle rocket rests in place until lit by a candle/spark
                    p.vx = 0f
                    p.vy = 0f
                }
                continue
            }

            if (!p.type.isDynamic) continue

            if (p.type == PartType.BALLOON) {
                val lift = WorkshopConstants.BASE_GRAVITY * (0.45f + 0.95f * airPressure.scale)
                p.vy += (gAccel + lift) * dt
            } else {
                p.vy += gAccel * dt
            }

            p.vx *= drag
            p.vy *= drag
        }

        // Apply ELECTRIC_FAN and BELLOWS directional wind cones
        for (src in parts) {
            if (!src.alive) continue
            val isFan = src.type == PartType.ELECTRIC_FAN && src.powered
            val isBellows = src.type == PartType.BELLOWS && src.activeTimer > 0f
            if (!isFan && !isBellows) continue

            val dirX: Float
            val dirY: Float
            val reach: Float
            val windAccel: Float
            val coneHalfWidth: Float

            if (isFan) {
                val rad = src.angleDeg * (PI.toFloat() / 180f)
                dirX = cos(rad)
                dirY = sin(rad)
                reach = 240f
                windAccel = 180f * (1.25f + 0.65f * airPressure.scale)
                coneHalfWidth = 44f
            } else {
                dirX = if (src.flipped) -1f else 1f
                dirY = 0f
                reach = 260f
                windAccel = 340f * (1.25f + 0.65f * airPressure.scale)
                coneHalfWidth = 46f
            }

            for (dst in parts) {
                if (!dst.alive || dst.popped || dst.shattered || dst.inBasket || !dst.type.isDynamic) continue
                if (dst.type == PartType.BOTTLE_ROCKET && !dst.ignited) continue
                val relX = dst.x - src.x
                val relY = dst.y - src.y
                val along = relX * dirX + relY * dirY
                if (along < 10f || along > reach) continue
                val perp = abs(relX * (-dirY) + relY * dirX)
                val coneLimit = coneHalfWidth + along * 0.14f
                if (perp > coneLimit) continue

                val falloff = (1f - along / reach).coerceIn(0.2f, 1f)
                val massFactor = (1.1f / dst.type.mass.coerceAtLeast(0.35f)).coerceIn(0.25f, 2.8f)
                dst.vx += dirX * windAccel * falloff * massFactor * dt
                dst.vy += dirY * windAccel * falloff * massFactor * dt
            }
        }
    }

    fun stepBodiesAndCollisions(
        parts: List<PlacedPart>,
        dt: Float,
        events: MutableList<SimEvent>,
    ) {
        val subPasses = 2
        val subDt = dt / subPasses

        for (pass in 0 until subPasses) {
            // Integrate dynamic parts + dominoes + seesaws
            for (p in parts) {
                if (!p.alive || p.popped || p.shattered || p.inBasket) continue

                if (p.type.isDynamic) {
                    if (p.type == PartType.BOTTLE_ROCKET && !p.ignited) continue
                    p.x += p.vx * subDt
                    p.y += p.vy * subDt
                    if (p.type.isCircle) {
                        val radius = p.type.radius.coerceAtLeast(12f)
                        p.rotationVisualDeg = (p.rotationVisualDeg - (p.vx / radius) * (180f / PI.toFloat()) * subDt) % 360f
                    }
                    clampPlayfieldBounds(p, events)
                } else if (p.type == PartType.DOMINO) {
                    stepDominoMotion(p, subDt)
                } else if (p.type == PartType.SEESAW) {
                    p.angleDeg = (p.angleDeg + p.angVel * subDt).coerceIn(-28f, 28f)
                    p.angVel *= 0.92f
                    if (abs(p.angleDeg) >= 27.8f) {
                        p.angVel = 0f
                    }
                }
            }

            // Static/kinematic OBB surfaces vs dynamic circles/crates/rockets
            for (i in parts.indices) {
                val dyn = parts[i]
                if (!dyn.alive || dyn.popped || dyn.shattered || dyn.inBasket || !dyn.type.isDynamic) continue
                if (dyn.type == PartType.BOTTLE_ROCKET && !dyn.ignited) continue

                for (j in parts.indices) {
                    if (i == j) continue
                    val surf = parts[j]
                    if (!surf.alive || surf.popped || surf.shattered) continue
                    when (surf.type) {
                        PartType.WOOD_PLANK,
                        PartType.CONVEYOR_BELT,
                        PartType.TRAMPOLINE,
                        PartType.SEESAW,
                        PartType.STEEL_WALL,
                        PartType.SPIKE_STRIP -> resolveDynamicVsObb(dyn, surf, parts, events)
                        PartType.BRASS_GEAR,
                        PartType.PULLEY -> resolveCircleVsStaticCircle(dyn, surf, events)
                        PartType.ELECTRIC_MOTOR,
                        PartType.HAMSTER_WHEEL,
                        PartType.ELECTRIC_FAN,
                        PartType.BELLOWS,
                        PartType.BOXING_GLOVE,
                        PartType.SCISSORS,
                        PartType.WALL_SWITCH,
                        PartType.WORKSHOP_LAMP -> resolveDynamicVsObb(dyn, surf, parts, events)
                        PartType.DOMINO -> resolveDynamicVsDomino(dyn, surf, events)
                        else -> Unit
                    }
                }
            }

            // Dynamic vs dynamic collisions (circle-circle, crate-circle, rocket-crate)
            for (i in parts.indices) {
                val a = parts[i]
                if (!a.alive || a.popped || a.shattered || a.inBasket || !a.type.isDynamic) continue
                if (a.type == PartType.BOTTLE_ROCKET && !a.ignited) continue
                for (j in i + 1 until parts.size) {
                    val b = parts[j]
                    if (!b.alive || b.popped || b.shattered || b.inBasket || !b.type.isDynamic) continue
                    if (b.type == PartType.BOTTLE_ROCKET && !b.ignited) continue
                    resolveDynamicPair(a, b, events)
                }
            }

            // Domino-to-domino cascade + domino-to-neighbor bump
            stepDominoCascade(parts, events)
        }
    }

    private fun clampPlayfieldBounds(p: PlacedPart, events: MutableList<SimEvent>) {
        val hw = if (p.type.isCircle) p.type.radius else p.effectiveWidth * 0.5f
        val hh = if (p.type.isCircle) p.type.radius else p.effectiveHeight * 0.5f
        val rest = p.type.restitution.coerceIn(0.05f, 0.86f)

        if (p.x - hw < WorkshopConstants.PLAYFIELD_LEFT) {
            p.x = WorkshopConstants.PLAYFIELD_LEFT + hw
            if (p.vx < -40f) emitImpactSound(p, abs(p.vx), events)
            p.vx = abs(p.vx) * rest
        } else if (p.x + hw > WorkshopConstants.PLAYFIELD_RIGHT) {
            p.x = WorkshopConstants.PLAYFIELD_RIGHT - hw
            if (p.vx > 40f) emitImpactSound(p, abs(p.vx), events)
            p.vx = -abs(p.vx) * rest
        }

        if (p.y - hh < WorkshopConstants.PLAYFIELD_BOTTOM) {
            p.y = WorkshopConstants.PLAYFIELD_BOTTOM + hh
            if (p.vy < -55f) emitImpactSound(p, abs(p.vy), events)
            p.vy = if (abs(p.vy) > 35f) abs(p.vy) * rest else 0f
            p.vx *= 0.985f
        } else if (p.y + hh > WorkshopConstants.PLAYFIELD_TOP) {
            p.y = WorkshopConstants.PLAYFIELD_TOP - hh
            if (p.vy > 55f) emitImpactSound(p, abs(p.vy), events)
            p.vy = -abs(p.vy) * rest
        }
    }

    private fun resolveDynamicVsObb(
        dyn: PlacedPart,
        obb: PlacedPart,
        allParts: List<PlacedPart>,
        events: MutableList<SimEvent>,
    ) {
        val rad = obb.angleDeg * (PI.toFloat() / 180f)
        val c = cos(rad)
        val s = sin(rad)
        val dx = dyn.x - obb.x
        val dy = dyn.y - obb.y

        // Transform dynamic center into OBB local space
        val localX = dx * c + dy * s
        val localY = -dx * s + dy * c

        val halfW = obb.effectiveWidth * 0.5f
        val halfH = obb.effectiveHeight * 0.5f
        val r = if (dyn.type.isCircle) dyn.type.radius else max(dyn.effectiveWidth, dyn.effectiveHeight) * 0.46f

        val closestX = localX.coerceIn(-halfW, halfW)
        val closestY = localY.coerceIn(-halfH, halfH)
        var distX = localX - closestX
        var distY = localY - closestY
        var dist = hypot(distX, distY)

        if (dist >= r) return

        val nLocalX: Float
        val nLocalY: Float
        val pen: Float
        if (dist < 0.0001f) {
            val ox = halfW - abs(localX)
            val oy = halfH - abs(localY)
            if (ox < oy) {
                nLocalX = if (localX >= 0f) 1f else -1f
                nLocalY = 0f
                pen = ox + r
            } else {
                nLocalX = 0f
                nLocalY = if (localY >= 0f) 1f else -1f
                pen = oy + r
            }
        } else {
            nLocalX = distX / dist
            nLocalY = distY / dist
            pen = r - dist
        }

        // Convert normal back to world space
        val nx = nLocalX * c - nLocalY * s
        val ny = nLocalX * s + nLocalY * c

        dyn.x += nx * pen
        dyn.y += ny * pen

        val vn = dyn.vx * nx + dyn.vy * ny
        if (vn >= 0f) {
            // Even when resting on conveyor belt, apply conveyor tangential drive
            if (obb.type == PartType.CONVEYOR_BELT && obb.rpm > 0f && nLocalY > 0.5f) {
                applyConveyorDrive(dyn, obb, c, s)
            }
            return
        }

        val impactSpeed = -vn
        val tx = -ny
        val ty = nx
        val vt = dyn.vx * tx + dyn.vy * ty

        // Special surface reactions
        when (obb.type) {
            PartType.TRAMPOLINE -> {
                if (nLocalY > 0.35f) {
                    val launch = max(impactSpeed * 1.25f, 340f)
                    dyn.vx = nx * launch + tx * vt * 0.92f
                    dyn.vy = ny * launch + ty * vt * 0.92f
                    events.add(SimEvent.SoundFx("trampoline_boing", obb.x, obb.y))
                    events.add(SimEvent.HapticLight)
                    return
                }
            }
            PartType.CONVEYOR_BELT -> {
                val e = min(dyn.type.restitution, obb.type.restitution)
                val vNewN = if (impactSpeed > 45f) impactSpeed * e else 0f
                dyn.vx = nx * vNewN + tx * vt
                dyn.vy = ny * vNewN + ty * vt
                if (obb.rpm > 0f && nLocalY > 0.35f) {
                    applyConveyorDrive(dyn, obb, c, s)
                }
                return
            }
            PartType.SEESAW -> {
                val torqueScale = (dyn.type.mass * impactSpeed * 0.055f).coerceIn(4f, 180f)
                if (nLocalY > 0.35f && abs(localX) > 12f) {
                    // Downward hit on left arm (localX < 0) tilts CCW (+angleDeg), lifting right arm
                    val deltaSign = if (localX < 0f) 1f else -1f
                    obb.angVel += deltaSign * torqueScale
                    obb.angleDeg = (obb.angleDeg + deltaSign * (torqueScale * 0.09f)).coerceIn(-28f, 28f)

                    // Catapult any dynamic body resting/hovering on the opposite arm
                    if (dyn.type.mass * impactSpeed > 180f) {
                        catapultOppositeSeesawArm(obb, struckSign = sign(localX), impulse = dyn.type.mass * impactSpeed, allParts = allParts, events = events)
                    }
                }
            }
            PartType.HAMSTER_WHEEL -> {
                if (impactSpeed > 35f && obb.activeTimer <= 0.1f) {
                    obb.activeTimer = 8.0f
                    events.add(SimEvent.SoundFx("switch_click", obb.x, obb.y))
                }
            }
            PartType.WALL_SWITCH -> {
                if (impactSpeed > 25f && obb.cooldownTimer <= 0f) {
                    obb.switchOn = !obb.switchOn
                    obb.cooldownTimer = 0.35f
                    events.add(SimEvent.SoundFx("switch_click", obb.x, obb.y))
                }
            }
            PartType.BELLOWS -> {
                if (nLocalY > 0.35f && impactSpeed > 35f && obb.cooldownTimer <= 0f) {
                    obb.activeTimer = 0.45f
                    obb.cooldownTimer = 0.65f
                    events.add(SimEvent.SoundFx("bellows_puff", obb.x, obb.y))
                }
            }
            PartType.BOXING_GLOVE -> {
                if (impactSpeed > 25f && !obb.triggerFired && obb.cooldownTimer <= 0f) {
                    obb.triggerFired = true
                    obb.activeTimer = 0.25f
                    obb.cooldownTimer = 0.60f
                    events.add(SimEvent.SoundFx("glove_boing", obb.x, obb.y))
                }
            }
            PartType.SCISSORS -> {
                if (impactSpeed > 25f && !obb.triggerFired) {
                    obb.triggerFired = true
                    events.add(SimEvent.SoundFx("scissors_snip", obb.x, obb.y))
                }
            }
            PartType.SPIKE_STRIP -> {
                if (dyn.type == PartType.BALLOON) {
                    dyn.popped = true
                    dyn.alive = false
                    dyn.popAnimTimer = 0.22f
                    events.add(SimEvent.SoundFx("balloon_pop", dyn.x, dyn.y))
                    events.add(SimEvent.BurstFx("balloon_pop", dyn.x, dyn.y))
                    return
                }
            }
            else -> Unit
        }

        // Standard restitution + Coulomb rolling friction
        val e = if (impactSpeed > 45f) max(dyn.type.restitution, obb.type.restitution) * 0.85f else 0f
        val friction = if (obb.type == PartType.WOOD_PLANK) 0.015f else 0.04f
        val newVn = impactSpeed * e
        val newVt = vt * (1f - friction)

        dyn.vx = nx * newVn + tx * newVt
        dyn.vy = ny * newVn + ty * newVt

        if (impactSpeed > 95f) {
            emitImpactSound(dyn, impactSpeed, events)
        }
    }

    private fun applyConveyorDrive(dyn: PlacedPart, belt: PlacedPart, cosA: Float, sinA: Float) {
        val targetSpeed = 155f * belt.spinDir
        val curTangential = dyn.vx * cosA + dyn.vy * sinA
        val delta = (targetSpeed - curTangential) * 0.35f
        dyn.vx += cosA * delta
        dyn.vy += sinA * delta
    }

    private fun catapultOppositeSeesawArm(
        seesaw: PlacedPart,
        struckSign: Float,
        impulse: Float,
        allParts: List<PlacedPart>,
        events: MutableList<SimEvent>,
    ) {
        for (other in allParts) {
            if (!other.alive || other.popped || other.shattered || other.inBasket || !other.type.isDynamic) continue
            val dx = other.x - seesaw.x
            val dy = other.y - seesaw.y
            if (abs(dx) > seesaw.effectiveWidth * 0.56f || abs(dy) > 46f) continue
            if (sign(dx) != -struckSign) continue

            val launchSpeed = (impulse / other.type.mass.coerceAtLeast(0.4f) * 0.58f).coerceIn(280f, 540f)
            other.vy = max(other.vy, launchSpeed)
            other.vx += -struckSign * 55f
            events.add(SimEvent.SoundFx("trampoline_boing", seesaw.x, seesaw.y))
            events.add(SimEvent.HapticLight)
        }
    }

    private fun resolveCircleVsStaticCircle(
        dyn: PlacedPart,
        stat: PlacedPart,
        events: MutableList<SimEvent>,
    ) {
        val r1 = if (dyn.type.isCircle) dyn.type.radius else max(dyn.effectiveWidth, dyn.effectiveHeight) * 0.45f
        val r2 = stat.type.radius.coerceAtLeast(12f)
        val dx = dyn.x - stat.x
        val dy = dyn.y - stat.y
        val dist = hypot(dx, dy)
        val minDist = r1 + r2
        if (dist >= minDist || dist < 0.0001f) return

        val nx = dx / dist
        val ny = dy / dist
        val pen = minDist - dist
        dyn.x += nx * pen
        dyn.y += ny * pen

        val vn = dyn.vx * nx + dyn.vy * ny
        if (vn < 0f) {
            val e = max(dyn.type.restitution, stat.type.restitution) * 0.8f
            dyn.vx -= (1f + e) * vn * nx
            dyn.vy -= (1f + e) * vn * ny
            if (-vn > 95f) emitImpactSound(dyn, -vn, events)
        }
    }

    private fun resolveDynamicPair(
        a: PlacedPart,
        b: PlacedPart,
        events: MutableList<SimEvent>,
    ) {
        val rA = if (a.type.isCircle) a.type.radius else max(a.effectiveWidth, a.effectiveHeight) * 0.46f
        val rB = if (b.type.isCircle) b.type.radius else max(b.effectiveWidth, b.effectiveHeight) * 0.46f
        val dx = b.x - a.x
        val dy = b.y - a.y
        val dist = hypot(dx, dy)
        val minDist = rA + rB
        if (dist >= minDist || dist < 0.0001f) return

        val nx = dx / dist
        val ny = dy / dist
        val pen = minDist - dist

        val mA = a.type.mass.coerceAtLeast(0.25f)
        val mB = b.type.mass.coerceAtLeast(0.25f)
        val invA = 1f / mA
        val invB = 1f / mB
        val invSum = invA + invB

        a.x -= nx * pen * (invA / invSum)
        a.y -= ny * pen * (invA / invSum)
        b.x += nx * pen * (invB / invSum)
        b.y += ny * pen * (invB / invSum)

        val rvx = b.vx - a.vx
        val rvy = b.vy - a.vy
        val velAlongNormal = rvx * nx + rvy * ny
        if (velAlongNormal > 0f) return

        val relSpeed = -velAlongNormal
        val reducedMass = (mA * mB) / (mA + mB)
        val impactMomentum = max(mA, mB) * relSpeed

        // Check WOOD_CRATE shatter threshold (momentum >= 950 for bowling ball, or fast bottle rocket strike)
        val aShattersB = b.type == PartType.WOOD_CRATE && (
            (a.type == PartType.BOWLING_BALL && impactMomentum >= 950f) ||
                (a.type == PartType.BOTTLE_ROCKET && relSpeed >= 180f)
            )
        val bShattersA = a.type == PartType.WOOD_CRATE && (
            (b.type == PartType.BOWLING_BALL && impactMomentum >= 950f) ||
                (b.type == PartType.BOTTLE_ROCKET && relSpeed >= 180f)
            )
        if (bShattersA) {
            shatterCrate(a, events)
            return
        }
        if (aShattersB) {
            shatterCrate(b, events)
            return
        }

        val e = min(a.type.restitution, b.type.restitution).coerceIn(0.1f, 0.88f)
        val j = -(1f + e) * velAlongNormal / invSum
        val impulseX = j * nx
        val impulseY = j * ny

        a.vx -= impulseX * invA
        a.vy -= impulseY * invA
        b.vx += impulseX * invB
        b.vy += impulseY * invB

        if (relSpeed > 85f && reducedMass > 0f) {
            val soundPart = if (mA >= mB) a else b
            emitImpactSound(soundPart, relSpeed, events)
        }
    }

    fun shatterCrate(crate: PlacedPart, events: MutableList<SimEvent>) {
        if (crate.shattered) return
        crate.shattered = true
        crate.alive = false
        crate.popAnimTimer = 0.35f
        events.add(SimEvent.SoundFx("crate_shatter", crate.x, crate.y))
        events.add(SimEvent.BurstFx("crate_splinter", crate.x, crate.y))
        events.add(SimEvent.HapticMedium)
    }

    private fun stepDominoMotion(domino: PlacedPart, subDt: Float) {
        if (!domino.toppled && abs(domino.angleDeg) >= 16f) {
            domino.toppled = true
        }
        if (domino.toppled) {
            val fallDir = if (domino.angleDeg != 0f) sign(domino.angleDeg) else if (domino.flipped) 1f else -1f
            // angleDeg > 0 tilts left (CCW), angleDeg < 0 tilts right (CW)
            domino.angVel += fallDir * 240f * subDt
            domino.angleDeg = (domino.angleDeg + domino.angVel * subDt).coerceIn(-86f, 86f)
            if (abs(domino.angleDeg) >= 85.5f) {
                domino.angVel = 0f
            }
        } else if (abs(domino.angVel) > 0.1f) {
            domino.angleDeg = (domino.angleDeg + domino.angVel * subDt).coerceIn(-86f, 86f)
            if (abs(domino.angleDeg) >= 16f) {
                domino.toppled = true
            }
        }
    }

    private fun resolveDynamicVsDomino(
        dyn: PlacedPart,
        domino: PlacedPart,
        events: MutableList<SimEvent>,
    ) {
        val r = if (dyn.type.isCircle) dyn.type.radius else max(dyn.effectiveWidth, dyn.effectiveHeight) * 0.45f
        val dx = dyn.x - domino.x
        val dy = dyn.y - domino.y
        if (abs(dx) > r + 14f || abs(dy) > r + 24f) return

        // Nudge domino in direction of dynamic body motion (or away from center)
        if (!domino.toppled) {
            val pushRight = if (abs(dyn.vx) > 15f) dyn.vx > 0f else dx < 0f
            val fallAngleSign = if (pushRight) -1f else 1f // negative angleDeg = leans right
            domino.angleDeg = fallAngleSign * 18f
            domino.angVel = fallAngleSign * 140f
            domino.toppled = true
            events.add(SimEvent.SoundFx("domino_clack", domino.x, domino.y))
        }
        // Light deflection on ball
        dyn.vx *= 0.85f
    }

    private fun stepDominoCascade(parts: List<PlacedPart>, events: MutableList<SimEvent>) {
        for (i in parts.indices) {
            val d = parts[i]
            if (!d.alive || d.type != PartType.DOMINO || !d.toppled) continue
            if (abs(d.angleDeg) < 28f || abs(d.angVel) < 10f) continue

            // Tip position moves along lean direction: negative angleDeg leans right (+x), positive leans left (-x)
            val leanDirX = if (d.angleDeg < 0f) 1f else -1f
            val reachX = d.x + leanDirX * 36f
            val reachY = d.y + 4f

            for (j in parts.indices) {
                if (i == j) continue
                val target = parts[j]
                if (!target.alive || target.popped || target.shattered || target.inBasket) continue
                val dist = hypot(target.x - reachX, target.y - reachY)
                if (dist > 30f) continue

                when (target.type) {
                    PartType.DOMINO -> if (!target.toppled) {
                        target.toppled = true
                        val signAngle = if (leanDirX > 0f) -1f else 1f
                        target.angleDeg = signAngle * 18f
                        target.angVel = signAngle * 145f
                        events.add(SimEvent.SoundFx("domino_clack", target.x, target.y))
                    }
                    PartType.WALL_SWITCH -> if (target.cooldownTimer <= 0f) {
                        target.switchOn = !target.switchOn
                        target.cooldownTimer = 0.35f
                        events.add(SimEvent.SoundFx("switch_click", target.x, target.y))
                    }
                    PartType.HAMSTER_WHEEL -> if (target.activeTimer <= 0.1f) {
                        target.activeTimer = 8.0f
                        events.add(SimEvent.SoundFx("switch_click", target.x, target.y))
                    }
                    PartType.BOXING_GLOVE -> if (!target.triggerFired && target.cooldownTimer <= 0f) {
                        target.triggerFired = true
                        target.activeTimer = 0.25f
                        target.cooldownTimer = 0.6f
                        events.add(SimEvent.SoundFx("glove_boing", target.x, target.y))
                    }
                    PartType.SCISSORS -> if (!target.triggerFired) {
                        target.triggerFired = true
                        events.add(SimEvent.SoundFx("scissors_snip", target.x, target.y))
                    }
                    PartType.TENNIS_BALL,
                    PartType.BASKETBALL,
                    PartType.BOWLING_BALL -> {
                        if (abs(target.vx) < 60f) {
                            target.vx += leanDirX * 95f
                        }
                    }
                    else -> Unit
                }
            }
        }
    }

    private fun emitImpactSound(part: PlacedPart, speed: Float, events: MutableList<SimEvent>) {
        if (speed < 65f) return
        val sfxId = when (part.type) {
            PartType.TENNIS_BALL -> "bounce_tennis"
            PartType.BASKETBALL -> "bounce_basket"
            PartType.BOWLING_BALL,
            PartType.WOOD_CRATE -> "thud_bowling"
            else -> "bounce_basket"
        }
        events.add(SimEvent.SoundFx(sfxId, part.x, part.y))
    }
}
