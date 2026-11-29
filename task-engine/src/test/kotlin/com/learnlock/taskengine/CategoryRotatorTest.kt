package com.learnlock.taskengine

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class CategoryRotatorTest {
    @Test
    fun startsFromFirstEnabled() {
        assertEquals(
            TaskCategory.MATH,
            CategoryRotator.next(
                setOf(TaskCategory.MATH, TaskCategory.READING, TaskCategory.LOGIC),
                last = null
            )
        )
        assertEquals(
            TaskCategory.READING,
            CategoryRotator.next(setOf(TaskCategory.READING, TaskCategory.LOGIC), last = null)
        )
    }

    @Test
    fun advancesRoundRobin() {
        val enabled = setOf(TaskCategory.MATH, TaskCategory.LOGIC)
        assertEquals(TaskCategory.LOGIC, CategoryRotator.next(enabled, TaskCategory.MATH))
        assertEquals(TaskCategory.MATH, CategoryRotator.next(enabled, TaskCategory.LOGIC))
    }

    @Test
    fun skipsDisabledLast() {
        assertEquals(
            TaskCategory.READING,
            CategoryRotator.next(
                setOf(TaskCategory.READING, TaskCategory.LOGIC),
                last = TaskCategory.MATH
            )
        )
    }

    @Test
    fun emptyEnabledFails() {
        assertFailsWith<IllegalArgumentException> {
            CategoryRotator.next(emptySet(), null)
        }
    }

    @Test
    fun equalWeightsKeepRoundRobin() {
        val enabled = TaskCategory.entries.toSet()
        val weights = enabled.associateWith { 1 }
        assertEquals(
            TaskCategory.READING,
            CategoryRotator.next(enabled, TaskCategory.MATH, weights, Random(0))
        )
        assertEquals(
            TaskCategory.LOGIC,
            CategoryRotator.next(enabled, TaskCategory.READING, weights, Random(1))
        )
    }

    @Test
    fun unequalWeightsBiasTowardHeavierCategory() {
        val enabled = setOf(TaskCategory.MATH, TaskCategory.READING, TaskCategory.LOGIC)
        val weights = mapOf(
            TaskCategory.MATH to 8,
            TaskCategory.READING to 1,
            TaskCategory.LOGIC to 1
        )
        val counts = mutableMapOf<TaskCategory, Int>()
        var last: TaskCategory? = null
        repeat(400) { i ->
            val next = CategoryRotator.next(enabled, last, weights, Random(5000 + i))
            counts[next] = (counts[next] ?: 0) + 1
            last = next
        }
        val mathShare = (counts[TaskCategory.MATH] ?: 0).toDouble() / 400
        assertTrue(
            mathShare > 0.45,
            "ожидали перевес MATH при весе 8, got $mathShare counts=$counts"
        )
        assertTrue((counts[TaskCategory.READING] ?: 0) > 0)
        assertTrue((counts[TaskCategory.LOGIC] ?: 0) > 0)
    }

    @Test
    fun weightedNeverRepeatsLastWhenAlternativesExist() {
        val enabled = setOf(TaskCategory.MATH, TaskCategory.READING)
        val weights = mapOf(TaskCategory.MATH to 9, TaskCategory.READING to 1)
        repeat(80) { i ->
            val next = CategoryRotator.next(
                enabled,
                last = TaskCategory.MATH,
                weights = weights,
                random = Random(i)
            )
            assertEquals(TaskCategory.READING, next)
        }
    }
}
