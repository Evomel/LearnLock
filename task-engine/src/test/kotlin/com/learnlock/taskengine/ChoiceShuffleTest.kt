package com.learnlock.taskengine

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Верный ответ не должен систематически оказываться в первой кнопке.
 */
class ChoiceShuffleTest {

    @Test
    fun correctAnswerNotStuckAtFirstButton() {
        val engine = TaskEngine(random = Random(2026))
        val firstSlotHits = IntArray(4)
        var choiceTasks = 0
        var last: TaskCategory? = null
        repeat(400) { i ->
            val task = engine.nextTask(
                TaskRequest(
                    ageYears = 9 + (i % 4),
                    lastCategory = last
                )
            )
            last = task.category
            if (task.inputType != AnswerInputType.CHOICE || task.choices.size < 2) return@repeat
            choiceTasks++
            val idx = task.choices.indexOfFirst { choice ->
                task.acceptedAnswers.any { Task.normalize(it) == Task.normalize(choice.label) }
            }
            assertTrue(idx >= 0, task.prompt)
            firstSlotHits[idx.coerceAtMost(3)]++
        }
        assertTrue(choiceTasks >= 80, "мало CHOICE задач: $choiceTasks")
        val shareFirst = firstSlotHits[0].toDouble() / choiceTasks
        assertTrue(
            shareFirst < 0.45,
            "верный ответ слишком часто в первой кнопке: ${(shareFirst * 100).toInt()}% ($choiceTasks задач)"
        )
        // хотя бы два разных слота должны встречаться
        assertTrue(firstSlotHits.count { it > 0 } >= 2, firstSlotHits.contentToString())
    }

    @Test
    fun logicSequencesAlwaysHaveFourChoicesIncludingNegatives() {
        val provider = ExpandedLogicProvider()
        // Высокий level чаще даёт отрицательный шаг (2, 0, -2, -4, …)
        val profile = DifficultyProfile(14, 0, forceEasier = false, recentAccuracy = 0.9)
        repeat(120) { i ->
            val task = provider.generate(profile, Random(10_000 + i), SkillTag.LOGIC_SEQ)
            assertTrue(
                task.choices.size == 4,
                "ожидали 4 варианта, есть ${task.choices.size}: ${task.prompt} / ${task.choices}"
            )
            assertTrue(
                task.choices.map { Task.normalize(it.label) }.distinct().size == 4,
                "дубли вариантов: ${task.choices} / ${task.prompt}"
            )
            assertTrue(
                task.acceptedAnswers.any { ans ->
                    task.choices.any { Task.normalize(it.label) == Task.normalize(ans) }
                },
                task.prompt
            )
        }
    }

    @Test
    fun growingPatternAnswerIsUniqueGroupOfFour() {
        val provider = ExpandedLogicProvider()
        val profile = DifficultyProfile(12, 0, forceEasier = false, recentAccuracy = 0.8)
        var growingSeen = 0
        repeat(80) { i ->
            val task = provider.generate(profile, Random(50_000 + i), SkillTag.LOGIC_PATTERN)
            if (!task.id.startsWith("logic-grow-")) return@repeat
            growingSeen++
            assertEquals(4, task.choices.size, task.prompt)
            val answer = task.acceptedAnswers.first()
            val parts = answer.split(Regex("\\s+")).filter { it.isNotEmpty() }
            assertEquals(4, parts.size, "ответ должен быть группой из 4: $answer / ${task.prompt}")
            assertTrue(parts.distinct().size == 1, "все 4 фигуры в ответе одинаковые: $answer")
            // В условии уже были группы 1, 2, 3 — фигура ответа должна быть новой
            val usedInPrompt = Regex("[●■▲◆★♥]")
                .findAll(task.prompt.substringBeforeLast("?"))
                .map { it.value }
                .toSet()
            assertTrue(
                parts.first() !in usedInPrompt,
                "фигура ответа уже была в условии: $answer / ${task.prompt}"
            )
            assertTrue(
                task.choices.count { Task.normalize(it.label) == Task.normalize(answer) } == 1,
                "верный ответ должен быть ровно в одной кнопке: ${task.choices}"
            )
        }
        assertTrue(growingSeen >= 10, "мало growing-задач: $growingSeen")
    }

