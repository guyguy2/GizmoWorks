package com.happypuppy.gizmoworks.sim

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max

/**
 * Reusable per-engine scratch buffers so 60 Hz simulation ticks and rendering
 * run with zero per-tick HashMap/HashSet/ArrayList/Pair allocations.
 */
class SimScratch {
    val byId = HashMap<Int, PlacedPart>(64)
    val wiredMotorIds = HashSet<Int>(16)
    val polyX = FloatArray(16)
    val polyY = FloatArray(16)
}

/**
 * Pure-Kotlin circuit, rotational torque, gear-meshing, and polyline rope/pulley solver.
 * Handles Stage 1 (Circuit & Torque Graph) and Stage 4 (Rope & Pulley Solver).
 */
object ConnectorGraph {

    fun updateCircuitsAndTorque(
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
        for (p in parts) {
            byId[p.id] = p
        }

        // Reset derived power/rpm fields before propagating from sources
        for (p in parts) {
            when (p.type) {
                PartType.ELECTRIC_MOTOR -> {
                    p.powered = false
                    p.rpm = 0f
                    p.spinDir = if (p.flipped) -1 else 1
                }
                PartType.HAMSTER_WHEEL -> {
                    if (p.activeTimer > 0f) {
                        p.activeTimer = max(0f, p.activeTimer - dt)
                    }
                    p.powered = p.activeTimer > 0f
                    p.rpm = if (p.powered) 1.2f else 0f
                    p.spinDir = if (p.flipped) -1 else 1
                }
                PartType.BRASS_GEAR,
                PartType.CONVEYOR_BELT -> {
                    p.powered = false
                    p.rpm = 0f
                    p.spinDir = if (p.flipped) -1 else 1
                }
                PartType.ELECTRIC_FAN -> {
                    p.powered = p.selfPowered
                    p.rpm = if (p.selfPowered) 1.0f else 0f
                    p.spinDir = 1
                }
                PartType.WORKSHOP_LAMP -> {
                    p.powered = false
                }
                else -> Unit
            }
        }

        // Determine which motors have explicit wire connections
        val wiredMotorIds = if (scratch != null) {
            scratch.wiredMotorIds.clear()
            scratch.wiredMotorIds
        } else {
            HashSet()
        }
        for (edge in connectors) {
            if (!edge.intact || edge.type != ConnectorType.WIRE) continue
            edge.activeSignal = false
            val a = byId[edge.fromPartId] ?: continue
            val b = byId[edge.toPartId] ?: continue
            if (a.type == PartType.ELECTRIC_MOTOR) wiredMotorIds.add(a.id)
            if (b.type == PartType.ELECTRIC_MOTOR) wiredMotorIds.add(b.id)
        }

        // Motors without incoming switch wires run continuously
        for (p in parts) {
            if (p.type == PartType.ELECTRIC_MOTOR && p.id !in wiredMotorIds) {
                p.powered = true
                p.rpm = 1.0f
            }
        }

        // Propagate WALL_SWITCH signals along WIRE edges to motors & lamps
        for (edge in connectors) {
            if (!edge.intact || edge.type != ConnectorType.WIRE) continue
            val a = byId[edge.fromPartId] ?: continue
            val b = byId[edge.toPartId] ?: continue
            val switchPart = when {
                a.type == PartType.WALL_SWITCH -> a
                b.type == PartType.WALL_SWITCH -> b
                else -> null
            }
            val other = if (switchPart?.id == a.id) b else a
            if (switchPart != null && switchPart.switchOn) {
                edge.activeSignal = true
                when (other.type) {
                    PartType.ELECTRIC_MOTOR -> {
                        other.powered = true
                        other.rpm = 1.0f
                    }
                    PartType.WORKSHOP_LAMP -> {
                        other.powered = true
                    }
                    else -> Unit
                }
            }
        }

        // Generator wire links: active ELECTRIC_MOTOR or running HAMSTER_WHEEL -> WORKSHOP_LAMP
        for (edge in connectors) {
            if (!edge.intact || edge.type != ConnectorType.WIRE) continue
            val a = byId[edge.fromPartId] ?: continue
            val b = byId[edge.toPartId] ?: continue
            val gen = when {
                (a.type == PartType.HAMSTER_WHEEL || a.type == PartType.ELECTRIC_MOTOR) && a.powered -> a
                (b.type == PartType.HAMSTER_WHEEL || b.type == PartType.ELECTRIC_MOTOR) && b.powered -> b
                else -> null
            }
            val target = if (gen?.id == a.id) b else a
            if (gen != null && target.type == PartType.WORKSHOP_LAMP) {
                edge.activeSignal = true
                target.powered = true
            }
        }

        // Update lamp lit transition events
        for (p in parts) {
            if (p.type == PartType.WORKSHOP_LAMP) {
                if (p.powered && !p.lit) {
                    p.lit = true
                    events.add(SimEvent.SoundFx("lamp_buzz_on", p.x, p.y))
                } else if (!p.powered && p.lit) {
                    p.lit = false
                }
            }
        }

        // BFS / relaxation over FAN_BELT edges and meshing BRASS_GEAR pairs
        for (edge in connectors) {
            if (edge.type == ConnectorType.FAN_BELT) {
                edge.activeTorque = 0f
            }
        }

        var changed = true
        var passes = 0
        while (changed && passes < 16) {
            changed = false
            passes++

            // 1. FAN_BELT transfer (preserves spin direction relative to source; conveyor honors flip)
            for (edge in connectors) {
                if (!edge.intact || edge.type != ConnectorType.FAN_BELT) continue
                val a = byId[edge.fromPartId] ?: continue
                val b = byId[edge.toPartId] ?: continue
                if (a.rpm > 0f && b.rpm == 0f) {
                    b.rpm = a.rpm
                    b.powered = true
                    b.spinDir = if (b.type == PartType.CONVEYOR_BELT && b.flipped) -a.spinDir else a.spinDir
                    edge.activeTorque = a.rpm
                    changed = true
                } else if (b.rpm > 0f && a.rpm == 0f) {
                    a.rpm = b.rpm
                    a.powered = true
                    a.spinDir = if (a.type == PartType.CONVEYOR_BELT && a.flipped) -b.spinDir else b.spinDir
                    edge.activeTorque = b.rpm
                    changed = true
                } else if (a.rpm > 0f && b.rpm > 0f) {
                    edge.activeTorque = max(a.rpm, b.rpm)
                }
            }

            // 2. Meshing BRASS_GEAR pairs (dist <= 56 u) and direct gear-to-fan/conveyor/motor contact
            for (i in parts.indices) {
                val g1 = parts[i]
                if (!g1.alive) continue
                for (j in i + 1 until parts.size) {
                    val g2 = parts[j]
                    if (!g2.alive) continue
                    val gearMesh = (g1.type == PartType.BRASS_GEAR && g2.type == PartType.BRASS_GEAR) ||
                        (g1.type == PartType.BRASS_GEAR && (g2.type == PartType.ELECTRIC_FAN || g2.type == PartType.ELECTRIC_MOTOR || g2.type == PartType.CONVEYOR_BELT)) ||
                        (g2.type == PartType.BRASS_GEAR && (g1.type == PartType.ELECTRIC_FAN || g1.type == PartType.ELECTRIC_MOTOR || g1.type == PartType.CONVEYOR_BELT))
                    if (!gearMesh) continue

                    val dist = hypot(g2.x - g1.x, g2.y - g1.y)
                    val maxDist = if (g1.type == PartType.BRASS_GEAR && g2.type == PartType.BRASS_GEAR) {
                        WorkshopConstants.GEAR_MESH_DIST
                    } else {
                        54f
                    }
                    if (dist <= maxDist) {
                        if (g1.rpm > 0f && g2.rpm == 0f) {
                            g2.rpm = g1.rpm
                            g2.powered = true
                            g2.spinDir = -g1.spinDir
                            if (g2.type == PartType.CONVEYOR_BELT && g2.flipped) g2.spinDir = -g2.spinDir
                            changed = true
                        } else if (g2.rpm > 0f && g1.rpm == 0f) {
                            g1.rpm = g2.rpm
                            g1.powered = true
                            g1.spinDir = -g2.spinDir
                            if (g1.type == PartType.CONVEYOR_BELT && g1.flipped) g1.spinDir = -g1.spinDir
                            changed = true
                        }
                    }
                }
            }
        }

        // Advance visual rotation & conveyor/fan animation phases
        for (p in parts) {
            if (p.rpm > 0f) {
                p.rotationVisualDeg = (p.rotationVisualDeg + p.spinDir * p.rpm * 210f * dt) % 360f
                p.animPhase += dt * p.rpm * p.spinDir
            }
        }
    }

