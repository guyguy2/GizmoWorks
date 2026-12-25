package com.happypuppy.gizmoworks.sim

/**
 * Pure-Kotlin contraption domain models, constants, part catalog metadata,
 * state machine enums, and simulation events.
 *
 * Strictly zero android.* or com.badlogic.gdx.* imports.
 */
object WorkshopConstants {
    const val VIRTUAL_W = 960f
    const val VIRTUAL_H = 540f

    const val PLAYFIELD_LEFT = 12f
    const val PLAYFIELD_RIGHT = 792f
    const val PLAYFIELD_BOTTOM = 12f
    const val PLAYFIELD_TOP = 484f
    const val PLAYFIELD_W = PLAYFIELD_RIGHT - PLAYFIELD_LEFT // 780f
    const val PLAYFIELD_H = PLAYFIELD_TOP - PLAYFIELD_BOTTOM // 472f

    const val TOP_HUD_Y = 488f
    const val TOP_HUD_H = 52f

    const val DOCK_EXPANDED_X = 796f
    const val DOCK_EXPANDED_W = 160f
    const val DOCK_COLLAPSED_W = 64f

    const val SNAP_GRID_SIZE = 8f
    const val DRAG_THUMB_OFFSET_Y = 44f
    const val NUDGE_STEP = 4f
    const val MAX_UNDO_STEPS = 20

    const val FIXED_STEP = 1f / 60f
    const val MAX_RAW_DT = 0.05f
    const val BASE_GRAVITY = 480f
    const val MAX_FAN_BELT_DIST = 360f
    const val GEAR_MESH_DIST = 56f
    const val GOAL_SETTLE_TIME = 0.45f
}

enum class GamePhase {
    INTRO,
    READY,
    CHAPTER_SELECT,
    EDITING,
    SIMULATING,
    PAUSED,
    PUZZLE_SOLVED,
    SANDBOX_EDIT,
    SANDBOX_RUN,
}

enum class AssistMode(val label: String) {
    ASSISTED("Assisted"),
    CLASSIC("Classic"),
}

enum class GravityPreset(val label: String, val scale: Float) {
    ZERO_G("Zero-G", 0.0f),
    MOON("Moon", 0.38f),
    EARTH("Earth", 1.0f),
    HEAVY("Heavy", 1.45f),
}

enum class AirPressurePreset(val label: String, val scale: Float) {
    THIN("Thin", 0.45f),
    NORMAL("Normal", 1.0f),
    DENSE("Dense", 1.65f),
}

enum class BackdropTheme(val id: String, val label: String) {
    WOOD("bg_workshop_wood", "Tinker's Bench"),
    CLOCKWORK("bg_workshop_clockwork", "Clockwork Study"),
    ATTIC("bg_workshop_attic", "Timber Attic"),
    LAB("bg_workshop_lab", "Inventor's Lab"),
    LUNAR("bg_workshop_lunar", "Lunar Observatory"),
}

enum class PartCategory(val label: String) {
    BALLS_FLOATERS("Balls"),
    SURFACES_KINETICS("Surfaces"),
    CONNECTORS_DRIVE("Drive"),
    POWER_AIR("Power & Air"),
    GIZMOS_IGNITION("Gizmos"),
    TARGETS_CIRCUITS("Targets"),
    FIXED_TERRAIN("Terrain"),
}

enum class SocketType {
    ROPE_SOCKET,
    BELT_SOCKET,
    WIRE_SOCKET,
}

enum class ConnectorType {
    ROPE,
    FAN_BELT,
    WIRE,
}

data class SocketDef(
    val name: String,
    val type: SocketType,
    val localX: Float,
    val localY: Float,
)

