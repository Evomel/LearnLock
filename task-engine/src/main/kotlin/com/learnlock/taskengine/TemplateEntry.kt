package com.learnlock.taskengine

/**
 * Запись шаблона математической (или иной) задачи из ресурсного файла.
 *
 * Формат строки ресурса: `skillTag|level|template|hint` или
 * `skillTag|level|template|hint|answerExpr` (опциональная формула ответа для MATH_MIX).
 *
 * @property level максимальный уровень сложности, для которого применим шаблон (1..10)
 * @property template текст с плейсхолдерами `{var}`
 * @property answerExpr компактная формула ответа (`a*b+c`, `a+b-c`, `money>=price`, …); `null` — считать по эвристике
 */
data class TemplateEntry(
    val skillTag: SkillTag,
    val level: Int,
    val template: String,
    val hint: String,
    val answerExpr: String? = null
) {
    /** Имена переменных, извлечённые из [template]. */
    val variables: Set<String> = TemplateEngine.variablesOf(template)

    /** Нужны ли операнды в пределах табличного умножения (`maxProduct`). */
    fun needsProductOperands(): Boolean {
        val expr = answerExpr?.replace(" ", "").orEmpty()
        if ('*' in expr) return true
        val lower = template.lowercase()
        return "×" in template || "*" in template || "умнож" in lower
    }
}

/**
 * Ленивая загрузка каталога шаблонов из classpath (`/vocabulary/math_templates.txt`).
 */
object TemplateCatalog {
    private val mathCache = lazy { load("/vocabulary/math_templates.txt") }

    /** Все загруженные математические шаблоны. */
    fun mathTemplates(): List<TemplateEntry> = mathCache.value

    /**
     * Шаблоны для навыка, подходящие для данного [level] (фильтр `entry.level <= level`).
     *
     * Если подходящих нет — берёт шаблоны с **минимальным** level навыка среди тех,
     * что выше текущего (ближайшая ступень вверх), а не весь каталог навыка.
     *
     * @param skill тег математического навыка
     * @param level текущий уровень сложности ученика
     */
    fun mathFor(skill: SkillTag, level: Int): List<TemplateEntry> {
        val capped = level.coerceIn(1, 10)
        val forSkill = mathTemplates().filter { it.skillTag == skill }
        if (forSkill.isEmpty()) return emptyList()
        val atOrBelow = forSkill.filter { it.level <= capped }
        if (atOrBelow.isNotEmpty()) return atOrBelow
        val minAbove = forSkill.filter { it.level > capped }.minOfOrNull { it.level } ?: return forSkill
        return forSkill.filter { it.level == minAbove }
    }

    /** Читает и парсит файл шаблонов; отсутствующий ресурс даёт пустой список. */
    private fun load(path: String): List<TemplateEntry> {
        val stream = TemplateCatalog::class.java.getResourceAsStream(path)
            ?: return emptyList()
        return stream.bufferedReader(Charsets.UTF_8).useLines { lines ->
            lines.map { it.trim() }
                .filter { it.isNotEmpty() && !it.startsWith("#") }
                .mapNotNull { parse(it) }
                .toList()
        }
    }

    /** Разбирает одну строку каталога; некорректные строки отбрасываются. */
    private fun parse(line: String): TemplateEntry? {
        val parts = line.split('|')
        if (parts.size < 4) return null
        val skill = runCatching { SkillTag.valueOf(parts[0].trim()) }.getOrNull() ?: return null
        val level = parts[1].trim().toIntOrNull()?.coerceIn(1, 10) ?: return null
        val template = parts[2].trim()
        val hint = parts[3].trim()
        if (template.isEmpty()) return null
        val answerExpr = parts.getOrNull(4)?.trim()?.takeIf { it.isNotEmpty() }
        return TemplateEntry(skill, level, template, hint, answerExpr)
    }
}