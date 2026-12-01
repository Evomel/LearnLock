package com.learnlock.taskengine

import kotlin.random.Random

/**
 * Словарные слова начальной школы (ориентир: УМК «Школа России», 1–4 класс).
 *
 * Источник: публичные списки словарных слов; единого ФГОС-списка нет.
 */
object SchoolVocabulary {
    /**
     * Запись словаря: класс и слово в канонической форме из ресурса.
     *
     * @property grade номер класса (1..4)
     */
    data class Entry(val grade: Int, val word: String)

    /**
     * Слово и индекс пропускаемой буквы для задания на чтение.
     *
     * @property word слово в верхнем регистре без ё
     * @property missingIndex позиция пропуска в [word]
     */
    data class WordItem(val word: String, val missingIndex: Int)

    private val vowels = setOf('А', 'Е', 'Ё', 'И', 'О', 'У', 'Ы', 'Э', 'Ю', 'Я')
    private val signs = setOf('Ь', 'Ъ')

    /** Гласная ли буква (без учёта регистра). */
    fun isVowel(ch: Char): Boolean = ch.uppercaseChar() in vowels

    /** Мягкий/твёрдый знак. */
    fun isSign(ch: Char): Boolean = ch.uppercaseChar() in signs

    /**
     * Буквы того же класса, что и [missing], для дистракторов:
     * гласная → только гласные; согласная → только согласные; знак → другой знак.
     */
    fun sameClassLetters(missing: Char): List<Char> {
        val m = missing.uppercaseChar()
        return when {
            m in vowels -> vowels.filter { it != m }.toList()
            m in signs -> signs.filter { it != m }.toList()
            else -> ('А'..'Я').filter { it !in vowels && it !in signs && it != m }
        }
    }

    /** Полный список записей из `/vocabulary/school_russia_1_4.txt` (ленивая инициализация). */
    val entries: List<Entry> by lazy { loadEntries() }

    /** Кэш канонических слов по классу (без индекса пропуска — он выбирается при генерации). */
    private val letterWordsCache = mutableMapOf<Int, List<String>>()

    /**
     * Уникальные слова до указанного класса включительно (без учёта регистра дубликатов).
     *
     * @param grade верхняя граница класса; значение ограничивается 1..4
     */
    fun wordsUpToGrade(grade: Int): List<String> =
        entries.filter { it.grade <= grade.coerceIn(1, 4) }
            .map { it.word }
            .distinctBy { it.lowercase() }

    /**
     * Сопоставление возраста ученика классу словаря (1..4).
     */
    fun gradeForAge(ageYears: Int): Int = when {
        ageYears <= 7 -> 1
        ageYears <= 8 -> 2
        ageYears <= 9 -> 3
        else -> 4
    }

    /**
     * Диапазон классов словарных слов для «вставь букву».
     * Старше — без самых младших списков, чтобы 10–11 лет не получали слова 1 класса.
     */
    fun letterGradeRangeForAge(ageYears: Int): IntRange {
        val maxGrade = gradeForAge(ageYears)
        val minGrade = when {
            ageYears <= 8 -> 1
            ageYears <= 9 -> 2
            ageYears <= 11 -> 3
            else -> 4
        }.coerceIn(1, maxGrade)
        return minGrade..maxGrade
    }

    /**
     * Слова, пригодные для «вставь букву», по возрасту (кэш потокобезопасный).
     * Индекс пропуска **не** фиксируется — его задаёт [toWordItem]/[random].
     */
    fun letterWordsForAge(ageYears: Int): List<String> {
        val range = letterGradeRangeForAge(ageYears)
        val cacheKey = range.first * 10 + range.last
        synchronized(letterWordsCache) {
            return letterWordsCache.getOrPut(cacheKey) {
                entries.filter { it.grade in range }
                    .map { it.word }
                    .distinctBy { it.lowercase() }
                    .mapNotNull { canonicalizeLetterWord(it) }
            }
        }
    }

    /**
     * Слова с валидным пропуском буквы; индекс каждый раз через [random].
     */
    fun wordItemsForAge(ageYears: Int, random: Random = Random.Default): List<WordItem> =
        letterWordsForAge(ageYears).mapNotNull { toWordItem(it, random) }

    /**
     * Преобразует строку словаря в [WordItem] или `null`, если форма не подходит для пропуска.
     *
     * Для пропуска буквы берутся только однословные формы без пробелов и дефисов.
     */
    fun toWordItem(raw: String, random: Random = Random.Default): WordItem? {
        val upper = canonicalizeLetterWord(raw) ?: return null
        val index = pickMissingIndex(upper, random) ?: return null
        return WordItem(upper, index)
    }

    /**
     * Индекс буквы для пропуска: предпочтительно гласная не на краях слова.
     *
     * @param upperWord слово в верхнем регистре
     * @return индекс или `null`, если слово слишком короткое
     */
    fun pickMissingIndex(upperWord: String, random: Random = Random.Default): Int? {
        if (upperWord.length < 3) return null
        val vowelIdx = upperWord.indices.filter { i ->
            upperWord[i] in vowels && i > 0 && i < upperWord.lastIndex
        }
        if (vowelIdx.isNotEmpty()) return vowelIdx.random(random)
        // Согласные в середине; Ь/Ъ не берём — для них мало одноклассных дистракторов.
        val mid = upperWord.indices.filter { i ->
            i > 0 && i < upperWord.lastIndex && upperWord[i] !in signs
        }
        return mid.randomOrNull(random)
            ?: upperWord.indices.filter { it > 0 && upperWord[it] !in signs }.randomOrNull(random)
    }

    /** Каноническая форма для letter-задач или `null`. */
    private fun canonicalizeLetterWord(raw: String): String? {
        val cleaned = raw.trim()
            .replace('ё', 'е')
            .replace('Ё', 'Е')
        if (cleaned.contains(' ') || cleaned.contains('-')) return null
        val upper = cleaned.uppercase().filter { it in 'А'..'Я' }
        if (upper.length < 3) return null
        return upper
    }

    /** Загрузка и разбор ресурса формата `grade|слово`. */
    private fun loadEntries(): List<Entry> {
        val stream = SchoolVocabulary::class.java.getResourceAsStream("/vocabulary/school_russia_1_4.txt")
            ?: error("Missing resource /vocabulary/school_russia_1_4.txt")
        return stream.bufferedReader(Charsets.UTF_8).useLines { lines ->
            lines
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.startsWith("#") }
                .mapNotNull { line ->
                    val parts = line.split('|', limit = 2)
                    if (parts.size != 2) return@mapNotNull null
                    val grade = parts[0].toIntOrNull() ?: return@mapNotNull null
                    val word = parts[1].trim()
                    if (word.isEmpty()) null else Entry(grade, word)
                }
                .toList()
        }
    }
}