enum class PartType(
    val displayName: String,
    val shortCode: String,
    val category: PartCategory,
    val width: Float,
    val height: Float,
    val radius: Float,
    val mass: Float,
    val restitution: Float,
    val isDynamic: Boolean,
    val isCircle: Boolean,
    val rotatable: Boolean,
    val minAngle: Float,
    val maxAngle: Float,
    val angleStep: Float,
    val flippable: Boolean,
    val isConnectorTool: Boolean = false,
    val connectorToolType: ConnectorType? = null,
    val sockets: List<SocketDef> = emptyList(),
) {
    TENNIS_BALL(
        displayName = "Tennis Ball",
        shortCode = "TENNIS",
        category = PartCategory.BALLS_FLOATERS,
        width = 28f,
        height = 28f,
        radius = 14f,
        mass = 0.6f,
        restitution = 0.86f,
        isDynamic = true,
        isCircle = true,
        rotatable = false,
        minAngle = 0f,
        maxAngle = 0f,
        angleStep = 0f,
        flippable = false,
    ),
    BASKETBALL(
        displayName = "Basketball",
        shortCode = "BASKET",
        category = PartCategory.BALLS_FLOATERS,
        width = 44f,
        height = 44f,
        radius = 22f,
        mass = 1.4f,
        restitution = 0.72f,
        isDynamic = true,
        isCircle = true,
        rotatable = false,
        minAngle = 0f,
        maxAngle = 0f,
        angleStep = 0f,
        flippable = false,
    ),
    BOWLING_BALL(
        displayName = "Bowling Ball",
        shortCode = "BOWLING",
        category = PartCategory.BALLS_FLOATERS,
        width = 44f,
        height = 44f,
        radius = 22f,
        mass = 5.5f,
        restitution = 0.14f,
        isDynamic = true,
        isCircle = true,
        rotatable = false,
        minAngle = 0f,
        maxAngle = 0f,
        angleStep = 0f,
        flippable = false,
    ),
    BALLOON(
        displayName = "Balloon",
        shortCode = "BALLOON",
        category = PartCategory.BALLS_FLOATERS,
        width = 36f,
        height = 36f,
        radius = 18f,
        mass = 0.3f,
        restitution = 0.45f,
        isDynamic = true,
        isCircle = true,
        rotatable = false,
        minAngle = 0f,
        maxAngle = 0f,
        angleStep = 0f,
        flippable = false,
        sockets = listOf(SocketDef("bottom", SocketType.ROPE_SOCKET, 0f, -18f)),
    ),
    WOOD_PLANK(
        displayName = "Wood Plank",
        shortCode = "PLANK",
        category = PartCategory.SURFACES_KINETICS,
        width = 120f,
        height = 14f,
        radius = 0f,
        mass = 0f,
        restitution = 0.25f,
        isDynamic = false,
        isCircle = false,
        rotatable = true,
        minAngle = -75f,
        maxAngle = 75f,
        angleStep = 15f,
        flippable = false,
    ),
    CONVEYOR_BELT(
        displayName = "Conveyor Belt",
        shortCode = "CONVEY",
        category = PartCategory.SURFACES_KINETICS,
        width = 128f,
        height = 24f,
        radius = 0f,
        mass = 0f,
        restitution = 0.15f,
        isDynamic = false,
        isCircle = false,
        rotatable = true,
        minAngle = -45f,
        maxAngle = 45f,
        angleStep = 15f,
        flippable = true,
        sockets = listOf(SocketDef("belt", SocketType.BELT_SOCKET, 0f, 0f)),
    ),
    TRAMPOLINE(
        displayName = "Trampoline",
        shortCode = "TRAMP",
        category = PartCategory.SURFACES_KINETICS,
        width = 84f,
        height = 20f,
        radius = 0f,
        mass = 0f,
        restitution = 1.25f,
        isDynamic = false,
        isCircle = false,
        rotatable = true,
        minAngle = -45f,
        maxAngle = 45f,
        angleStep = 15f,
        flippable = false,
    ),
    SEESAW(
        displayName = "Seesaw",
        shortCode = "SEESAW",
        category = PartCategory.SURFACES_KINETICS,
        width = 136f,
        height = 12f,
        radius = 0f,
        mass = 0f,
        restitution = 0.20f,
        isDynamic = false,
        isCircle = false,
        rotatable = false,
        minAngle = -28f,
        maxAngle = 28f,
        angleStep = 0f,
        flippable = true,
        sockets = listOf(
            SocketDef("left", SocketType.ROPE_SOCKET, -58f, 0f),
            SocketDef("right", SocketType.ROPE_SOCKET, 58f, 0f),
        ),
    ),
    DOMINO(
        displayName = "Domino",
        shortCode = "DOMINO",
        category = PartCategory.SURFACES_KINETICS,
        width = 14f,
        height = 46f,
        radius = 0f,
        mass = 0.9f,
        restitution = 0.18f,
        isDynamic = false,
        isCircle = false,
        rotatable = false,
        minAngle = -90f,
        maxAngle = 90f,
        angleStep = 0f,
        flippable = true,
    ),
    WOOD_CRATE(
        displayName = "Wood Crate",
        shortCode = "CRATE",
        category = PartCategory.SURFACES_KINETICS,
        width = 44f,
        height = 44f,
        radius = 22f,
        mass = 2.8f,
        restitution = 0.10f,
        isDynamic = true,
        isCircle = false,
        rotatable = false,
        minAngle = 0f,
        maxAngle = 0f,
        angleStep = 0f,
        flippable = false,
        sockets = listOf(SocketDef("top", SocketType.ROPE_SOCKET, 0f, 22f)),
    ),
    ROPE(
        displayName = "Rope",
        shortCode = "ROPE",
        category = PartCategory.CONNECTORS_DRIVE,
        width = 48f,
        height = 48f,
        radius = 0f,
        mass = 0f,
        restitution = 0f,
        isDynamic = false,
        isCircle = false,
        rotatable = false,
        minAngle = 0f,
        maxAngle = 0f,
        angleStep = 0f,
        flippable = false,
        isConnectorTool = true,
        connectorToolType = ConnectorType.ROPE,
    ),
    PULLEY(
        displayName = "Pulley",
        shortCode = "PULLEY",
        category = PartCategory.CONNECTORS_DRIVE,
        width = 32f,
        height = 32f,
        radius = 16f,
        mass = 0f,
        restitution = 0f,
        isDynamic = false,
        isCircle = true,
        rotatable = false,
        minAngle = 0f,
        maxAngle = 0f,
        angleStep = 0f,
        flippable = false,
    ),
    FAN_BELT(
        displayName = "Fan Belt",
        shortCode = "BELT",
        category = PartCategory.CONNECTORS_DRIVE,
        width = 48f,
        height = 48f,
        radius = 0f,
        mass = 0f,
        restitution = 0f,
        isDynamic = false,
        isCircle = false,
        rotatable = false,
        minAngle = 0f,
        maxAngle = 0f,
        angleStep = 0f,
        flippable = false,
        isConnectorTool = true,
        connectorToolType = ConnectorType.FAN_BELT,
    ),
    BRASS_GEAR(
        displayName = "Brass Gear",
        shortCode = "GEAR",
        category = PartCategory.CONNECTORS_DRIVE,
        width = 52f,
        height = 52f,
        radius = 26f,
        mass = 0f,
        restitution = 0.25f,
        isDynamic = false,
        isCircle = true,
        rotatable = false,
        minAngle = 0f,
        maxAngle = 0f,
        angleStep = 0f,
        flippable = false,
        sockets = listOf(SocketDef("belt", SocketType.BELT_SOCKET, 0f, 0f)),
    ),
    ELECTRIC_MOTOR(
        displayName = "Electric Motor",
        shortCode = "MOTOR",
        category = PartCategory.POWER_AIR,
        width = 48f,
        height = 48f,
        radius = 24f,
        mass = 0f,
        restitution = 0.25f,
        isDynamic = false,
        isCircle = false,
        rotatable = false,
        minAngle = 0f,
        maxAngle = 0f,
        angleStep = 0f,
        flippable = true,
        sockets = listOf(
            SocketDef("belt", SocketType.BELT_SOCKET, 0f, 0f),
            SocketDef("wire", SocketType.WIRE_SOCKET, -18f, -18f),
        ),
    ),
    HAMSTER_WHEEL(
        displayName = "Hamster Wheel",
        shortCode = "HAMSTER",
        category = PartCategory.POWER_AIR,
        width = 56f,
        height = 56f,
        radius = 28f,
        mass = 0f,
        restitution = 0.25f,
        isDynamic = false,
        isCircle = true,
        rotatable = false,
        minAngle = 0f,
        maxAngle = 0f,
        angleStep = 0f,
        flippable = true,
        sockets = listOf(
            SocketDef("belt", SocketType.BELT_SOCKET, 0f, 0f),
            SocketDef("wire", SocketType.WIRE_SOCKET, 0f, -24f),
        ),
    ),
    ELECTRIC_FAN(
        displayName = "Electric Fan",
        shortCode = "FAN",
        category = PartCategory.POWER_AIR,
        width = 46f,
        height = 46f,
        radius = 23f,
        mass = 0f,
        restitution = 0.2f,
        isDynamic = false,
        isCircle = false,
        rotatable = true,
        minAngle = 0f,
        maxAngle = 315f,
        angleStep = 45f,
        flippable = false,
        sockets = listOf(SocketDef("belt", SocketType.BELT_SOCKET, 0f, 0f)),
    ),
    BELLOWS(
        displayName = "Bellows",
        shortCode = "BELLOWS",
        category = PartCategory.POWER_AIR,
        width = 52f,
        height = 36f,
        radius = 0f,
        mass = 0f,
        restitution = 0.2f,
        isDynamic = false,
        isCircle = false,
        rotatable = false,
        minAngle = 0f,
        maxAngle = 0f,
        angleStep = 0f,
        flippable = true,
    ),
    BOXING_GLOVE(
        displayName = "Boxing Glove",
        shortCode = "GLOVE",
        category = PartCategory.GIZMOS_IGNITION,
        width = 52f,
        height = 38f,
        radius = 0f,
        mass = 0f,
        restitution = 0.35f,
        isDynamic = false,
        isCircle = false,
        rotatable = false,
        minAngle = 0f,
        maxAngle = 0f,
        angleStep = 0f,
        flippable = true,
        sockets = listOf(SocketDef("trigger", SocketType.ROPE_SOCKET, -22f, 0f)),
    ),
    SCISSORS(
        displayName = "Scissors",
        shortCode = "SCISSOR",
        category = PartCategory.GIZMOS_IGNITION,
        width = 44f,
        height = 32f,
        radius = 0f,
        mass = 0f,
        restitution = 0.25f,
        isDynamic = false,
        isCircle = false,
        rotatable = false,
        minAngle = 0f,
        maxAngle = 0f,
        angleStep = 0f,
        flippable = true,
    ),
    CANDLE(
        displayName = "Candle",
        shortCode = "CANDLE",
        category = PartCategory.GIZMOS_IGNITION,
        width = 24f,
        height = 42f,
        radius = 0f,
        mass = 0f,
        restitution = 0.15f,
        isDynamic = false,
        isCircle = false,
        rotatable = false,
        minAngle = 0f,
        maxAngle = 0f,
        angleStep = 0f,
        flippable = false,
    ),
    BOTTLE_ROCKET(
        displayName = "Bottle Rocket",
        shortCode = "ROCKET",
        category = PartCategory.GIZMOS_IGNITION,
        width = 22f,
        height = 44f,
        radius = 12f,
        mass = 1.1f,
        restitution = 0.25f,
        isDynamic = true,
        isCircle = false,
        rotatable = true,
        minAngle = -180f,
        maxAngle = 135f,
        angleStep = 45f,
        flippable = false,
    ),
    GOAL_BASKET(
        displayName = "Goal Basket",
        shortCode = "BASKET",
        category = PartCategory.TARGETS_CIRCUITS,
        width = 64f,
        height = 52f,
        radius = 0f,
        mass = 0f,
        restitution = 0.35f,
        isDynamic = false,
        isCircle = false,
        rotatable = false,
        minAngle = 0f,
        maxAngle = 0f,
        angleStep = 0f,
        flippable = false,
    ),
    WALL_SWITCH(
        displayName = "Wall Switch",
        shortCode = "SWITCH",
        category = PartCategory.TARGETS_CIRCUITS,
        width = 38f,
        height = 38f,
        radius = 19f,
        mass = 0f,
        restitution = 0.3f,
        isDynamic = false,
        isCircle = false,
        rotatable = false,
        minAngle = 0f,
        maxAngle = 0f,
        angleStep = 0f,
        flippable = false,
        sockets = listOf(
            SocketDef("wire", SocketType.WIRE_SOCKET, 0f, -14f),
            SocketDef("rope", SocketType.ROPE_SOCKET, 0f, 14f),
        ),
    ),
    WORKSHOP_LAMP(
        displayName = "Workshop Lamp",
        shortCode = "LAMP",
        category = PartCategory.TARGETS_CIRCUITS,
        width = 36f,
        height = 46f,
        radius = 18f,
        mass = 0f,
        restitution = 0.2f,
        isDynamic = false,
        isCircle = false,
        rotatable = false,
        minAngle = 0f,
        maxAngle = 0f,
        angleStep = 0f,
        flippable = false,
        sockets = listOf(SocketDef("wire", SocketType.WIRE_SOCKET, 0f, -18f)),
    ),
    STEEL_WALL(
        displayName = "Steel Wall",
        shortCode = "WALL",
        category = PartCategory.FIXED_TERRAIN,
        width = 128f,
        height = 16f,
        radius = 0f,
        mass = 0f,
        restitution = 0.35f,
        isDynamic = false,
        isCircle = false,
        rotatable = true,
        minAngle = -90f,
        maxAngle = 90f,
        angleStep = 15f,
        flippable = false,
    ),
    SPIKE_STRIP(
        displayName = "Spike Strip",
        shortCode = "SPIKES",
        category = PartCategory.FIXED_TERRAIN,
        width = 64f,
        height = 16f,
        radius = 0f,
        mass = 0f,
        restitution = 0.3f,
        isDynamic = false,
        isCircle = false,
        rotatable = true,
        minAngle = -90f,
        maxAngle = 90f,
        angleStep = 15f,
        flippable = false,
    ),
    ;

    companion object {
        val INTERACTIVE_PARTS: List<PartType> = entries.filter { it.category != PartCategory.FIXED_TERRAIN }
        val SANDBOX_PARTS: List<PartType> = entries.toList()
    }
}