    fun fillPolylineXY(
        edge: ConnectorEdge,
        byId: Map<Int, PlacedPart>,
        outX: FloatArray,
        outY: FloatArray,
    ): Int {
        val a = byId[edge.fromPartId] ?: return 0
        val b = byId[edge.toPartId] ?: return 0
        val maxPts = minOf(outX.size, outY.size)
        if (maxPts < 2) return 0
        var count = 0
        outX[count] = a.socketWorldX(edge.fromSocket)
        outY[count] = a.socketWorldY(edge.fromSocket)
        count++
        for (i in edge.pulleyIds.indices) {
            if (count >= maxPts - 1) break
            val pulley = byId[edge.pulleyIds[i]]
            if (pulley != null && pulley.alive) {
                outX[count] = pulley.x
                outY[count] = pulley.y
                count++
            }
        }
        outX[count] = b.socketWorldX(edge.toSocket)
        outY[count] = b.socketWorldY(edge.toSocket)
        count++
        return count
    }

    fun polylinePoints(
        edge: ConnectorEdge,
        byId: Map<Int, PlacedPart>,
    ): List<Pair<Float, Float>> {
        val a = byId[edge.fromPartId] ?: return emptyList()
        val b = byId[edge.toPartId] ?: return emptyList()
        val pts = ArrayList<Pair<Float, Float>>(2 + edge.pulleyIds.size)
        pts.add(a.socketWorldPos(edge.fromSocket))
        for (pid in edge.pulleyIds) {
            val pulley = byId[pid]
            if (pulley != null && pulley.alive) {
                pts.add(pulley.x to pulley.y)
            }
        }
        pts.add(b.socketWorldPos(edge.toSocket))
        return pts
    }

