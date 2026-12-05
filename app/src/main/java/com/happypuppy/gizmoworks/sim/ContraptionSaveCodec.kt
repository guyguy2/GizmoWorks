package com.happypuppy.gizmoworks.sim

/**
 * Pure-Kotlin corruption-safe atomic codec for campaign stars, 6 sandbox slots,
 * and player settings. Uses deterministic plain-text records with strict fallbacks.
 */
object ContraptionSaveCodec {
    private const val MAGIC = "GW_SAVE_V1"

    fun encode(progress: PersistedProgress): String {
        val sb = StringBuilder(1024)
        sb.append(MAGIC).append('\n')
        val s = progress.settings
        sb.append("SET|")
            .append(if (s.soundEnabled) 1 else 0).append('|')
            .append(if (s.musicEnabled) 1 else 0).append('|')
            .append(if (s.hapticsEnabled) 1 else 0).append('|')
            .append(s.assistMode.name).append('|')
            .append(if (s.snapGridDefault) 1 else 0).append('|')
            .append(if (s.reducedMotion) 1 else 0)
            .append('\n')

        for ((id, rec) in progress.records.entries.sortedBy { it.key }) {
            sb.append("REC|")
                .append(escapeToken(id)).append('|')
                .append(rec.stars.coerceIn(0, 3)).append('|')
                .append(rec.bestTimeSec).append('|')
                .append(rec.bestPartsUsed)
                .append('\n')
        }

        for (slot in progress.sandboxSlots.take(6)) {
            sb.append("SLOT|")
                .append(slot.index).append('|')
                .append(escapeToken(slot.name)).append('|')
                .append(if (slot.hasData && slot.blueprint != null) 1 else 0)
            val bp = slot.blueprint
            if (slot.hasData && bp != null) {
                sb.append('|')
                    .append(bp.gravity.name).append('|')
                    .append(bp.airPressure.name).append('|')
                    .append(bp.backdrop.name).append('|')
                    .append(bp.nextPartId).append('|')
                    .append(bp.nextConnectorId)
            }
            sb.append('\n')
            if (slot.hasData && bp != null) {
                for (p in bp.parts) {
                    sb.append("SP|").append(slot.index).append('|')
                        .append(p.id).append('|')
                        .append(p.type.name).append('|')
                        .append(p.x).append('|')
                        .append(p.y).append('|')
                        .append(p.angleDeg).append('|')
                        .append(if (p.flipped) 1 else 0).append('|')
                        .append(if (p.locked) 1 else 0).append('|')
                        .append(p.widthOverride ?: -1f).append('|')
                        .append(if (p.selfPowered) 1 else 0).append('|')
                        .append(if (p.initialSwitchOn) 1 else 0)
                        .append('\n')
                }
                for (c in bp.connectors) {
                    sb.append("SC|").append(slot.index).append('|')
                        .append(c.id).append('|')
                        .append(c.type.name).append('|')
                        .append(c.fromPartId).append('|')
                        .append(escapeToken(c.fromSocket)).append('|')
                        .append(c.toPartId).append('|')
                        .append(escapeToken(c.toSocket)).append('|')
                        .append(c.pulleyIds.joinToString(",")).append('|')
                        .append(c.restLength).append('|')
                        .append(if (c.locked) 1 else 0)
                        .append('\n')
                }
            }
        }
        return sb.toString()
    }