data class PlacedPart(
    val id: Int,
    val type: PartType,
    var x: Float,
    var y: Float,
    var angleDeg: Float = 0f,
    var flipped: Boolean = false,
    val locked: Boolean = false,
    val widthOverride: Float? = null,
    val selfPowered: Boolean = false,
    val initialSwitchOn: Boolean = false,
    // Runtime simulation fields (reset cleanly from blueprint snapshot)
    var vx: Float = 0f,
    var vy: Float = 0f,
    var angVel: Float = 0f,
    var alive: Boolean = true,
    var popped: Boolean = false,
    var shattered: Boolean = false,
    var lit: Boolean = type == PartType.CANDLE,
    var powered: Boolean = selfPowered,
    var rpm: Float = 0f,
    var spinDir: Int = 1,
    var activeTimer: Float = 0f,
    var cooldownTimer: Float = 0f,
    var triggerFired: Boolean = false,
    var switchOn: Boolean = initialSwitchOn,
    var inBasket: Boolean = false,
    var toppled: Boolean = false,
    var fuseTimer: Float = 0f,
    var ignited: Boolean = false,
    var extension: Float = 0f,
    var rotationVisualDeg: Float = 0f,
    var animPhase: Float = 0f,
    var ropeBurnTimer: Float = 0f,
    var popAnimTimer: Float = 0f,
) {
    val effectiveWidth: Float
        get() = widthOverride ?: type.width

    val effectiveHeight: Float
        get() = type.height

    private fun findSocket(socketName: String): SocketDef? {
        val sockets = type.sockets
        for (i in sockets.indices) {
            if (sockets[i].name == socketName) return sockets[i]
        }
        return if (sockets.isNotEmpty()) sockets[0] else null
    }

    fun socketWorldX(socketName: String): Float {
        val sock = findSocket(socketName) ?: return x
        val sx = if (flipped) -sock.localX else sock.localX
        val sy = sock.localY
        val rad = angleDeg * (kotlin.math.PI.toFloat() / 180f)
        val c = kotlin.math.cos(rad)
        val s = kotlin.math.sin(rad)
        return x + sx * c - sy * s
    }

    fun socketWorldY(socketName: String): Float {
        val sock = findSocket(socketName) ?: return y
        val sx = if (flipped) -sock.localX else sock.localX
        val sy = sock.localY
        val rad = angleDeg * (kotlin.math.PI.toFloat() / 180f)
        val c = kotlin.math.cos(rad)
        val s = kotlin.math.sin(rad)
        return y + sx * s + sy * c
    }

    fun socketWorldPos(socketName: String): Pair<Float, Float> =
        socketWorldX(socketName) to socketWorldY(socketName)

    fun copyBlueprint(): PlacedPart = PlacedPart(
        id = id,
        type = type,
        x = x,
        y = y,
        angleDeg = angleDeg,
        flipped = flipped,
        locked = locked,
        widthOverride = widthOverride,
        selfPowered = selfPowered,
        initialSwitchOn = initialSwitchOn,
        lit = type == PartType.CANDLE,
        powered = selfPowered,
        switchOn = initialSwitchOn,
    )
}

