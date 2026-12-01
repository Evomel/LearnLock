package com.learnlock.taskengine

import kotlin.random.Random

/**
 * Банк определений «термин ↔ формулировка» для русского и математики.
 *
 * Ресурсы: `/definitions/russian.txt`, `/definitions/math.txt`
 * Формат строки: `minGrade|термин|определение` (minGrade 1..6).
 */
object DefinitionCatalog {

    enum class Subject { RUSSIAN, MATH }

    data class Entry(
        val minGrade: Int,
        val term: String,
        val definition: String,
        val subject: Subject
    )

    private val russian: List<Entry> by lazy { load("/definitions/russian.txt", Subject.RUSSIAN) }
    private val math: List<Entry> by lazy { load("/definitions/math.txt", Subject.MATH) }

    fun entries(subject: Subject): List<Entry> = when (subject) {
        Subject.RUSSIAN -> russian
        Subject.MATH -> math
    }

    /**
     * Ориентир «класса контента» по возрасту:
     * 1–4 НОО, 5–6 — основная школа (без отдельного 7–11 контента).
     */
    fun contentGrade(ageYears: Int): Int = when {
        ageYears <= 7 -> 1
        ageYears == 8 -> 2
        ageYears == 9 -> 3
        ageYears <= 11 -> 4
        ageYears <= 13 -> 5
        else -> 6
    }

    /**
     * Пул терминов для возраста: накопительно, но без совсем «малышовых»
     * определений у подростков (иначе задание слишком лёгкое).
     */
    fun poolForAge(subject: Subject, ageYears: Int): List<Entry> {
        val high = contentGrade(ageYears)
        val low = when {
            high <= 2 -> 1
            high <= 4 -> (high - 1).coerceAtLeast(1)
            else -> (high - 2).coerceAtLeast(3)
        }
        return entries(subject).filter { it.minGrade in low..high }
    }

    /**
     * CHOICE-задача: дано определение, выбрать термин.
     * Дистракторы — другие термины того же предмета из возрастного пула.
     */
    fun generateTask(
        subject: Subject,
        ageYears: Int,
        level: Int,
        random: Random
    ): Task {
        val skill = when (subject) {
            Subject.RUSSIAN -> SkillTag.READ_DEFINE
            Subject.MATH -> SkillTag.MATH_DEFINE
        }
        val category = skill.category
        val pool = poolForAge(subject, ageYears)
            .ifEmpty { entries(subject).filter { it.minGrade == 1 } }
        require(pool.size >= 4) {
            "мало определений $subject для возраста $ageYears: ${pool.size}"
        }
        val item = pool.random(random)
        val wrong = pool.asSequence()
            .filter { Task.normalize(it.term) != Task.normalize(item.term) }
            .map { it.term }
            .distinctBy { Task.normalize(it) }
            .shuffled(random)
            .take(3)
            .toList()
        require(wrong.size == 3) {
            "не удалось набрать 3 дистрактора для «${item.term}» ($subject age=$ageYears)"
        }
        val subjectHint = when (subject) {
            Subject.RUSSIAN -> "Это термин из русского языка"
            Subject.MATH -> "Это термин из математики"
        }
        return Task(
            id = when (subject) {
                Subject.RUSSIAN -> "read-def-${item.minGrade}-${item.term}"
                Subject.MATH -> "math-def-${item.minGrade}-${item.term}"
            },
            category = category,
            prompt = "Как называется?\n${item.definition}",
            inputType = AnswerInputType.CHOICE,
            choices = TaskChoices.withAnswer(item.term, wrong, random),
            acceptedAnswers = listOf(item.term),
            hint = subjectHint,
            hints = Task.buildHints(
                "Прочитай определение внимательно",
                subjectHint
            ),
            difficultyLevel = level,
            skillTag = skill
        )
    }

    private fun load(path: String, subject: Subject): List<Entry> {
        val stream = DefinitionCatalog::class.java.getResourceAsStream(path)
            ?: error("Missing resource $path")
        return stream.bufferedReader(Charsets.UTF_8).useLines { lines ->
            lines
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.startsWith("#") }
                .mapNotNull { line ->
                    val parts = line.split('|', limit = 3)
                    if (parts.size != 3) return@mapNotNull null
                    val grade = parts[0].trim().toIntOrNull()?.coerceIn(1, 6) ?: return@mapNotNull null
                    val term = parts[1].trim()
                    val definition = parts[2].trim()
                    if (term.isEmpty() || definition.isEmpty()) null
                    else Entry(grade, term, definition, subject)
                }
                .toList()
        }
    }
}
