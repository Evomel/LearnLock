package com.learnlock.taskengine

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DefinitionCatalogTest {

    @Test
    fun resourcesLoadEnoughTermsPerSubject() {
        assertTrue(DefinitionCatalog.entries(DefinitionCatalog.Subject.RUSSIAN).size >= 90)
        assertTrue(DefinitionCatalog.entries(DefinitionCatalog.Subject.MATH).size >= 90)
        (1..6).forEach { grade ->
            val ru = DefinitionCatalog.entries(DefinitionCatalog.Subject.RUSSIAN).count { it.minGrade == grade }
            val math = DefinitionCatalog.entries(DefinitionCatalog.Subject.MATH).count { it.minGrade == grade }
            assertTrue(ru >= 15, "RU grade=$grade: $ru")
            assertTrue(math >= 15, "MATH grade=$grade: $math")
        }
    }

    @Test
    fun contentGradeMatchesSchoolBands() {
        assertEquals(1, DefinitionCatalog.contentGrade(7))
        assertEquals(2, DefinitionCatalog.contentGrade(8))
        assertEquals(3, DefinitionCatalog.contentGrade(9))
        assertEquals(4, DefinitionCatalog.contentGrade(11))
        assertEquals(5, DefinitionCatalog.contentGrade(12))
        assertEquals(6, DefinitionCatalog.contentGrade(15))
    }

    @Test
    fun youngerPoolExcludesSeniorTerms() {
        val juniorRu = DefinitionCatalog.poolForAge(DefinitionCatalog.Subject.RUSSIAN, 7)
            .map { it.term.lowercase() }
        assertTrue("гласная" in juniorRu)
        assertFalse("топоним" in juniorRu)
        assertFalse("метафора" in juniorRu)

        val juniorMath = DefinitionCatalog.poolForAge(DefinitionCatalog.Subject.MATH, 7)
            .map { it.term.lowercase() }
        assertTrue("сумма" in juniorMath)
        assertFalse("гипотенуза" in juniorMath)
    }

    @Test
    fun seniorPoolIncludesToponymAndHypotenuse() {
        val seniorRu = DefinitionCatalog.poolForAge(DefinitionCatalog.Subject.RUSSIAN, 14)
            .map { it.term.lowercase() }
        assertTrue("топоним" in seniorRu || "антропоним" in seniorRu)
        assertTrue("метафора" in seniorRu || "гипербола" in seniorRu)

        val seniorMath = DefinitionCatalog.poolForAge(DefinitionCatalog.Subject.MATH, 14)
            .map { it.term.lowercase() }
        assertTrue("гипотенуза" in seniorMath)
        assertTrue("пропорция" in seniorMath)
    }

    @Test
    fun generatedDefinitionTasksHaveFourDistinctChoices() {
        val reading = VocabularyReadingProvider()
        val math = ContextualMathProvider()
        listOf(7, 9, 11, 14).forEach { age ->
            val profile = DifficultyProfile(age, 0, forceEasier = false, recentAccuracy = 0.7)
            repeat(30) { i ->
                val ru = reading.generate(profile, Random(age * 1000 + i), SkillTag.READ_DEFINE)
                assertEquals(SkillTag.READ_DEFINE, ru.skillTag)
                assertEquals(4, ru.choices.size, ru.prompt)
                assertTrue(ru.matches(ru.acceptedAnswers.first()), ru.prompt)

                val m = math.generate(profile, Random(age * 2000 + i), SkillTag.MATH_DEFINE)
                assertEquals(SkillTag.MATH_DEFINE, m.skillTag)
                assertEquals(4, m.choices.size, m.prompt)
                assertTrue(m.matches(m.acceptedAnswers.first()), m.prompt)
            }
        }
    }

    @Test
    fun curriculumAllowsDefinitionsAcrossAges() {
        listOf(5, 7, 8, 10, 14).forEach { age ->
            assertTrue(AgeCurriculum.isSkillAllowed(age, SkillTag.READ_DEFINE), "RU age=$age")
            assertTrue(AgeCurriculum.isSkillAllowed(age, SkillTag.MATH_DEFINE), "MATH age=$age")
        }
    }
}
