package com.learnlock.taskengine

import kotlin.random.Random

/**
 * Выбор следующей категории среди включённых.
 *
 * - при **равных** весах — жёсткий round-robin (математика → чтение → логика → английский);
 * - при **разных** весах — взвешенный случайный выбор, без немедленного повтора [last]
 *   (если есть альтернативы).
 */
object CategoryRotator {
    val order: List<TaskCategory> = listOf(
        TaskCategory.MATH,
        TaskCategory.READING,
        TaskCategory.LOGIC,
        TaskCategory.ENGLISH
    )

    /**
     * Следующая категория после [last] среди [enabled] (round-robin).
     * Если [last] неизвестна или выключена — берёт первую из круга.
     */
    fun next(enabled: Set<TaskCategory>, last: TaskCategory?): TaskCategory {
        val cycle = order.filter { it in enabled }
        require(cycle.isNotEmpty()) { "At least one task category must be enabled" }
        if (last == null) return cycle.first()
        val idx = cycle.indexOf(last)
        if (idx < 0) return cycle.first()
        return cycle[(idx + 1) % cycle.size]
    }

    /**
     * Выбор с учётом [weights]. Равные веса → [next] round-robin.
     * Иначе — взвешенный pick среди кандидатов (без [last], если есть другие).
     */
    fun next(
        enabled: Set<TaskCategory>,
        last: TaskCategory?,
        weights: Map<TaskCategory, Int>,
        random: Random
    ): TaskCategory {
        val cycle = order.filter { it in enabled }
        require(cycle.isNotEmpty()) { "At least one task category must be enabled" }

        val normalized = cycle.associateWith { cat -> (weights[cat] ?: 1).coerceIn(1, 10) }
        val weightValues = normalized.values.toSet()
        if (weightValues.size <= 1) {
            return next(enabled, last)
        }

        val pool = if (last != null && cycle.size > 1) {
            cycle.filter { it != last }
        } else {
            cycle
        }
        return weightedPick(pool, normalized, random)
    }

    internal fun weightedPick(
        candidates: List<TaskCategory>,
        weights: Map<TaskCategory, Int>,
        random: Random
    ): TaskCategory {
        require(candidates.isNotEmpty()) { "candidates must not be empty" }
        val total = candidates.sumOf { weights.getValue(it) }
        var ticket = random.nextInt(total)
        for (cat in candidates) {
            ticket -= weights.getValue(cat)
            if (ticket < 0) return cat
        }
        return candidates.last()
    }
}