    fun computePolylineLength(
        edge: ConnectorEdge,
        byId: Map<Int, PlacedPart>,
        scratch: SimScratch? = null,
    ): Float {
        val px = scratch?.polyX ?: FloatArray(2 + edge.pulleyIds.size)
        val py = scratch?.polyY ?: FloatArray(2 + edge.pulleyIds.size)
        val count = fillPolylineXY(edge, byId, px, py)
        if (count < 2) return 0f
        var sum = 0f
        for (i in 0 until count - 1) {
            sum += hypot(px[i + 1] - px[i], py[i + 1] - py[i])
        }
        return sum
    }

    fun solveRopesAndPulleys(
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
        }

        for (edge in connectors) {
            if (!edge.intact || edge.type != ConnectorType.ROPE) continue
            val a = byId[edge.fromPartId] ?: continue
            val b = byId[edge.toPartId] ?: continue
            if (!a.alive || !b.alive || a.popped || b.popped || a.shattered || b.shattered) {
                edge.intact = false
                continue
            }

            if (edge.restLength <= 1f) {
                edge.restLength = computePolylineLength(edge, byId, scratch).coerceAtLeast(16f)
            }

            // 4 constraint iterations for taut polyline rope
            for (iter in 0 until 4) {
                val count = fillPolylineXY(edge, byId, polyX, polyY)
                if (count < 2) break
                var totalLen = 0f
                for (i in 0 until count - 1) {
                    totalLen += hypot(polyX[i + 1] - polyX[i], polyY[i + 1] - polyY[i])
                }
                val excess = totalLen - edge.restLength
                if (excess <= 0.25f) break

                // Spin pulleys visually as rope slides
                if (iter == 0) {
                    for (pid in edge.pulleyIds) {
                        val pulley = byId[pid]
                        if (pulley != null) {
                            pulley.rotationVisualDeg = (pulley.rotationVisualDeg + excess * 6f) % 360f
                        }
                    }
                }

                // Pull triggers on switches, boxing gloves, or seesaws when tension builds
                if (!edge.tensionPullDelivered && excess >= 0.35f) {
                    edge.tensionPullDelivered = true
                    deliverRopePull(a, b, polyX[0], polyY[0], polyX[1], polyY[1], events)
                    deliverRopePull(b, a, polyX[count - 1], polyY[count - 1], polyX[count - 2], polyY[count - 2], events)
                }

                val invMassA = if (a.type.isDynamic && !a.inBasket) 1f / a.type.mass.coerceAtLeast(0.2f) else 0f
                val invMassB = if (b.type.isDynamic && !b.inBasket) 1f / b.type.mass.coerceAtLeast(0.2f) else 0f
                val invMassSum = invMassA + invMassB
                if (invMassSum <= 0f) break

                // Tangent at end A toward first intermediate point (or B)
                val dAx = polyX[1] - polyX[0]
                val dAy = polyY[1] - polyY[0]
                val lenA = hypot(dAx, dAy).coerceAtLeast(0.001f)
                val nAx = dAx / lenA
                val nAy = dAy / lenA

                // Tangent at end B toward previous point (or A)
                val dBx = polyX[count - 2] - polyX[count - 1]
                val dBy = polyY[count - 2] - polyY[count - 1]
                val lenB = hypot(dBx, dBy).coerceAtLeast(0.001f)
                val nBx = dBx / lenB
                val nBy = dBy / lenB

                if (invMassA > 0f) {
                    val corrA = excess * (invMassA / invMassSum)
                    a.x += nAx * corrA
                    a.y += nAy * corrA
                    // Remove velocity component moving away along rope tangent
                    val relOutA = -(a.vx * nAx + a.vy * nAy)
                    if (relOutA > 0f) {
                        a.vx += nAx * relOutA * 0.9f
                        a.vy += nAy * relOutA * 0.9f
                    }
                }
                if (invMassB > 0f) {
                    val corrB = excess * (invMassB / invMassSum)
                    b.x += nBx * corrB
                    b.y += nBy * corrB
                    val relOutB = -(b.vx * nBx + b.vy * nBy)
                    if (relOutB > 0f) {
                        b.vx += nBx * relOutB * 0.9f
                        b.vy += nBy * relOutB * 0.9f
                    }
                }

                // Seesaw angular pull when anchored to left/right socket
                applySeesawRopeTorque(a, nAx, nAy, excess, dt)
                applySeesawRopeTorque(b, nBx, nBy, excess, dt)
            }
        }
    }

    private fun deliverRopePull(
        target: PlacedPart,
        puller: PlacedPart,
        targetX: Float,
        targetY: Float,
        nextX: Float,
        nextY: Float,
        events: MutableList<SimEvent>,
    ) {
        if (!puller.alive || puller.popped || puller.shattered) return
        when (target.type) {
            PartType.WALL_SWITCH -> {
                if (target.cooldownTimer <= 0f) {
                    target.switchOn = !target.switchOn
                    target.cooldownTimer = 0.35f
                    events.add(SimEvent.SoundFx("switch_click", target.x, target.y))
                }
            }
            PartType.BOXING_GLOVE -> {
                if (!target.triggerFired && target.cooldownTimer <= 0f) {
                    target.triggerFired = true
                    target.activeTimer = 0.25f
                    target.cooldownTimer = 0.6f
                    events.add(SimEvent.SoundFx("glove_boing", target.x, target.y))
                }
            }
            PartType.SEESAW -> {
                val dy = nextY - targetY
                val armSign = if (targetX < target.x) -1f else 1f
                if (abs(dy) > 2f) {
                    target.angVel += armSign * (if (dy > 0f) 80f else -80f)
                }
            }
            else -> Unit
        }
    }

    private fun applySeesawRopeTorque(
        part: PlacedPart,
        nx: Float,
        ny: Float,
        excess: Float,
        dt: Float,
    ) {
        if (part.type != PartType.SEESAW) return
        val pullStrength = (excess / dt.coerceAtLeast(0.008f)).coerceAtMost(240f)
        // Determine left vs right socket from tangent direction relative to center
        val dir = if (abs(ny) > 0.1f) ny else nx
        part.angleDeg = (part.angleDeg + dir * pullStrength * 0.02f).coerceIn(-28f, 28f)
    }
}
