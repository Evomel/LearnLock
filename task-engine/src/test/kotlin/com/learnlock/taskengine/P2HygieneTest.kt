package com.learnlock.taskengine

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class P2HygieneTest {

    @Test
    fun mathForPicksNearestLevelAboveNotEntireCatalog() {
        val mix = TemplateCatalog.mathTemplates().filter { it.skillTag == SkillTag.MATH_MIX }
        assertTrue(mix.isNotEmpty())
        val minLevel = mix.minOf { it.level }
        // Запрос ниже минимального шаблона → только ступень minLevel, не level 10.
        val got = TemplateCatalog.mathFor(SkillTag.MATH_MIX, (minLevel - 1).coerceAtLeast(1))
        assertTrue(got.isNotEmpty())
        assertTrue(got.all { it.level == minLevel }, got.map { it.level }.toString())
        assertTrue(got.size < mix.size || mix.all { it.level == minLevel })
    }

    @Test
    fun schoolGradeMatchesVocabulary() {
        listOf(5, 6, 7, 8, 9, 10, 12).forEach { age ->
            assertEquals(
                SchoolVocabulary.gradeForAge(age),
                AgeCurriculum.schoolGrade(age),
                "age=$age"
            )
        }
        assertEquals(0, AgeCurriculum.gradeBand(5))
        assertEquals(1, AgeCurriculum.gradeBand(7))
    }

    @Test
    fun hintRateForcesEasier() {
        val attempts = List(10) {
            AttemptRecord(SkillTag.MATH_ADD, TaskCategory.MATH, correct = true, usedHint = true)
        }
        val stats = LearnerStats.fromAttempts(attempts)
        assertTrue(stats.recentHintRate >= 0.4)
        val refined = AdaptiveSelector(preferWeakChance = 0.0, preferStaleChance = 0.0, random = Random(1))
            .refine(
                TaskRequest(
                    ageYears = 10,
                    enabledCategories = setOf(TaskCategory.MATH),
                    learnerStats = stats
                )
            )
        assertTrue(refined.request.forceEasier)
        assertTrue(refined.request.difficultyOffset <= 0)
    }

    @Test
    fun antiRepeatSnapshotRestore() {
        val buffer = RepeatAvoidance(capacity = 5)
        buffer.markSeen("a")
        buffer.markSeen("b")
        val snap = buffer.snapshot()
        val other = RepeatAvoidance(capacity = 5)
        other.restore(snap)
        assertTrue(other.isRecent("a"))
        assertTrue(other.isRecent("b"))
        assertEquals(snap, other.snapshot())
    }

    @Test
    fun compareAndMoneyAreNotBinaryGuess() {
        val provider = ContextualMathProvider()
        val profile = DifficultyProfile(12, 0, forceEasier = false, recentAccuracy = 0.8)
        var compareSeen = 0
        var moneySeen = 0
        repeat(60) { i ->
            val cmp = provider.generate(profile, Random(8000 + i), SkillTag.MATH_COMPARE)
            if (cmp.inputType == AnswerInputType.CHOICE) {
                compareSeen++
                assertTrue(cmp.choices.size >= 3, cmp.prompt + " " + cmp.choices)
                assertTrue(
                    cmp.choices.none { it.label == "≠" },
                    "≠ неоднозначен при a≠b: ${cmp.prompt} / ${cmp.choices}"
                )
            }
            val mix = provider.generate(profile, Random(9000 + i), SkillTag.MATH_MIX)
            if ("не хватает" in mix.prompt.lowercase() || "книг" in mix.prompt.lowercase() && "руб" in mix.prompt.lowercase()) {
                moneySeen++
                assertEquals(AnswerInputType.NUMBER, mix.inputType, mix.prompt)
                assertTrue(mix.acceptedAnswers.first().toIntOrNull() != null, mix.prompt)
            }
        }
        assertTrue(compareSeen >= 10)
        assertTrue(moneySeen >= 1, "ожидали money/shortfall задачи")
    }

    @Test
    fun ageOrderHasFourChoices() {
        val provider = ExpandedLogicProvider()
        val profile = DifficultyProfile(10, 0, forceEasier = false, recentAccuracy = 0.7)
        var seen = 0
        repeat(40) { i ->
            val task = provider.generate(profile, Random(3000 + i), SkillTag.LOGIC_WORD)
            if ("старше" !in task.prompt) return@repeat
            seen++
            assertEquals(4, task.choices.size, task.prompt)
        }
        assertTrue(seen >= 3)
    }
}