    fun decode(raw: String?): PersistedProgress {
        if (raw.isNullOrBlank()) return PersistedProgress()
        return try {
            val lines = raw.lineSequence().toList()
            if (lines.firstOrNull()?.trim() != MAGIC) return PersistedProgress()

            var settings = PlayerSettings()
            val records = LinkedHashMap<String, PuzzleRecord>()
            val slotHeaders = HashMap<Int, SlotHeader>()
            val slotParts = HashMap<Int, MutableList<PlacedPart>>()
            val slotConns = HashMap<Int, MutableList<ConnectorEdge>>()

            for (i in 1 until lines.size) {
                val line = lines[i].trim()
                if (line.isEmpty()) continue
                val parts = line.split('|')
                when (parts[0]) {
                    "SET" -> if (parts.size >= 7) {
                        settings = PlayerSettings(
                            soundEnabled = parts[1] == "1",
                            musicEnabled = parts[2] == "1",
                            hapticsEnabled = parts[3] == "1",
                            assistMode = AssistMode.entries.firstOrNull { it.name == parts[4] } ?: AssistMode.ASSISTED,
                            snapGridDefault = parts[5] == "1",
                            reducedMotion = parts[6] == "1",
                        )
                    }
                    "REC" -> if (parts.size >= 5) {
                        val id = unescapeToken(parts[1])
                        val stars = parts[2].toIntOrNull()?.coerceIn(0, 3) ?: 0
                        val bestTime = parts[3].toFloatOrNull()?.coerceAtLeast(0f) ?: 0f
                        val bestParts = parts[4].toIntOrNull()?.coerceAtLeast(0) ?: 0
                        records[id] = PuzzleRecord(stars, bestTime, bestParts)
                    }
                    "SLOT" -> if (parts.size >= 4) {
                        val idx = parts[1].toIntOrNull() ?: continue
                        if (idx !in 0..5) continue
                        val name = unescapeToken(parts[2]).ifBlank { "Workshop Slot ${idx + 1}" }
                        val hasData = parts[3] == "1" && parts.size >= 9
                        if (hasData) {
                            val grav = GravityPreset.entries.firstOrNull { it.name == parts[4] } ?: GravityPreset.EARTH
                            val air = AirPressurePreset.entries.firstOrNull { it.name == parts[5] } ?: AirPressurePreset.NORMAL
                            val bg = BackdropTheme.entries.firstOrNull { it.name == parts[6] } ?: BackdropTheme.WOOD
                            val nextP = parts[7].toIntOrNull() ?: 100
                            val nextC = parts[8].toIntOrNull() ?: 100
                            slotHeaders[idx] = SlotHeader(idx, name, true, grav, air, bg, nextP, nextC)
                        } else {
                            slotHeaders[idx] = SlotHeader(idx, name, false)
                        }
                    }
                    "SP" -> if (parts.size >= 12) {
                        val idx = parts[1].toIntOrNull() ?: continue
                        if (idx !in 0..5) continue
                        val id = parts[2].toIntOrNull() ?: continue
                        val type = PartType.entries.firstOrNull { it.name == parts[3] } ?: continue
                        val x = parts[4].toFloatOrNull() ?: continue
                        val y = parts[5].toFloatOrNull() ?: continue
                        val ang = parts[6].toFloatOrNull() ?: 0f
                        val flipped = parts[7] == "1"
                        val locked = parts[8] == "1"
                        val widthOv = parts[9].toFloatOrNull()?.takeIf { it > 0f }
                        val selfPow = parts[10] == "1"
                        val initSw = parts[11] == "1"
                        slotParts.getOrPut(idx) { ArrayList() }.add(
                            PlacedPart(
                                id = id,
                                type = type,
                                x = x,
                                y = y,
                                angleDeg = ang,
                                flipped = flipped,
                                locked = locked,
                                widthOverride = widthOv,
                                selfPowered = selfPow,
                                initialSwitchOn = initSw,
                                lit = type == PartType.CANDLE,
                                powered = selfPow,
                                switchOn = initSw,
                            )
                        )
                    }
                    "SC" -> if (parts.size >= 11) {
                        val idx = parts[1].toIntOrNull() ?: continue
                        if (idx !in 0..5) continue
                        val id = parts[2].toIntOrNull() ?: continue
                        val type = ConnectorType.entries.firstOrNull { it.name == parts[3] } ?: continue
                        val fromId = parts[4].toIntOrNull() ?: continue
                        val fromSock = unescapeToken(parts[5])
                        val toId = parts[6].toIntOrNull() ?: continue
                        val toSock = unescapeToken(parts[7])
                        val pulleys = parts[8].split(',').mapNotNull { it.toIntOrNull() }
                        val restLen = parts[9].toFloatOrNull() ?: 0f
                        val locked = parts[10] == "1"
                        slotConns.getOrPut(idx) { ArrayList() }.add(
                            ConnectorEdge(
                                id = id,
                                type = type,
                                fromPartId = fromId,
                                fromSocket = fromSock,
                                toPartId = toId,
                                toSocket = toSock,
                                pulleyIds = pulleys,
                                restLength = restLen,
                                locked = locked,
                            )
                        )
                    }
                }
            }

            val slots = List(6) { idx ->
                val h = slotHeaders[idx]
                if (h == null || !h.hasData) {
                    SandboxSlot(index = idx, name = h?.name ?: "Workshop Slot ${idx + 1}", hasData = false, blueprint = null)
                } else {
                    val bp = WorkshopBlueprint(
                        parts = slotParts[idx] ?: emptyList(),
                        connectors = slotConns[idx] ?: emptyList(),
                        nextPartId = h.nextPartId,
                        nextConnectorId = h.nextConnectorId,
                        gravity = h.gravity,
                        airPressure = h.airPressure,
                        backdrop = h.backdrop,
                    )
                    SandboxSlot(index = idx, name = h.name, hasData = true, blueprint = bp)
                }
            }

            PersistedProgress(
                records = records,
                sandboxSlots = slots,
                settings = settings,
            )
        } catch (_: Exception) {
            PersistedProgress()
        }
    }

    private data class SlotHeader(
        val index: Int,
        val name: String,
        val hasData: Boolean,
        val gravity: GravityPreset = GravityPreset.EARTH,
        val airPressure: AirPressurePreset = AirPressurePreset.NORMAL,
        val backdrop: BackdropTheme = BackdropTheme.WOOD,
        val nextPartId: Int = 100,
        val nextConnectorId: Int = 100,
    )

    private fun escapeToken(s: String): String =
        s.replace("%", "%25").replace("|", "%7C").replace("\n", "%0A").replace("\r", "")

    private fun unescapeToken(s: String): String =
        s.replace("%0A", "\n").replace("%7C", "|").replace("%25", "%")
}