data class ConnectorEdge(
    val id: Int,
    val type: ConnectorType,
    val fromPartId: Int,
    val fromSocket: String,
    val toPartId: Int,
    val toSocket: String,
    val pulleyIds: List<Int> = emptyList(),
    var restLength: Float = 0f,
    val locked: Boolean = false,
    var intact: Boolean = true,
    var burnTimer: Float = 0f,
    var activeTorque: Float = 0f,
    var activeSignal: Boolean = false,
    var tensionPullDelivered: Boolean = false,
) {
    fun copyBlueprint(): ConnectorEdge = copy(
        pulleyIds = pulleyIds.toList(),
        intact = true,
        burnTimer = 0f,
        activeTorque = 0f,
        activeSignal = false,
        tensionPullDelivered = false,
    )
}

enum class GoalKind {
    BALLS_IN_BASKET,
    ALL_BALLOONS_POPPED,
    ALL_LAMPS_LIT,
    TARGET_IN_ZONE,
    DOMINOES_TOPPLED,
    COMPOUND_AND,
}

data class TargetZone(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val requiredPartType: PartType = PartType.BASKETBALL,
)

data class GoalSpec(
    val kind: GoalKind,
    val requiredBasketCount: Int = 1,
    val targetZone: TargetZone? = null,
    val subGoals: List<GoalSpec> = emptyList(),
)

