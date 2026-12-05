package com.happypuppy.gizmoworks.sim

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max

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
    ) {
        val byId = HashMap<Int, PlacedPart>(parts.size * 2)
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
        val wiredMotorIds = HashSet<Int>()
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
    ): Float {
        val pts = polylinePoints(edge, byId)
        if (pts.size < 2) return 0f
        var sum = 0f
        for (i in 0 until pts.size - 1) {
            sum += hypot(pts[i + 1].first - pts[i].first, pts[i + 1].second - pts[i].second)
        }
        return sum
    }

    fun solveRopesAndPulleys(
        parts: List<PlacedPart>,
        connectors: List<ConnectorEdge>,
        dt: Float,
        events: MutableList<SimEvent>,
    ) {
        val byId = HashMap<Int, PlacedPart>(parts.size * 2)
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
                edge.restLength = computePolylineLength(edge, byId).coerceAtLeast(16f)
            }

            // 4 constraint iterations for taut polyline rope
            for (iter in 0 until 4) {
                val pts = polylinePoints(edge, byId)
                if (pts.size < 2) break
                var totalLen = 0f
                for (i in 0 until pts.size - 1) {
                    totalLen += hypot(pts[i + 1].first - pts[i].first, pts[i + 1].second - pts[i].second)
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
                    deliverRopePull(a, b, pts[0], pts[1], events)
                    deliverRopePull(b, a, pts[pts.size - 1], pts[pts.size - 2], events)
                }

                val invMassA = if (a.type.isDynamic) 1f / a.type.mass.coerceAtLeast(0.2f) else 0f
                val invMassB = if (b.type.isDynamic) 1f / b.type.mass.coerceAtLeast(0.2f) else 0f
                val invMassSum = invMassA + invMassB
                if (invMassSum <= 0f) break

                // Tangent at end A toward first intermediate point (or B)
                val pA = pts[0]
                val pANext = pts[1]
                val dAx = pANext.first - pA.first
                val dAy = pANext.second - pA.second
                val lenA = hypot(dAx, dAy).coerceAtLeast(0.001f)
                val nAx = dAx / lenA
                val nAy = dAy / lenA

                // Tangent at end B toward previous point (or A)
                val pB = pts[pts.size - 1]
                val pBPrev = pts[pts.size - 2]
                val dBx = pBPrev.first - pB.first
                val dBy = pBPrev.second - pB.second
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
        targetPt: Pair<Float, Float>,
        nextPt: Pair<Float, Float>,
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
                val dy = nextPt.second - targetPt.second
                val armSign = if (targetPt.first < target.x) -1f else 1f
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
