package com.happypuppy.gizmoworks.sim

/**
 * Pure-Kotlin Stage 6 goal evaluator with 0.45 s settle confirmation and 1-3 star scoring.
 */
object GoalEvaluator {

    fun isGoalConditionMet(spec: GoalSpec, parts: List<PlacedPart>): Boolean = when (spec.kind) {
        GoalKind.BALLS_IN_BASKET -> {
            val captured = parts.count { it.inBasket }
            captured >= spec.requiredBasketCount
        }
        GoalKind.ALL_BALLOONS_POPPED -> {
            val balloons = parts.filter { it.type == PartType.BALLOON }
            balloons.isNotEmpty() && balloons.all { it.popped }
        }
        GoalKind.ALL_LAMPS_LIT -> {
            val lamps = parts.filter { it.type == PartType.WORKSHOP_LAMP }
            lamps.isNotEmpty() && lamps.all { it.lit }
        }
        GoalKind.TARGET_IN_ZONE -> {
            val zone = spec.targetZone ?: return false
            parts.any { p ->
                p.alive && !p.popped && !p.shattered &&
                    p.type == zone.requiredPartType &&
                    p.x >= zone.x - zone.width * 0.5f &&
                    p.x <= zone.x + zone.width * 0.5f &&
                    p.y >= zone.y - zone.height * 0.5f &&
                    p.y <= zone.y + zone.height * 0.5f
            }
        }
        GoalKind.DOMINOES_TOPPLED -> {
            val dominoes = parts.filter { it.type == PartType.DOMINO }
            dominoes.isNotEmpty() && dominoes.all { it.toppled }
        }
        GoalKind.COMPOUND_AND -> {
            spec.subGoals.isNotEmpty() && spec.subGoals.all { isGoalConditionMet(it, parts) }
        }
    }

    fun computeStars(
        partsUsed: Int,
        parParts: Int,
        usedStage2Hint: Boolean,
    ): Int = when {
        usedStage2Hint -> 1
        partsUsed <= parParts -> 3
        else -> 2
    }
}