    @Test
    fun missingLetterDistractorsMatchLetterClass() {
        val provider = VocabularyReadingProvider()
        val profile = DifficultyProfile(9, 0, forceEasier = false, recentAccuracy = 0.7)
        var vowelTasks = 0
        var consonantTasks = 0
        repeat(80) { i ->
            val task = provider.generate(profile, Random(70_000 + i), SkillTag.READ_LETTER)
            assertEquals(SkillTag.READ_LETTER, task.skillTag)
            assertEquals(4, task.choices.size, task.prompt)
            if (!task.id.startsWith("read-miss-")) return@repeat
            val answer = task.acceptedAnswers.first().uppercase().single()
            val labels = task.choices.map { it.label.uppercase().single() }
            if (SchoolVocabulary.isVowel(answer)) {
                vowelTasks++
                assertTrue(
                    labels.all { SchoolVocabulary.isVowel(it) },
                    "для гласной «$answer» попали не гласные: $labels / ${task.prompt}"
                )
            } else {
                consonantTasks++
                assertTrue(
                    labels.none { SchoolVocabulary.isVowel(it) || SchoolVocabulary.isSign(it) },
                    "для согласной «$answer» попали гласные/знаки: $labels / ${task.prompt}"
                )
            }
        }
        assertTrue(vowelTasks >= 20, "мало заданий на гласную: $vowelTasks")
        assertTrue(consonantTasks >= 1 || vowelTasks >= 40, "нет разноса классов: v=$vowelTasks c=$consonantTasks")
    }

    @Test
    fun synonymAnswerIsShuffled() {
        val provider = VocabularyReadingProvider()
        val profile = DifficultyProfile(12, 0, forceEasier = false, recentAccuracy = 0.8)
        var first = 0
        repeat(80) { i ->
            val task = provider.generate(profile, Random(i * 17 + 3), SkillTag.READ_SYNONYM)
            val idx = task.choices.indexOfFirst {
                Task.normalize(it.label) == Task.normalize(task.acceptedAnswers.first())
            }
            if (idx == 0) first++
        }
        assertTrue(first in 5..55, "синоним: first=$first/80")
    }

    @Test
    fun antonymAnswerIsShuffled() {
        val provider = VocabularyReadingProvider()
        val profile = DifficultyProfile(12, 0, forceEasier = false, recentAccuracy = 0.8)
        var first = 0
        repeat(80) { i ->
            val task = provider.generate(profile, Random(i * 19 + 5), SkillTag.READ_ANTONYM)
            val idx = task.choices.indexOfFirst {
                Task.normalize(it.label) == Task.normalize(task.acceptedAnswers.first())
            }
            if (idx == 0) first++
        }
        assertTrue(first in 5..55, "антоним: first=$first/80")
    }

    @Test
    fun textWithAnswerNeverInventUnderscoreFillers() {
        val choices = TaskChoices.withAnswer(
            answer = "went",
            wrong = listOf("gone"),
            random = Random(1),
            total = 4
        )
        assertEquals(2, choices.size, choices.toString())
        assertTrue(choices.none { Regex("""_\d+$""").containsMatchIn(it.label) }, choices.toString())
        assertTrue(choices.any { Task.normalize(it.label) == "went" })
    }

    @Test
    fun numericWithAnswerStillPadsWithNeighbors() {
        val choices = TaskChoices.withAnswer(
            answer = "10",
            wrong = emptyList(),
            random = Random(2),
            total = 4
        )
        assertEquals(4, choices.size)
        assertTrue(choices.any { it.label == "10" })
    }
}
