package com.learnlock.taskengine

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * P0: ключи MATH_MIX и пределы произведения для устных ×-задач.
 */
class MathMixCorrectnessTest {

    private val generator = MathTemplateGenerator()

    @Test
    fun everyMixTemplateHasAnswerExpr() {
        val mix = TemplateCatalog.mathTemplates().filter { it.skillTag == SkillTag.MATH_MIX }
        assertTrue(mix.isNotEmpty(), "нет MATH_MIX шаблонов")
        mix.forEach { entry ->
            assertNotNull(
                entry.answerExpr?.takeIf { it.isNotBlank() },
                "у MATH_MIX нет answerExpr: ${entry.template}"
            )
        }
    }

    @Test
    fun mixAnswersMatchAnswerExprAcrossAgesAndSeeds() {
        val mix = TemplateCatalog.mathTemplates().filter { it.skillTag == SkillTag.MATH_MIX }
        val ages = listOf(9, 10, 11, 12, 14)
        mix.forEach { entry ->
            ages.forEach { age ->
                if (!AgeCurriculum.isSkillAllowed(age, SkillTag.MATH_MIX)) return@forEach
                val profile = DifficultyProfile(age, 0, forceEasier = false, recentAccuracy = 0.7)
                repeat(20) { i ->
                    val seed = age * 10_000 + entry.template.hashCode() + i * 17
                    val task = generator.generate(entry, profile, Random(seed))
                    assertEquals(SkillTag.MATH_MIX, task.skillTag, task.prompt)
                    val expected = expectedFromPromptAndExpr(entry, task.prompt)
                        ?: fail("не удалось восстановить ожидаемый ответ: expr=${entry.answerExpr} prompt=${task.prompt}")
                    assertEquals(
                        Task.normalize(expected),
                        Task.normalize(task.acceptedAnswers.first()),
                        "expr=${entry.answerExpr} prompt=${task.prompt}"
                    )
                    assertTrue(task.matches(expected), task.prompt)
                }
            }
        }
    }

    @Test
    fun umnozhTemplateNoLongerYieldsAddSubWrongKey() {
        val entry = TemplateCatalog.mathTemplates().first {
            it.skillTag == SkillTag.MATH_MIX && "умнож" in it.template.lowercase()
        }
        assertEquals("a*b+c", entry.answerExpr?.replace(" ", ""))
        val profile = DifficultyProfile(11, 0, forceEasier = false, recentAccuracy = 0.8)
        repeat(40) { i ->
            val task = generator.generate(entry, profile, Random(7000 + i))
            val nums = Regex("""\d+""").findAll(task.prompt).map { it.value.toInt() }.toList()
            assertTrue(nums.size >= 3, task.prompt)
            val (a, b, c) = Triple(nums[0], nums[1], nums[2])
            val correct = a * b + c
            val wrongLegacy = a + b - c
            assertEquals(correct.toString(), task.acceptedAnswers.first(), task.prompt)
            if (wrongLegacy != correct) {
                assertTrue(!task.matches(wrongLegacy.toString()), "legacy key пролез: ${task.prompt}")
            }
        }
    }

    @Test
    fun productMixOperandsStayWithinMaxProduct() {
        val productMix = TemplateCatalog.mathTemplates().filter {
            it.skillTag == SkillTag.MATH_MIX && it.needsProductOperands()
        }
        assertTrue(productMix.isNotEmpty())
        listOf(9, 10, 12).forEach { age ->
            val maxProduct = AgeCurriculum.maxProduct(age)
            val maxFactor = AgeCurriculum.maxOperand(age, SkillTag.MATH_MUL)
            val profile = DifficultyProfile(age, 0, forceEasier = false, recentAccuracy = 0.75)
            productMix.forEach { entry ->
                repeat(30) { i ->
                    val task = generator.generate(entry, profile, Random(age * 500 + i * 31 + entry.level))
                    val mul = Regex("""(\d+)\s*[×x*]\s*(\d+)""", RegexOption.IGNORE_CASE).find(task.prompt)
                    if (mul != null) {
                        val a = mul.groupValues[1].toInt()
                        val b = mul.groupValues[2].toInt()
                        assertTrue(a <= maxFactor, "a=$a age=$age ${task.prompt}")
                        assertTrue(b <= maxFactor, "b=$b age=$age ${task.prompt}")
                        assertTrue(a * b <= maxProduct, "prod=${a * b} max=$maxProduct ${task.prompt}")
                    } else if ("умнож" in task.prompt.lowercase()) {
                        val nums = Regex("""\d+""").findAll(task.prompt).map { it.value.toInt() }.toList()
                        assertTrue(nums.size >= 2, task.prompt)
                        val a = nums[0]
                        val b = nums[1]
                        assertTrue(a * b <= maxProduct, "prod=${a * b} max=$maxProduct ${task.prompt}")
                    }
                }
            }
        }
    }

    /**
     * Восстанавливает ожидаемый ответ из чисел промпта и [TemplateEntry.answerExpr].
     * Для money-задач сравнивает price/money из текста.
     */
    private fun expectedFromPromptAndExpr(entry: TemplateEntry, prompt: String): String? {
        val expr = entry.answerExpr?.replace(" ", "").orEmpty()
        val nums = Regex("""\d+""").findAll(prompt).map { it.value.toInt() }.toList()
        return when (expr) {
            "a*b+c" -> {
                val mul = Regex("""(\d+)\s*[×x*]\s*(\d+)""", RegexOption.IGNORE_CASE).find(prompt)
                if (mul != null) {
                    val a = mul.groupValues[1].toInt()
                    val b = mul.groupValues[2].toInt()
                    val after = prompt.substring(mul.range.last + 1)
                    val c = Regex("""\d+""").find(after)?.value?.toInt()
                        ?: nums.getOrNull(2)
                        ?: return null
                    (a * b + c).toString()
                } else {
                    // «умножь a на b, затем прибавь c»
                    if (nums.size < 3) return null
                    (nums[0] * nums[1] + nums[2]).toString()
                }
            }
            "a-b+c" -> {
                if (nums.size < 3) return null
                (nums[0] - nums[1] + nums[2]).toString()
            }
            "a+b-c" -> {
                if (nums.size < 3) return null
                (nums[0] + nums[1] - nums[2]).toString()
            }
            "shortfall", "money>=price" -> {
                if (nums.size < 2) return null
                val price = nums[0]
                val money = nums[1]
                (price - money).coerceAtLeast(0).toString()
            }
            else -> null
        }
    }
}
