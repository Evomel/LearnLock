package com.learnlock.taskengine

import kotlin.random.Random

/**
 * Платформо-независимый оркестратор генерации задач.
 *
 * Выбирает категории ([CategoryRotator]: round-robin при равных весах,
 * иначе взвешенный выбор), держит общий [RepeatAvoidance]
 * и делегирует генерацию провайдеру. Подходит для Android и возможного KMP/iOS.
 *
 * @param providers список провайдеров по категориям
 * @param random общий источник случайности
 * @param adaptiveSelector модуль адаптации запроса по статистике
 * @param repeatAvoidance общий буфер недавних формулировок на всю сессию движка
 */
class TaskEngine(
    private val repeatAvoidance: RepeatAvoidance = RepeatAvoidance(),
    private val providers: List<TaskProvider> = defaultProviders(),
    private val random: Random = Random.Default,
    private val adaptiveSelector: AdaptiveSelector = AdaptiveSelector(random = random)
) {
    /**
     * Возвращает следующую задачу по запросу ученика.
     *
     * Категория — по [TaskRequest.categoryWeights] (равные → чередование);
     * [preferredSkill] учитывается только если относится к этой категории.
     *
     * @param request параметры возраста, категорий и статистики
     * @return одна [Task] от выбранного провайдера
     * @throws IllegalArgumentException если не включена ни одна категория
     */
    fun nextTask(request: TaskRequest): Task {
        val enabled = providers.filter { it.category in request.enabledCategories }
        require(enabled.isNotEmpty()) { "At least one task category must be enabled" }

        val refined = adaptiveSelector.refine(request)
        val req = refined.request
        val age = req.ageYears.coerceIn(5, 16)

        val contentCategories = categoriesWithContent(age, req.enabledCategories)
            .ifEmpty { req.enabledCategories }

        val category = CategoryRotator.next(
            enabled = contentCategories,
            last = req.lastCategory,
            weights = req.categoryWeights,
            random = random
        )
        val provider = enabled.first { it.category == category }

        val preferredSkill = AgeCurriculum.clampSkill(
            ageYears = age,
            skill = refined.preferredSkill,
            category = category
        )

        val easeWeak = refined.easeForWeakSkill != null && preferredSkill == refined.easeForWeakSkill
        val offset = if (refined.easeForWeakSkill != null && !easeWeak) {
            request.difficultyOffset.coerceIn(-2, 2)
        } else {
            req.difficultyOffset.coerceIn(-2, 2)
        }
        val profile = DifficultyProfile(
            ageYears = age,
            offset = offset,
            forceEasier = req.forceEasier || easeWeak,
            recentAccuracy = req.recentAccuracy.coerceIn(0.0, 1.0)
        )

        val task = generateWithRetry(provider, profile, preferredSkill)
            ?: emergencyTask(category, profile.level())
        repeatAvoidance.markSeen(task)
        return task
    }

    /** Снимок ключей антиповтора для персистентности (DataStore и т.п.). */
    fun exportAntiRepeat(): List<String> = repeatAvoidance.snapshot()

    /** Восстанавливает буфер антиповтора (порядок: от старых к новым). */
    fun importAntiRepeat(keys: List<String>) = repeatAvoidance.restore(keys)

    private fun generateWithRetry(
        provider: TaskProvider,
        profile: DifficultyProfile,
        preferredSkill: SkillTag?
    ): Task? {
        return try {
            var task = provider.generate(profile, random, preferredSkill)
            var attempts = 0
            while (repeatAvoidance.isRecent(task) && attempts < 16) {
                task = provider.generate(profile, random, preferredSkill)
                attempts++
            }
            task
        } catch (_: Exception) {
            try {
                provider.generate(profile.copy(forceEasier = true), random, null)
            } catch (_: Exception) {
                null
            }
        }
    }

    companion object {
        /** Стандартный набор провайдеров; антиповтор держит [TaskEngine]. */
        fun defaultProviders(): List<TaskProvider> = listOf(
            ContextualMathProvider(),
            VocabularyReadingProvider(),
            ExpandedLogicProvider(),
            EnglishTaskProvider()
        )

        /** Категории, для которых у возраста есть хотя бы один навык. */
        fun categoriesWithContent(ageYears: Int, enabled: Set<TaskCategory>): Set<TaskCategory> {
            val allowed = AgeCurriculum.allowedSkills(ageYears)
            return enabled.filter { cat -> allowed.any { it.category == cat } }.toSet()
        }

        /** Запасная задача, если провайдер упал — не роняем lock-screen. */
        fun emergencyTask(category: TaskCategory, level: Int): Task = when (category) {
            TaskCategory.MATH -> Task(
                id = "emergency-math-2-2",
                category = TaskCategory.MATH,
                prompt = "Сколько будет 2 + 2?",
                inputType = AnswerInputType.NUMBER,
                acceptedAnswers = listOf("4"),
                hint = "Сложи числа",
                hints = Task.buildHints("Посмотри на знаки", "Сложи числа"),
                difficultyLevel = level.coerceIn(1, 10),
                skillTag = SkillTag.MATH_ADD
            )
            TaskCategory.READING -> Task(
                id = "emergency-read-odd",
                category = TaskCategory.READING,
                prompt = "Какое слово лишнее?\nяблоко, груша, стол, слива",
                inputType = AnswerInputType.CHOICE,
                choices = TaskChoices.shuffled(
                    listOf("яблоко", "груша", "стол", "слива"),
                    Random.Default
                ),
                acceptedAnswers = listOf("стол"),
                hint = "Три слова — фрукты",
                hints = Task.buildHints("Найди слово не из общей группы", "Три слова — фрукты"),
                difficultyLevel = level.coerceIn(1, 10),
                skillTag = SkillTag.READ_ODD
            )
            TaskCategory.LOGIC -> Task(
                id = "emergency-logic-seq",
                category = TaskCategory.LOGIC,
                prompt = "Что дальше?\n1, 2, 3, 4, ?",
                inputType = AnswerInputType.CHOICE,
                choices = TaskChoices.exactly(listOf("5", "6", "3", "0"), Random.Default),
                acceptedAnswers = listOf("5"),
                hint = "Прибавляется по одному",
                hints = Task.buildHints("Подумай, какое правило здесь действует", "Прибавляется по одному"),
                difficultyLevel = level.coerceIn(1, 10),
                skillTag = SkillTag.LOGIC_SEQ
            )
            TaskCategory.ENGLISH -> Task(
                id = "emergency-eng-cat",
                category = TaskCategory.ENGLISH,
                prompt = "Как переводится «cat»?",
                inputType = AnswerInputType.CHOICE,
                choices = TaskChoices.shuffled(
                    listOf("кот", "дом", "мяч", "книга"),
                    Random.Default
                ),
                acceptedAnswers = listOf("кот"),
                hint = "Это животное",
                hints = Task.buildHints("Вспомни знакомое слово", "Это животное"),
                difficultyLevel = level.coerceIn(1, 10),
                skillTag = SkillTag.ENG_VOCAB
            )
        }
    }
}
