package com.learnlock.taskengine

/**
 * Загружает тематический словарь из ресурсов `vocabulary/words_{level}.txt`.
 *
 * Формат строки: `category|word1|word2|...`
 * Данные кэшируются по уровню — типичный объём в памяти менее 1 МБ.
 */
class VocabularyDatabase {

    /** Уровень лексической сложности файла словаря. */
    enum class Level { EASY, MEDIUM, HARD }

    private val cache = mutableMapOf<Level, Map<String, List<String>>>()

    /**
     * Слова категории для уровня; отсутствующая категория — пустой список.
     *
     * @param level уровень словаря
     * @param category ключ категории (например, `animal`)
     */
    fun words(level: Level, category: String): List<String> =
        data(level)[category].orEmpty()

    /** Уникальные слова категории (порядок из файла сохраняется по первому вхождению). */
    fun distinctWords(level: Level, category: String): List<String> =
        words(level, category).distinct()

    /**
     * Слова, пригодные для «лишнее слово»: без обрывков склонения вроде «данных».
     */
    fun oddOneWords(level: Level, category: String): List<String> =
        distinctWords(level, category).filter { isOddOneLemma(it) }

    /** Множество имён категорий, присутствующих в файле уровня. */
    fun categories(level: Level): Set<String> = data(level).keys

    /**
     * Случайное слово из категории или `null`, если список пуст.
     */
    fun randomWord(level: Level, category: String, random: kotlin.random.Random): String? =
        distinctWords(level, category).randomOrNull(random)

    /**
     * До [count] различных слов из категории (перемешивание без повторов в выборке).
     */
    fun pickDistinct(level: Level, category: String, count: Int, random: kotlin.random.Random): List<String> =
        distinctWords(level, category).shuffled(random).take(count)

    /**
     * До [count] lemma-подобных слов для odd-one.
     */
    fun pickOddOneDistinct(level: Level, category: String, count: Int, random: kotlin.random.Random): List<String> =
        oddOneWords(level, category).shuffled(random).take(count)

    companion object {
        private val badOddOneSuffixes = listOf("ных", "ого", "ему", "ими", "ами", "ями", "ою", "ею")

        /**
         * Грубый фильтр обрывков после `|`-разбиения многословных терминов.
         * Не претендует на морфологию; отсекает типичные косвенные формы.
         */
        fun isOddOneLemma(raw: String): Boolean {
            val word = raw.trim()
            if (word.isEmpty()) return false
            val lower = word.lowercase()
            if (' ' in lower) {
                return lower.split(Regex("\\s+")).all { token ->
                    token.isNotEmpty() && badOddOneSuffixes.none { token.endsWith(it) }
                }
            }
            return badOddOneSuffixes.none { lower.endsWith(it) }
        }
    }

    /** Ленивая загрузка и кэширование карты категория → слова. */
    private fun data(level: Level): Map<String, List<String>> =
        cache.getOrPut(level) { load(level) }

    /** Парсинг текстового ресурса уровня в карту категорий. */
    private fun load(level: Level): Map<String, List<String>> {
        val path = "/vocabulary/words_${level.name.lowercase()}.txt"
        val stream = VocabularyDatabase::class.java.getResourceAsStream(path)
            ?: return emptyMap()
        return stream.bufferedReader(Charsets.UTF_8).useLines { lines ->
            lines.map { it.trim() }
                .filter { it.isNotEmpty() && !it.startsWith("#") }
                .mapNotNull { line ->
                    val parts = line.split('|')
                    if (parts.size < 2) return@mapNotNull null
                    parts[0].trim() to parts.drop(1).map { it.trim() }.filter { it.isNotEmpty() }
                }
                .toMap()
        }
    }
}