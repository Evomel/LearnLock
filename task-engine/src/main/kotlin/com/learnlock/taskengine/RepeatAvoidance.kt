package com.learnlock.taskengine

import java.util.ArrayDeque

/**
 * Кольцевой буфер недавно выданных задач по отпечатку содержания
 * (навык + нормализованный фрагмент prompt), а не по случайному [Task.id].
 *
 * @param capacity максимальное число хранимых отпечатков
 */
class RepeatAvoidance(private val capacity: Int = 80) {

    private val recent = ArrayDeque<String>(capacity)
    private val recentFamilies = ArrayDeque<String>(6)

    /**
     * Проверяет, встречался ли отпечаток в недавней истории.
     *
     * @param key строка отпечатка
     */
    @Synchronized
    fun isRecent(key: String): Boolean = key in recent

    /** То же для задачи: [fingerprint] + family-охранитель от однотипных подряд. */
    @Synchronized
    fun isRecent(task: Task): Boolean {
        val key = fingerprint(task)
        val family = family(task)
        return key in recent || family in recentFamilies
    }

    /**
     * Добавляет отпечаток в конец очереди; при переполнении удаляет самый старый.
     */
    @Synchronized
    fun markSeen(key: String) {
        recent.remove(key)
        recent.addLast(key)
        while (recent.size > capacity) recent.removeFirst()
    }

    /** Регистрирует задачу по её отпечатку. */
    @Synchronized
    fun markSeen(task: Task) {
        val key = fingerprint(task)
        val family = family(task)
        markSeen(key)
        recentFamilies.remove(family)
        recentFamilies.addLast(family)
        while (recentFamilies.size > 6) recentFamilies.removeFirst()
    }

    /** Очищает историю повторов. */
    @Synchronized
    fun clear() = recent.clear()

    /** Ключи от старых к новым — для сохранения между запусками. */
    @Synchronized
    fun snapshot(): List<String> = recent.toList()

    /** Полная замена буфера; лишние хвосты обрезаются по [capacity]. */
    @Synchronized
    fun restore(keys: List<String>) {
        recent.clear()
        recentFamilies.clear()
        keys.forEach { key ->
            if (key.isBlank()) return@forEach
            recent.remove(key)
            recent.addLast(key)
            val family = key.substringBefore('|', missingDelimiterValue = key)
            recentFamilies.remove(family)
            recentFamilies.addLast(family)
        }
        while (recent.size > capacity) recent.removeFirst()
        while (recentFamilies.size > 6) recentFamilies.removeFirst()
    }

    companion object {
        /**
         * Именительный и родительный из [TaskLexicon].
         * Границы через `\p{L}`: Java `\b` не считает кириллицу «словом».
         */
        private val nameFormsRegex: Regex by lazy {
            val forms = (TaskLexicon.people + TaskLexicon.logicPeople)
                .flatMap { listOf(it.nominative, it.genitive) }
                .map { Task.normalize(it) }
                .filter { it.isNotEmpty() }
                .distinct()
                .sortedByDescending { it.length }
            val alt = forms.joinToString("|") { Regex.escape(it) }
            Regex("(?<!\\p{L})($alt)(?!\\p{L})")
        }

        /**
         * Строит компактный ключ: навык и до 100 символов нормализованного текста условия.
         *
         * @param task задача для учёта в буфере
         */
        fun fingerprint(task: Task): String {
            val family = family(task)
            // Цифры и имена (им./род.) схлопываем — «Миша старше Пети» ≈ «Аня старше Оли».
            val compact = Task.normalize(task.prompt)
                .replace(Regex("\\d+"), "#")
                .replace(nameFormsRegex, "#")
                .replace(Regex("\\s+"), " ")
                .take(100)
            return "$family|${task.skillTag}|$compact"
        }

        /** Семейство задачи: не текст, а тип мыслительного действия. */
        fun family(task: Task): String {
            val id = task.id
            return when {
                id.startsWith("math-choose-expr-") -> "math_choose_expr"
                id.startsWith("math-missing-add-") -> "math_missing_add"
                id.startsWith("math-missing-sub-") -> "math_missing_sub"
                id.startsWith("math-cmp-who-") -> "math_compare_who"
                id.startsWith("math-cmp-num-") -> "math_compare_num"
                id.startsWith("math-cmp-") -> "math_compare_sign"
                id.startsWith("math-formula-per-square-") -> "math_formula_perimeter_square"
                id.startsWith("math-formula-per-rect-") -> "math_formula_perimeter_rectangle"
                id.startsWith("math-formula-area-rect-") -> "math_formula_area_rectangle"
                id.startsWith("math-formula-area-square-") -> "math_formula_area_square"
                id.startsWith("math-money-") -> "math_mix_money"
                id.startsWith("math-math_mix-") || id.startsWith("math-mix") -> "math_mix_number"
                id.startsWith("read-letter-pick-") -> "reading_pick_word"
                id.startsWith("read-miss-") -> "reading_missing_letter"
                id.startsWith("read-odd-") -> "reading_odd_one"
                id.startsWith("read-syn-") -> "reading_synonym"
                id.startsWith("read-ant-") -> "reading_antonym"
                id.startsWith("read-def-") -> "reading_definition"
                id.startsWith("math-def-") -> "math_definition"
                id.startsWith("logic-class-") -> "logic_classify"
                id.startsWith("logic-age-") -> "logic_age_order"
                id.startsWith("logic-analogy-") -> "logic_analogy"
                id.startsWith("logic-seq2-") -> "logic_sequence_second_diff"
                id.startsWith("logic-geo-") -> "logic_sequence_geometric"
                id.startsWith("logic-fib-") -> "logic_sequence_fibonacci"
                id.startsWith("logic-seq-") -> "logic_sequence_arithmetic"
                id.startsWith("logic-grow-") -> "logic_pattern_growing"
                id.startsWith("logic-tri-") -> "logic_pattern_triple"
                id.startsWith("logic-shape-") -> "logic_pattern_alternating"
                id.startsWith("eng-topic-") -> "english_topic_group"
                id.startsWith("eng-vocab-") -> "english_vocab_translate"
                id.startsWith("eng-irr-past-") -> "english_irregular_past"
                id.startsWith("eng-3forms-") -> "english_three_forms"
                else -> task.skillTag.name.lowercase()
            }
        }
    }
}