data class BlueprintPlacement(
    val type: PartType,
    val x: Float,
    val y: Float,
    val angleDeg: Float = 0f,
    val flipped: Boolean = false,
    val widthOverride: Float? = null,
    val selfPowered: Boolean = false,
    val initialSwitchOn: Boolean = false,
    val tag: String = "",
)

data class BlueprintConnectorHint(
    val type: ConnectorType,
    val fromRef: String, // "fixed:<id>" or "tag:<tag>"
    val fromSocket: String,
    val toRef: String,
    val toSocket: String,
    val pulleyRefs: List<String> = emptyList(),
)

data class PuzzleDefinition(
    val id: String,
    val chapter: Int,
    val indexInChapter: Int,
    val title: String,
    val backdrop: BackdropTheme,
    val gravity: GravityPreset,
    val airPressure: AirPressurePreset,
    val goalSpec: GoalSpec,
    val goalSummary: String,
    val fixedParts: List<PlacedPart>,
    val fixedConnectors: List<ConnectorEdge> = emptyList(),
    val partsBin: Map<PartType, Int>,
    val parParts: Int,
    val hintStage1: String,
    val hintStage2Placements: List<BlueprintPlacement>,
    val hintStage2Connectors: List<BlueprintConnectorHint> = emptyList(),
) {
    val idAndTitle: String = "$id $title"
    val hudLabel: String = "$id $goalSummary"
}

