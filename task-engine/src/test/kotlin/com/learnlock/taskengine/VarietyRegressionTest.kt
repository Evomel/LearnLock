package com.learnlock.taskengine

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue

class VarietyRegressionTest {

    @Test
    fun mathProviderEmitsNewVarietyFamilies() {
        val provider = ContextualMathProvider()
        val profile = DifficultyProfile(11, 0, forceEasier = false, recentAccuracy = 0.8)
        val families = mutableSetOf<String>()
        repeat(120) { i ->
            val task = provider.generate(profile, Random(1000 + i), null)
            families += RepeatAvoidance.family(task)
        }
        assertTrue("math_choose_expr" in families, "нет choose-expression family: $families")
        assertTrue(
            "math_missing_add" in families || "math_missing_sub" in families,
            "нет missing-number family: $families"
        )
        repeat(40) { i ->
            families += RepeatAvoidance.family(
                provider.generate(profile, Random(8000 + i), SkillTag.MATH_FORMULA)
            )
        }
        assertTrue(
            families.any { it.startsWith("math_formula_") },
            "нет formula family: $families"
        )
    }

    @Test
    fun readingLogicAndEnglishEmitNewFamilies() {
        val reading = VocabularyReadingProvider()
        val logic = ExpandedLogicProvider()
        val english = EnglishTaskProvider()

        val readingFamilies = mutableSetOf<String>()
        repeat(100) { i ->
            readingFamilies += RepeatAvoidance.family(
                reading.generate(
                    DifficultyProfile(10, 0, forceEasier = false, recentAccuracy = 0.7),
                    Random(2000 + i),
                    null
                )
            )
        }
        assertTrue("reading_pick_word" in readingFamilies, "нет reading_pick_word: $readingFamilies")
        repeat(60) { i ->
            readingFamilies += RepeatAvoidance.family(
                reading.generate(
                    DifficultyProfile(10, 0, forceEasier = false, recentAccuracy = 0.7),
                    Random(2500 + i),
                    SkillTag.READ_ANTONYM
                )
            )
        }
        assertTrue("reading_antonym" in readingFamilies, "нет reading_antonym: $readingFamilies")

        val logicFamilies = mutableSetOf<String>()
        repeat(100) { i ->
            logicFamilies += RepeatAvoidance.family(
                logic.generate(
                    DifficultyProfile(11, 0, forceEasier = false, recentAccuracy = 0.8),
                    Random(3000 + i),
                    SkillTag.LOGIC_ANALOGY
                )
            )
        }
        assertTrue("logic_classify" in logicFamilies, "нет logic_classify: $logicFamilies")

        val englishFamilies = mutableSetOf<String>()
        repeat(100) { i ->
            englishFamilies += RepeatAvoidance.family(
                english.generate(
                    DifficultyProfile(10, 0, forceEasier = false, recentAccuracy = 0.8),
                    Random(4000 + i),
                    SkillTag.ENG_VOCAB
                )
            )
        }
        assertTrue("english_topic_group" in englishFamilies, "нет english_topic_group: $englishFamilies")
    }

    @Test
    fun engineAvoidsImmediateFamilyRepeatsWhenAlternativesExist() {
        val engine = TaskEngine(random = Random(77))
        val enabled = setOf(TaskCategory.MATH)
        var last: TaskCategory? = null
        val families = mutableListOf<String>()
        repeat(24) {
            val task = engine.nextTask(
                TaskRequest(
                    ageYears = 11,
                    enabledCategories = enabled,
                    lastCategory = last
                )
            )
            families += RepeatAvoidance.family(task)
            last = task.category
        }
        val consecutiveRepeatShare = families.zipWithNext().count { (a, b) -> a == b }.toDouble() / (families.size - 1)
        assertTrue(
            consecutiveRepeatShare < 0.35,
            "слишком много подряд одинаковых families: $families"
        )
    }
}
