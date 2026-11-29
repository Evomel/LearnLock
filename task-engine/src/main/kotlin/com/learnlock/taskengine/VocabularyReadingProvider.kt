package com.learnlock.taskengine

import kotlin.random.Random

/**
 * Генератор задач [TaskCategory.READING]:
 * пропущенная буква ([SchoolVocabulary]), «лишнее слово» из [VocabularyDatabase], синонимы.
 *
 * Антиповтор формулировок выполняет [TaskEngine].
 */
class VocabularyReadingProvider(
    private val vocab: VocabularyDatabase = VocabularyDatabase()
) : TaskProvider {
    override val category: TaskCategory = TaskCategory.READING

    private data class SynonymSet(
        val word: String,
        val answer: String,
        val nearWrong: List<String>
    )

    private data class AntonymSet(
        val word: String,
        val answer: String,
        val nearWrong: List<String>
    )

    private val synonyms = listOf(
        SynonymSet("большой", "огромный", listOf("маленький", "высокий", "тяжёлый")),
        SynonymSet("грустный", "печальный", listOf("весёлый", "тихий", "сердитый")),
        SynonymSet("быстрый", "скорый", listOf("медленный", "резкий", "короткий")),
        SynonymSet("умный", "разумный", listOf("глупый", "хитрый", "смелый")),
        SynonymSet("храбрый", "смелый", listOf("трусливый", "сильный", "добрый")),
        SynonymSet("аккуратно", "тщательно", listOf("небрежно", "быстро", "тихо")),
        SynonymSet("интересный", "занимательный", listOf("скучный", "смешной", "редкий")),
        SynonymSet("прекрасный", "замечательный", listOf("плохой", "обычный", "яркий")),
        SynonymSet("медленно", "неторопливо", listOf("быстро", "тихо", "редко")),
        SynonymSet("приветливо", "дружелюбно", listOf("злобно", "строго", "мягко")),
        SynonymSet("красивый", "прекрасный", listOf("уродливый", "яркий", "чистый")),
        SynonymSet("тихий", "спокойный", listOf("громкий", "быстрый", "резкий")),
        SynonymSet("честный", "правдивый", listOf("хитрый", "ложный", "ленивый")),
        SynonymSet("тёплый", "горячий", listOf("холодный", "мягкий", "сырой")),
        SynonymSet("осторожно", "бережно", listOf("громко", "быстро", "небрежно")),
        SynonymSet("редкий", "нечастый", listOf("частый", "дальний", "мелкий"))
    )

    private val antonyms = listOf(
        AntonymSet("большой", "маленький", listOf("огромный", "широкий", "высокий")),
        AntonymSet("весёлый", "грустный", listOf("радостный", "шумный", "быстрый")),
        AntonymSet("день", "ночь", listOf("утро", "свет", "закат")),
        AntonymSet("быстро", "медленно", listOf("резко", "скоро", "рано")),
        AntonymSet("тёплый", "холодный", listOf("горячий", "мягкий", "сухой")),
        AntonymSet("высокий", "низкий", listOf("длинный", "тонкий", "ровный")),
        AntonymSet("добрый", "злой", listOf("смелый", "ласковый", "честный")),
        AntonymSet("светлый", "тёмный", listOf("яркий", "чистый", "блестящий")),
        AntonymSet("полный", "пустой", listOf("целый", "ровный", "глубокий")),
        AntonymSet("широкий", "узкий", listOf("длинный", "большой", "просторный"))
    )

    private val oddHintByCategory = mapOf(
        "animal" to "Три слова — животные",
        "food" to "Три слова — еда",
        "school" to "Три слова — школа/учёба",
        "place" to "Три слова — места",
        "nature" to "Три слова — природа",
        "clothes" to "Три слова — одежда",
        "family" to "Три слова — семья",
        "color" to "Три слова — цвета",
        "sport" to "Три слова — спорт",
        "transport" to "Три слова — транспорт",
        "abstract" to "Три слова — отвлечённые понятия",
        "science" to "Три слова — наука",
        "logic" to "Три слова — логика",
        "tech" to "Три слова — технологии",
        "society" to "Три слова — общество"
    )

    override fun generate(
        profile: DifficultyProfile,
        random: Random,
        preferredSkill: SkillTag?
    ): Task {
        val level = profile.level()
        val skill = AgeCurriculum.clampSkill(profile.ageYears, preferredSkill, category)
            ?: pickSkill(profile.ageYears, random)
        return when (skill) {
            SkillTag.READ_LETTER -> if (level >= 4 && random.nextInt(4) == 0) wordByLetter(level, random) else missingLetter(profile, level, random)
            SkillTag.READ_ODD -> oddOne(level, random)
            SkillTag.READ_SYNONYM -> synonym(level, random)
            SkillTag.READ_ANTONYM -> antonym(level, random)
            else -> missingLetter(profile, level, random)
        }
    }

    /** Выбор навыка чтения по возрасту: синонимы — не раньше ориентира 2 класса. */
    private fun pickSkill(ageYears: Int, random: Random): SkillTag {
        val allowed = AgeCurriculum.allowedSkills(ageYears)
            .filter { it.category == category }
        return allowed.random(random)
    }

    /** Задание: угадать пропущенную букву в словарном слове. */
    private fun missingLetter(profile: DifficultyProfile, level: Int, random: Random): Task {
        val words = SchoolVocabulary.letterWordsForAge(profile.ageYears)
            .ifEmpty { SchoolVocabulary.letterWordsForAge(8) }
        val word = words.random(random)
        val item = SchoolVocabulary.toWordItem(word, random)
            ?: error("слово «$word» не подходит для пропуска буквы")
        val chars = item.word.toCharArray()
        val missing = chars[item.missingIndex]
        chars[item.missingIndex] = '_'
        val promptWord = chars.concatToString()
        // Дистракторы того же класса: гласная → гласные, согласная → согласные.
        val peers = SchoolVocabulary.sameClassLetters(missing)
        val distractors = peers.shuffled(random).take(3).map { it.toString() }
        require(distractors.size >= 3) {
            "мало букв того же класса для «$missing» в $promptWord (peers=${peers.size})"
        }
        return Task(
            id = "read-miss-${item.word}",
            category = category,
            prompt = TextVariator(random).pick(listOf(
                "Какая буква пропущена: $promptWord?",
                "Вставь пропущенную букву: $promptWord",
                "Какая буква стоит на месте пропуска: $promptWord?"
            )),
            inputType = AnswerInputType.CHOICE,
            choices = TaskChoices.withAnswer(missing.toString(), distractors, random),
            acceptedAnswers = listOf(missing.toString()),
            hint = "Это словарное слово — произнеси и вспомни написание",
            hints = Task.buildHints(
                "Произнеси слово по слогам",
                "Это словарное слово — произнеси и вспомни написание"
            ),
            difficultyLevel = level,
            skillTag = SkillTag.READ_LETTER
        )
    }

    /** Выбери слово на нужную букву — короткий и более «игровой» вариант READ_LETTER. */
    private fun wordByLetter(level: Int, random: Random): Task {
        val vLevel = levelForVocab(level)
        val categories = vocab.categories(vLevel).toList()
            .filter { vocab.distinctWords(vLevel, it).count { word -> word.firstOrNull()?.isLetter() == true } >= 4 }
        if (categories.isEmpty()) {
            val letter = "А"
            return Task(
                id = "read-letter-pick-fallback-$letter",
                category = category,
                prompt = "Какое слово начинается на букву $letter?",
                inputType = AnswerInputType.CHOICE,
                choices = TaskChoices.withAnswer("арбуз", listOf("дом", "кот", "мяч"), random),
                acceptedAnswers = listOf("арбуз"),
                hint = "Смотри на первую букву слова",
                hints = Task.buildHints("Прочитай слова вслух", "Смотри на первую букву слова"),
                difficultyLevel = level,
                skillTag = SkillTag.READ_LETTER
            )
        }

        val categoryName = categories.random(random)
        val words = vocab.distinctWords(vLevel, categoryName)
            .filter { it.firstOrNull()?.isLetter() == true }
            .shuffled(random)
        val answer = words.first()
        val letter = answer.first().uppercaseChar()
        val wrong = words.drop(1)
            .filter { it.first().uppercaseChar() != letter }
            .take(6)
            .ifEmpty { vocab.categories(vLevel).flatMap { vocab.distinctWords(vLevel, it) }.filter { it.firstOrNull()?.uppercaseChar() != letter }.take(6) }
        return Task(
            id = "read-letter-pick-$categoryName-$letter-${answer.hashCode()}",
            category = category,
            prompt = "Какое слово начинается на букву $letter?",
            inputType = AnswerInputType.CHOICE,
            choices = TaskChoices.withAnswer(answer, wrong, random),
            acceptedAnswers = listOf(answer),
            hint = "Смотри на первую букву слова",
            hints = Task.buildHints("Прочитай слова вслух", "Смотри на первую букву слова"),
            difficultyLevel = level,
            skillTag = SkillTag.READ_LETTER
        )
    }

    /** Соответствие числового уровня файлу словаря [VocabularyDatabase]. */
    private fun levelForVocab(level: Int): VocabularyDatabase.Level = when {
        level <= 3 -> VocabularyDatabase.Level.EASY
        level <= 6 -> VocabularyDatabase.Level.MEDIUM
        else -> VocabularyDatabase.Level.HARD
    }

    /**
     * «Лишнее слово»: три слова одной категории из БД и одно из другой.
     */
    private fun oddOne(level: Int, random: Random): Task {
        val vLevel = levelForVocab(level)
        val cats = vocab.categories(vLevel).toList()
            .filter { vocab.distinctWords(vLevel, it).size >= 4 }
        if (cats.isEmpty()) return oddOneFallback(level, random)

        val baseCat = cats.random(random)
        val oddCat = cats.filter { it != baseCat }.randomOrNull(random)
            ?: return oddOneFallback(level, random)
        val baseWords = vocab.pickDistinct(vLevel, baseCat, 3, random)
        if (baseWords.size < 3) return oddOneFallback(level, random)
        val oddPool = vocab.distinctWords(vLevel, oddCat).filter { it !in baseWords }
        val oddWord = oddPool.randomOrNull(random) ?: return oddOneFallback(level, random)

        val mixed = baseWords + oddWord
        if (mixed.distinct().size != mixed.size) return oddOneFallback(level, random)
        val choices = TaskChoices.shuffled(mixed, random)
        return Task(
            id = "read-odd-$baseCat-$oddCat-$oddWord",
            category = category,
            prompt = "${TextVariator(random).askOdd()}?\n${choices.joinToString(", ") { it.label }}",
            inputType = AnswerInputType.CHOICE,
            choices = choices,
            acceptedAnswers = listOf(oddWord),
            hint = oddHintByCategory[baseCat] ?: "Три слова из одной категории, одно — нет",
            hints = Task.buildHints(
                "Найди слово не из общей группы",
                oddHintByCategory[baseCat] ?: "Три слова из одной категории, одно — нет"
            ),
            difficultyLevel = level,
            skillTag = SkillTag.READ_ODD
        )
    }

    /** Резервный набор «лишнее слово», если словарь недоступен или пуст. */
    private fun oddOneFallback(level: Int, random: Random): Task {
        val groups = listOf(
            Triple(listOf("яблоко", "ягода", "малина"), "топор", "Три слова — плоды/ягоды"),
            Triple(listOf("собака", "корова", "лягушка"), "тетрадь", "Три слова — животные"),
            Triple(listOf("тетрадь", "пенал", "карандаш"), "морковь", "Три слова — школьные предметы"),
            Triple(listOf("январь", "февраль", "сентябрь"), "улица", "Три слова — месяцы"),
            Triple(listOf("понедельник", "вторник", "пятница"), "магазин", "Три слова — дни недели"),
            Triple(listOf("кровать", "шкаф", "стул"), "слива", "Три слова — мебель"),
            Triple(listOf("молоко", "сыр", "йогурт"), "трамвай", "Три слова — молочные продукты"),
            Triple(listOf("берёза", "дуб", "сосна"), "карандаш", "Три слова — деревья"),
            Triple(listOf("река", "озеро", "море"), "варежки", "Три слова — водоёмы")
        )
        val (base, odd, hint) = groups.random(random)
        val choices = TaskChoices.shuffled(base + odd, random)
        return Task(
            id = "read-odd-fb-$odd",
            category = category,
            prompt = "${TextVariator(random).askOdd()}?\n${choices.joinToString(", ") { it.label }}",
            inputType = AnswerInputType.CHOICE,
            choices = choices,
            acceptedAnswers = listOf(odd),
            hint = hint,
            hints = Task.buildHints("Найди слово не из общей группы", hint),
            difficultyLevel = level,
            skillTag = SkillTag.READ_ODD
        )
    }

    /** Выбор синонима из заранее заданной тройки слов. */
    private fun synonym(level: Int, random: Random): Task {
        val item = synonyms.random(random)
        val answer = item.answer
        return Task(
            id = "read-syn-${item.word}",
            category = category,
            prompt = "Выбери синоним к слову «${item.word}»",
            inputType = AnswerInputType.CHOICE,
            choices = TaskChoices.withAnswer(answer, item.nearWrong, random),
            acceptedAnswers = listOf(answer),
            hint = "Синоним — слово с похожим смыслом",
            hints = Task.buildHints(
                "Ищи слово с близким значением, не наоборот",
                "Синоним — слово с похожим смыслом"
            ),
            difficultyLevel = level,
            skillTag = SkillTag.READ_SYNONYM
        )
    }

    /** Выбор антонима из заранее заданной тройки слов. */
    private fun antonym(level: Int, random: Random): Task {
        val item = antonyms.random(random)
        val answer = item.answer
        return Task(
            id = "read-ant-${item.word}",
            category = category,
            prompt = "Выбери слово с противоположным значением к «${item.word}»",
            inputType = AnswerInputType.CHOICE,
            choices = TaskChoices.withAnswer(answer, item.nearWrong, random),
            acceptedAnswers = listOf(answer),
            hint = "Антоним — слово с противоположным смыслом",
            hints = Task.buildHints(
                "Ищи не похожее по смыслу, а противоположное",
                "Антоним — слово с противоположным смыслом"
            ),
            difficultyLevel = level,
            skillTag = SkillTag.READ_ANTONYM
        )
    }
}