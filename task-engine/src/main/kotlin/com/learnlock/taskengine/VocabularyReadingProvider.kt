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
        val nearWrong: List<String>,
        /** Минимальный возраст, с которого набор доступен. */
        val minAge: Int = 8
    )

    private data class AntonymSet(
        val word: String,
        val answer: String,
        val nearWrong: List<String>,
        val minAge: Int = 8
    )

    private val synonyms = listOf(
        SynonymSet("большой", "огромный", listOf("маленький", "высокий", "тяжёлый"), minAge = 8),
        SynonymSet("грустный", "печальный", listOf("весёлый", "тихий", "сердитый"), minAge = 8),
        SynonymSet("быстрый", "скорый", listOf("медленный", "резкий", "короткий"), minAge = 8),
        SynonymSet("умный", "разумный", listOf("глупый", "хитрый", "смелый"), minAge = 8),
        SynonymSet("храбрый", "смелый", listOf("трусливый", "сильный", "добрый"), minAge = 8),
        SynonymSet("аккуратно", "тщательно", listOf("небрежно", "быстро", "тихо"), minAge = 8),
        SynonymSet("интересный", "занимательный", listOf("скучный", "смешной", "редкий"), minAge = 8),
        SynonymSet("прекрасный", "замечательный", listOf("плохой", "обычный", "яркий"), minAge = 8),
        SynonymSet("медленно", "неторопливо", listOf("быстро", "тихо", "редко"), minAge = 8),
        SynonymSet("приветливо", "дружелюбно", listOf("злобно", "строго", "мягко"), minAge = 8),
        SynonymSet("красивый", "прекрасный", listOf("уродливый", "яркий", "чистый"), minAge = 8),
        SynonymSet("тихий", "спокойный", listOf("громкий", "быстрый", "резкий"), minAge = 8),
        SynonymSet("честный", "правдивый", listOf("хитрый", "ложный", "ленивый"), minAge = 9),
        SynonymSet("тёплый", "горячий", listOf("холодный", "мягкий", "сырой"), minAge = 8),
        SynonymSet("осторожно", "бережно", listOf("громко", "быстро", "небрежно"), minAge = 8),
        SynonymSet("редкий", "нечастый", listOf("частый", "дальний", "мелкий"), minAge = 9),
        SynonymSet("важный", "существенный", listOf("случайный", "мелкий", "громкий"), minAge = 11),
        SynonymSet("точный", "корректный", listOf("примерный", "грубый", "быстрый"), minAge = 12),
        SynonymSet("понятный", "ясный", listOf("сложный", "скрытый", "длинный"), minAge = 11),
        SynonymSet("краткий", "лаконичный", listOf("подробный", "громкий", "случайный"), minAge = 12),
        SynonymSet("устойчивый", "стабильный", listOf("хрупкий", "временный", "яркий"), minAge = 13),
        SynonymSet("убедительный", "доказательный", listOf("сомнительный", "громкий", "случайный"), minAge = 13)
    )

    private val antonyms = listOf(
        AntonymSet("большой", "маленький", listOf("огромный", "широкий", "высокий"), minAge = 8),
        AntonymSet("весёлый", "грустный", listOf("радостный", "шумный", "быстрый"), minAge = 8),
        AntonymSet("день", "ночь", listOf("утро", "свет", "закат"), minAge = 8),
        AntonymSet("быстро", "медленно", listOf("резко", "скоро", "рано"), minAge = 8),
        AntonymSet("тёплый", "холодный", listOf("горячий", "мягкий", "сухой"), minAge = 8),
        AntonymSet("высокий", "низкий", listOf("длинный", "тонкий", "ровный"), minAge = 8),
        AntonymSet("добрый", "злой", listOf("смелый", "ласковый", "честный"), minAge = 8),
        AntonymSet("светлый", "тёмный", listOf("яркий", "чистый", "блестящий"), minAge = 8),
        AntonymSet("полный", "пустой", listOf("целый", "ровный", "глубокий"), minAge = 8),
        AntonymSet("широкий", "узкий", listOf("длинный", "большой", "просторный"), minAge = 8),
        AntonymSet("временный", "постоянный", listOf("редкий", "быстрый", "случайный"), minAge = 11),
        AntonymSet("конкретный", "абстрактный", listOf("точный", "ясный", "короткий"), minAge = 12),
        AntonymSet("простой", "сложный", listOf("лёгкий", "понятный", "короткий"), minAge = 11),
        AntonymSet("явный", "скрытый", listOf("громкий", "яркий", "открытый"), minAge = 12),
        AntonymSet("общий", "частный", listOf("широкий", "полный", "главный"), minAge = 13),
        AntonymSet("теория", "практика", listOf("идея", "пример", "закон"), minAge = 13)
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
        val age = profile.ageYears
        val skill = AgeCurriculum.clampSkill(age, preferredSkill, category)
            ?: pickSkill(age, random)
        return when (skill) {
            SkillTag.READ_LETTER -> when {
                // Для старших (если навык ещё разрешён) — без «школьных пропусков букв».
                age >= 11 && random.nextInt(3) != 0 -> wordByLetter(age, level, random)
                level >= 4 && random.nextInt(4) == 0 -> wordByLetter(age, level, random)
                else -> missingLetter(profile, level, random)
            }
            SkillTag.READ_ODD -> oddOne(age, level, random)
            SkillTag.READ_SYNONYM -> synonym(age, level, random)
            SkillTag.READ_ANTONYM -> antonym(age, level, random)
            SkillTag.READ_DEFINE -> DefinitionCatalog.generateTask(
                DefinitionCatalog.Subject.RUSSIAN,
                age,
                level,
                random
            )
            else -> missingLetter(profile, level, random)
        }
    }

    /**
     * Выбор навыка чтения по возрасту.
     * С 10+ лет «пропуск буквы» реже синонимов/лишнего слова.
     */
    private fun pickSkill(ageYears: Int, random: Random): SkillTag {
        val allowed = AgeCurriculum.allowedSkills(ageYears)
            .filter { it.category == category }
        require(allowed.isNotEmpty()) { "нет READING-навыков для возраста $ageYears" }
        if (ageYears <= 9) return allowed.random(random)
        val weighted = allowed.flatMap { skill ->
            val weight = when (skill) {
                SkillTag.READ_LETTER -> 1
                SkillTag.READ_ODD -> 3
                SkillTag.READ_SYNONYM -> 2
                SkillTag.READ_ANTONYM -> 2
                SkillTag.READ_DEFINE -> 3
                else -> 1
            }
            List(weight) { skill }
        }
        return weighted.random(random)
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
    private fun wordByLetter(ageYears: Int, level: Int, random: Random): Task {
        val vLevel = levelForVocab(ageYears, level)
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

    /**
     * Файл словаря: верхняя граница по уровню + нижняя по возрасту,
     * чтобы 14 лет с `forceEasier` не скатывались в EASY «кот/мяч».
     */
    private fun levelForVocab(ageYears: Int, level: Int): VocabularyDatabase.Level {
        val byLevel = when {
            level <= 3 -> VocabularyDatabase.Level.EASY
            level <= 6 -> VocabularyDatabase.Level.MEDIUM
            else -> VocabularyDatabase.Level.HARD
        }
        val byAge = when {
            ageYears <= 8 -> VocabularyDatabase.Level.EASY
            ageYears <= 11 -> VocabularyDatabase.Level.MEDIUM
            else -> VocabularyDatabase.Level.HARD
        }
        return maxOf(byLevel, byAge)
    }

    /**
     * «Лишнее слово»: три слова одной категории из БД и одно из другой.
     */
    private fun oddOne(ageYears: Int, level: Int, random: Random): Task {
        val vLevel = levelForVocab(ageYears, level)
        val cats = vocab.categories(vLevel).toList()
            .filter { vocab.oddOneWords(vLevel, it).size >= 4 }
        if (cats.isEmpty()) return oddOneFallback(level, random)

        val baseCat = cats.random(random)
        val oddCat = cats.filter { it != baseCat }.randomOrNull(random)
            ?: return oddOneFallback(level, random)
        val baseWords = vocab.pickOddOneDistinct(vLevel, baseCat, 3, random)
        if (baseWords.size < 3) return oddOneFallback(level, random)
        val oddPool = vocab.oddOneWords(vLevel, oddCat).filter { it !in baseWords }
        val oddWord = oddPool.randomOrNull(random) ?: return oddOneFallback(level, random)

        val mixed = baseWords + oddWord
        if (mixed.distinct().size != mixed.size) return oddOneFallback(level, random)
        require(mixed.all { VocabularyDatabase.isOddOneLemma(it) }) {
            "odd-one получил нелемму: $mixed"
        }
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
    private fun synonym(ageYears: Int, level: Int, random: Random): Task {
        val pool = synonyms.filter { ageYears >= it.minAge }.ifEmpty { synonyms.filter { it.minAge <= 8 } }
        val item = pool.random(random)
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
    private fun antonym(ageYears: Int, level: Int, random: Random): Task {
        val pool = antonyms.filter { ageYears >= it.minAge }.ifEmpty { antonyms.filter { it.minAge <= 8 } }
        val item = pool.random(random)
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