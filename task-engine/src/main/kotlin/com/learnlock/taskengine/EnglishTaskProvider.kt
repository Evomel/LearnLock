package com.learnlock.taskengine

import kotlin.random.Random

/**
 * Генератор заданий [TaskCategory.ENGLISH]:
 * словарь EN↔RU, Past Simple неправильных глаголов, три формы.
 */
class EnglishTaskProvider : TaskProvider {
    override val category: TaskCategory = TaskCategory.ENGLISH

    private data class TopicSet(
        val themeRu: String,
        val words: List<String>,
        val odd: String,
        val wrongThemeWords: List<String>
    )

    private val topicSets = listOf(
        TopicSet("животные", listOf("cat", "dog", "fox"), "book", listOf("book", "pen", "desk")),
        TopicSet("цвета", listOf("red", "blue", "green"), "milk", listOf("milk", "bread", "cake")),
        TopicSet("школа", listOf("book", "pen", "desk"), "apple", listOf("apple", "pear", "plum")),
        TopicSet("еда", listOf("milk", "bread", "cake"), "chair", listOf("chair", "table", "door")),
        TopicSet("погода", listOf("rain", "snow", "wind"), "pencil", listOf("pencil", "book", "chair")),
        TopicSet("тело", listOf("hand", "leg", "eye"), "window", listOf("window", "door", "table")),
        TopicSet("транспорт", listOf("bus", "train", "plane"), "cheese", listOf("cheese", "bread", "milk")),
        TopicSet("дом", listOf("door", "window", "chair"), "orange", listOf("orange", "apple", "pear")),
        TopicSet("природа", listOf("tree", "river", "flower"), "notebook", listOf("notebook", "pen", "desk")),
        TopicSet("семья", listOf("mother", "father", "sister"), "bread", listOf("bread", "cake", "milk")),
        TopicSet("игрушки", listOf("ball", "doll", "puzzle"), "winter", listOf("winter", "spring", "summer"))
    )

    override fun generate(
        profile: DifficultyProfile,
        random: Random,
        preferredSkill: SkillTag?
    ): Task {
        val skill = AgeCurriculum.clampSkill(profile.ageYears, preferredSkill, category)
            ?: pickSkill(profile.ageYears, random)
        return when (skill) {
            SkillTag.ENG_VOCAB -> if (profile.level() >= 4 && random.nextInt(4) == 0) topicOddOne(profile.level(), random) else vocabTask(profile.ageYears, profile.level(), random)
            SkillTag.ENG_IRREGULAR -> irregularPast(profile.ageYears, profile.level(), random)
            SkillTag.ENG_THREE_FORMS -> threeForms(profile.ageYears, profile.level(), random)
            else -> vocabTask(profile.ageYears, profile.level(), random)
        }
    }

    private fun pickSkill(ageYears: Int, random: Random): SkillTag {
        val allowed = AgeCurriculum.allowedSkills(ageYears)
            .filter { it.category == category }
        require(allowed.isNotEmpty()) {
            "нет ENGLISH-навыков для возраста $ageYears (категория должна быть отфильтрована)"
        }
        return allowed.random(random)
    }

    private fun vocabTask(ageYears: Int, level: Int, random: Random): Task {
        val pool = EnglishVocabulary.vocabForAge(ageYears)
            .ifEmpty { EnglishVocabulary.vocab }
        val entry = pool.random(random)
        val toRussian = random.nextBoolean()
        val prompt = if (toRussian) {
            "Как переводится «${entry.en}»?"
        } else {
            "Как по-английски: «${entry.ru}»?"
        }
        val answer = if (toRussian) entry.ru else entry.en
        val distractorPool = pool.filter { it.en != entry.en }
            .shuffled(random)
            .take(12)
        val wrong = if (toRussian) {
            distractorPool
                .sortedBy { kotlin.math.abs(it.ru.length - answer.length) }
                .map { it.ru }
                .distinct()
                .filter { Task.normalize(it) != Task.normalize(answer) }
        } else {
            distractorPool
                .sortedBy { kotlin.math.abs(it.en.length - answer.length) }
                .map { it.en }
                .distinct()
                .filter { Task.normalize(it) != Task.normalize(answer) }
        }.take(3)
        val soft = "Вспомни знакомое слово"
        val main = if (toRussian) "Выбери русский перевод" else "Выбери английское слово"
        return Task(
            id = "eng-vocab-${entry.en}-$toRussian",
            category = category,
            prompt = prompt,
            inputType = AnswerInputType.CHOICE,
            choices = TaskChoices.withAnswer(answer, wrong, random),
            acceptedAnswers = listOf(answer),
            hint = main,
            hints = Task.buildHints(soft, main),
            difficultyLevel = level,
            skillTag = SkillTag.ENG_VOCAB
        )
    }