data class WorkshopBlueprint(
    val parts: List<PlacedPart>,
    val connectors: List<ConnectorEdge>,
    val nextPartId: Int,
    val nextConnectorId: Int,
    val gravity: GravityPreset,
    val airPressure: AirPressurePreset,
    val backdrop: BackdropTheme,
)

data class PlayerSettings(
    val soundEnabled: Boolean = true,
    val musicEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val assistMode: AssistMode = AssistMode.ASSISTED,
    val snapGridDefault: Boolean = true,
    val reducedMotion: Boolean = false,
)

data class PuzzleRecord(
    val stars: Int = 0,
    val bestTimeSec: Float = 0f,
    val bestPartsUsed: Int = 0,
)

data class SandboxSlot(
    val index: Int,
    val name: String = "Workshop Slot ${index + 1}",
    val hasData: Boolean = false,
    val blueprint: WorkshopBlueprint? = null,
)

data class PersistedProgress(
    val records: Map<String, PuzzleRecord> = emptyMap(),
    val sandboxSlots: List<SandboxSlot> = List(6) { SandboxSlot(it) },
    val settings: PlayerSettings = PlayerSettings(),
) {
    val totalStars: Int
        get() = records.values.sumOf { it.stars.coerceIn(0, 3) }
}

sealed class SimEvent {
    data class SoundFx(val id: String, val x: Float = 400f, val y: Float = 250f) : SimEvent()
    data class BurstFx(val kind: String, val x: Float, val y: Float) : SimEvent()
    data object HapticLight : SimEvent()
    data object HapticMedium : SimEvent()
    data class PuzzleWon(val stars: Int, val timeSec: Float, val partsUsed: Int) : SimEvent()
}