    private fun topicOddOne(level: Int, random: Random): Task {
        val item = topicSets.random(random)
        val base = item.words.shuffled(random).take(3)
        val wrong = item.wrongThemeWords.random(random)
        return Task(
            id = "eng-topic-${item.themeRu}-${wrong}",
            category = category,
            prompt = "Какое слово лишнее?\n${(base + wrong).shuffled(random).joinToString(", ")}",
            inputType = AnswerInputType.CHOICE,
            choices = TaskChoices.shuffled(base + wrong, random),
            acceptedAnswers = listOf(wrong),
            hint = "Три слова из одной темы, одно — нет",
            hints = Task.buildHints("Подумай, какая тема объединяет слова", "Три слова из одной темы, одно — нет"),
            difficultyLevel = level,
            skillTag = SkillTag.ENG_VOCAB
        )
    }

    private fun irregularPast(ageYears: Int, level: Int, random: Random): Task {
        val pool = EnglishVocabulary.irregularForAge(ageYears)
            .ifEmpty { EnglishVocabulary.irregularVerbs.filter { it.band == 1 } }
        val verb = pool.random(random)
        val askRu = random.nextBoolean()
        val prompt = if (askRu) {
            "Past Simple глагола «${verb.base}» (${verb.ru})?"
        } else {
            "Какая форма Past Simple у глагола «${verb.base}»?"
        }
        val answer = verb.past
        val wrong = pool
            .filter { it.base != verb.base }
            .map { it.past }
            .distinct()
            .filter { Task.normalize(it) != Task.normalize(answer) }
            .sortedBy { kotlin.math.abs(it.length - answer.length) }
            .take(3)
        val soft = "Это неправильный глагол — форма не на -ed"
        val main = "Вспомни Past Simple для «${verb.base}»"
        return Task(
            id = "eng-irr-past-${verb.base}",
            category = category,
            prompt = prompt,
            inputType = AnswerInputType.CHOICE,
            choices = TaskChoices.withAnswer(answer, wrong, random),
            acceptedAnswers = listOf(answer),
            hint = soft,
            hints = Task.buildHints(soft, main),
            difficultyLevel = level,
            skillTag = SkillTag.ENG_IRREGULAR
        )
    }

    private fun threeForms(ageYears: Int, level: Int, random: Random): Task {
        val pool = EnglishVocabulary.irregularForAge(ageYears)
            .ifEmpty { EnglishVocabulary.irregularVerbs.filter { it.band <= 2 } }
        val verb = pool.random(random)
        val correct = "${verb.base} – ${verb.past} – ${verb.participle}"
        val distractors = pool.filter { it.base != verb.base }
            .sortedBy { kotlin.math.abs(it.base.length - verb.base.length) }
            .take(6)
            .map { other ->
            // типичные ошибки: перепутать past/pp или взять чужой past
            when (random.nextInt(3)) {
                0 -> "${verb.base} – ${other.past} – ${verb.participle}"
                1 -> "${verb.base} – ${verb.past} – ${other.participle}"
                else -> "${verb.base} – ${verb.participle} – ${verb.past}"
            }
        }.filter { Task.normalize(it) != Task.normalize(correct) }.distinct().take(3)
        val soft = "Нужны три формы: Infinitive / Past / Past Participle"
        val main = "Вспомни ряд форм для «${verb.base}» — не путай Past и Participle"
        return Task(
            id = "eng-3forms-${verb.base}",
            category = category,
            prompt = "Выбери верные три формы глагола «${verb.base}» (${verb.ru})",
            inputType = AnswerInputType.CHOICE,
            choices = TaskChoices.withAnswer(correct, distractors, random),
            acceptedAnswers = listOf(correct),
            hint = soft,
            hints = Task.buildHints(soft, main),
            difficultyLevel = level,
            skillTag = SkillTag.ENG_THREE_FORMS
        )
    }
}
