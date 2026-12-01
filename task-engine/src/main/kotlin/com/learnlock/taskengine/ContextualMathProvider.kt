package com.learnlock.taskengine

import kotlin.random.Random

/**
 * Генератор задач [TaskCategory.MATH]: шаблоны из [TemplateCatalog] и словарь предметов.
 *
 * Правильный ответ вычисляется детерминированно в [MathTemplateGenerator].
 * Антиповтор формулировок выполняет [TaskEngine] через общий [RepeatAvoidance].
 */
class ContextualMathProvider(
    private val generator: MathTemplateGenerator = MathTemplateGenerator()
) : TaskProvider {
    override val category: TaskCategory = TaskCategory.MATH

    override fun generate(
        profile: DifficultyProfile,
        random: Random,
        preferredSkill: SkillTag?
    ): Task {
        val level = profile.level()
        val skill = AgeCurriculum.clampSkill(profile.ageYears, preferredSkill, category)
            ?: skillByAge(profile.ageYears, random)
        if (skill == SkillTag.MATH_DEFINE) {
            return DefinitionCatalog.generateTask(
                DefinitionCatalog.Subject.MATH,
                profile.ageYears,
                level,
                random
            )
        }
        if (skill == SkillTag.MATH_FORMULA) {
            return formulaTask(profile, level, random)
        }
        pickVarietyTask(skill, profile, level, random)?.let { return it }
        val pool = TemplateCatalog.mathFor(skill, level)
            .ifEmpty { TemplateCatalog.mathFor(skill, 10) }
        if (pool.isEmpty()) {
            return fallbackAdd(level, random)
        }
        val entry = pool.random(random)
        return generator.generate(entry, profile, random)
    }

    /**
     * Небольшой слой разнообразия поверх шаблонов:
     * другой формат мысли при том же skillTag, без смены публичного API.
     */
    private fun pickVarietyTask(
        skill: SkillTag,
        profile: DifficultyProfile,
        level: Int,
        random: Random
    ): Task? {
        if (skill in setOf(SkillTag.MATH_ADD, SkillTag.MATH_SUB) && level >= 3 && random.nextInt(5) == 0) {
            return missingNumber(skill, profile, level, random)
        }
        if (skill in setOf(SkillTag.MATH_ADD, SkillTag.MATH_SUB, SkillTag.MATH_MIX) && level >= 4 && random.nextInt(4) == 0) {
            return chooseExpression(skill, profile, level, random)
        }
        return null
    }

    /**
     * Выбор навыка по возрасту (ФРП НОО): ×/÷ не раньше ориентира 2 класса.
     */
    private fun skillByAge(ageYears: Int, random: Random): SkillTag {
        val allowed = AgeCurriculum.allowedSkills(ageYears)
            .filter { it.category == category }
        require(allowed.isNotEmpty()) { "нет MATH-навыков для возраста $ageYears" }
        // Определения чуть реже арифметики, но стабильно встречаются.
        val weighted = allowed.flatMap { skill ->
            val weight = when (skill) {
                SkillTag.MATH_DEFINE -> 2
                SkillTag.MATH_FORMULA -> 2
                else -> 3
            }
            List(weight) { skill }
        }
        return weighted.random(random)
    }

    /** Запасной простой пример на сложение при пустом каталоге шаблонов. */
    private fun fallbackAdd(level: Int, random: Random): Task {
        val a = random.nextInt(1, 10)
        val b = random.nextInt(1, 10)
        val soft = "Посмотри на знаки в примере"
        val main = "Сложи числа"
        return Task(
            id = "math-add-$a-$b",
            category = category,
            prompt = "Сколько будет $a + $b?",
            inputType = AnswerInputType.NUMBER,
            acceptedAnswers = listOf((a + b).toString()),
            hint = main,
            hints = Task.buildHints(soft, main),
            difficultyLevel = level,
            skillTag = SkillTag.MATH_ADD
        )
    }

    private fun missingNumber(
        skill: SkillTag,
        profile: DifficultyProfile,
        level: Int,
        random: Random
    ): Task {
        val max = AgeCurriculum.maxOperand(profile.ageYears, skill).coerceAtLeast(10)
        return when (skill) {
            SkillTag.MATH_ADD -> {
                val left = random.nextInt(1, max.coerceAtMost(30))
                val right = random.nextInt(1, max.coerceAtMost(30))
                val sum = left + right
                val hideLeft = random.nextBoolean()
                val answer = if (hideLeft) left else right
                val prompt = if (hideLeft) "Какое число пропущено?\n□ + $right = $sum"
                else "Какое число пропущено?\n$left + □ = $sum"
                Task(
                    id = "math-missing-add-$left-$right",
                    category = category,
                    prompt = prompt,
                    inputType = AnswerInputType.CHOICE,
                    choices = TaskChoices.withAnswer(
                        answer.toString(),
                        listOf(
                            (answer + 1).toString(),
                            (answer - 1).coerceAtLeast(1).toString(),
                            (answer + 2).toString()
                        ),
                        random
                    ),
                    acceptedAnswers = listOf(answer.toString()),
                    hint = "Подумай, какое число надо добавить до суммы",
                    hints = Task.buildHints("Проверь равенство целиком", "Подумай, какое число надо добавить до суммы"),
                    difficultyLevel = level,
                    skillTag = SkillTag.MATH_ADD
                )
            }

            else -> {
                val right = random.nextInt(1, max.coerceAtMost(20))
                val answer = random.nextInt(right + 1, (right + max.coerceAtMost(20)).coerceAtLeast(right + 2))
                val left = answer + right
                Task(
                    id = "math-missing-sub-$left-$right",
                    category = category,
                    prompt = "Какое число пропущено?\n□ − $right = $answer",
                    inputType = AnswerInputType.CHOICE,
                    choices = TaskChoices.withAnswer(
                        left.toString(),
                        listOf(
                            (left - 1).toString(),
                            (left + 1).toString(),
                            (answer + right - 2).coerceAtLeast(right + 1).toString()
                        ),
                        random
                    ),
                    acceptedAnswers = listOf(left.toString()),
                    hint = "Чтобы найти уменьшаемое, сложи разность и вычитаемое",
                    hints = Task.buildHints("Подумай, что нужно восстановить", "Чтобы найти уменьшаемое, сложи разность и вычитаемое"),
                    difficultyLevel = level,
                    skillTag = SkillTag.MATH_SUB
                )
            }
        }
    }

    private fun chooseExpression(
        skill: SkillTag,
        profile: DifficultyProfile,
        level: Int,
        random: Random
    ): Task {
        val max = AgeCurriculum.maxOperand(profile.ageYears, SkillTag.MATH_ADD).coerceAtLeast(10).coerceAtMost(30)
        val correct = when (skill) {
            SkillTag.MATH_ADD -> {
                val a = random.nextInt(1, max)
                val b = random.nextInt(1, max)
                val answer = a + b
                val variants = listOf(
                    "Какое выражение равно $answer?",
                    "Выбери пример с ответом $answer",
                    "Какой пример даст число $answer?"
                )
                val wrong = listOf(
                    "$a - $b",
                    "${a + 1} + $b",
                    "$a + ${b + 1}",
                    "${(a - 1).coerceAtLeast(1)} + $b"
                )
                expressionChoice(TextVariator(random).pick(variants), "$a + $b", wrong, level, SkillTag.MATH_ADD, random)
            }

            SkillTag.MATH_SUB -> {
                val b = random.nextInt(1, max.coerceAtMost(15))
                val answer = random.nextInt(1, max)
                val a = answer + b
                val variants = listOf(
                    "Какое выражение равно $answer?",
                    "Выбери пример с ответом $answer",
                    "Какой пример даст число $answer?"
                )
                val wrong = listOf(
                    "$a + $b",
                    "${a + 1} - $b",
                    "$a - ${b + 1}",
                    "${a - 1} - $b"
                )
                expressionChoice(TextVariator(random).pick(variants), "$a - $b", wrong, level, SkillTag.MATH_SUB, random)
            }

            else -> {
                val a = random.nextInt(2, 10)
                val b = random.nextInt(2, 10)
                val c = random.nextInt(1, 8)
                val answer = a * b + c
                val variants = listOf(
                    "Какое выражение равно $answer?",
                    "Выбери выражение с ответом $answer",
                    "Какой пример даёт число $answer?"
                )
                val wrong = listOf(
                    "$a + $b + $c",
                    "$a × $b - $c",
                    "(${a + 1}) × $b + $c",
                    "$a × ${b + 1} + $c"
                )
                expressionChoice(TextVariator(random).pick(variants), "$a × $b + $c", wrong, level, SkillTag.MATH_MIX, random)
            }
        }
        return correct
    }

    private fun expressionChoice(
        prompt: String,
        answer: String,
        wrong: List<String>,
        level: Int,
        skillTag: SkillTag,
        random: Random
    ): Task = Task(
        id = "math-choose-expr-${skillTag.name.lowercase()}-${answer.hashCode()}",
        category = category,
        prompt = prompt,
        inputType = AnswerInputType.CHOICE,
        choices = TaskChoices.withAnswer(answer, wrong, random),
        acceptedAnswers = listOf(answer),
        hint = "Проверь, какое действие даст нужный результат",
        hints = Task.buildHints("Сначала прикинь ответ устно", "Проверь, какое действие даст нужный результат"),
        difficultyLevel = level,
        skillTag = skillTag
    )

    private fun formulaTask(profile: DifficultyProfile, level: Int, random: Random): Task {
        val grade = AgeCurriculum.gradeBand(profile.ageYears)
        val max = AgeCurriculum.maxOperand(profile.ageYears, SkillTag.MATH_FORMULA).coerceAtLeast(6)
        val variants = buildList {
            add(perimeterSquare(max, level, random))
            add(perimeterRectangle(max, level, random))
            if (grade >= 4) {
                add(areaRectangle(max, level, random))
                add(areaSquare(max, level, random))
            }
        }
        return variants.random(random)
    }

    private fun perimeterSquare(max: Int, level: Int, random: Random): Task {
        val side = random.nextInt(2, max + 1)
        val answer = (side * 4).toString()
        val wrong = listOf(
            (side * 2).toString(),
            (side * side).toString(),
            (side * 4 + 2).toString()
        )
        return Task(
            id = "math-formula-per-square-$side",
            category = category,
            prompt = TextVariator(random).pick(
                listOf(
                    "Найди периметр квадрата со стороной $side см",
                    "Чему равен периметр квадрата, если его сторона $side см?",
                    "У квадрата сторона $side см. Найди периметр"
                )
            ),
            inputType = AnswerInputType.CHOICE,
            choices = TaskChoices.withAnswer(answer, wrong, random),
            acceptedAnswers = listOf(answer),
            hint = "У квадрата 4 равные стороны",
            hints = Task.buildHints("Вспомни, сколько сторон у квадрата", "У квадрата 4 равные стороны"),
            difficultyLevel = level,
            skillTag = SkillTag.MATH_FORMULA
        )
    }

    private fun perimeterRectangle(max: Int, level: Int, random: Random): Task {
        val a = random.nextInt(2, max + 1)
        val b = random.nextInt(2, max + 1)
        val answer = (2 * (a + b)).toString()
        val wrong = listOf(
            (a + b).toString(),
            (a * b).toString(),
            (2 * a + b).toString()
        )
        return Task(
            id = "math-formula-per-rect-$a-$b",
            category = category,
            prompt = TextVariator(random).pick(
                listOf(
                    "Найди периметр прямоугольника со сторонами $a см и $b см",
                    "У прямоугольника стороны $a см и $b см. Чему равен периметр?",
                    "Сколько сантиметров периметр прямоугольника $a см на $b см?"
                )
            ),
            inputType = AnswerInputType.CHOICE,
            choices = TaskChoices.withAnswer(answer, wrong, random),
            acceptedAnswers = listOf(answer),
            hint = "У прямоугольника две пары равных сторон",
            hints = Task.buildHints("Сложи длину и ширину, потом умножь на 2", "У прямоугольника две пары равных сторон"),
            difficultyLevel = level,
            skillTag = SkillTag.MATH_FORMULA
        )
    }

    private fun areaRectangle(max: Int, level: Int, random: Random): Task {
        val a = random.nextInt(2, max.coerceAtMost(12) + 1)
        val b = random.nextInt(2, max.coerceAtMost(12) + 1)
        val answer = (a * b).toString()
        val wrong = listOf(
            (2 * (a + b)).toString(),
            (a + b).toString(),
            (a * b + a).toString()
        )
        return Task(
            id = "math-formula-area-rect-$a-$b",
            category = category,
            prompt = TextVariator(random).pick(
                listOf(
                    "Найди площадь прямоугольника со сторонами $a см и $b см",
                    "Чему равна площадь прямоугольника $a см на $b см?",
                    "У прямоугольника длина $a см, ширина $b см. Найди площадь"
                )
            ),
            inputType = AnswerInputType.CHOICE,
            choices = TaskChoices.withAnswer(answer, wrong, random),
            acceptedAnswers = listOf(answer),
            hint = "Площадь прямоугольника: длина × ширина",
            hints = Task.buildHints("Не путай площадь с периметром", "Площадь прямоугольника: длина × ширина"),
            difficultyLevel = level,
            skillTag = SkillTag.MATH_FORMULA
        )
    }

    private fun areaSquare(max: Int, level: Int, random: Random): Task {
        val side = random.nextInt(2, max.coerceAtMost(12) + 1)
        val answer = (side * side).toString()
        val wrong = listOf(
            (side * 4).toString(),
            (side * 2).toString(),
            (side * side + side).toString()
        )
        return Task(
            id = "math-formula-area-square-$side",
            category = category,
            prompt = TextVariator(random).pick(
                listOf(
                    "Найди площадь квадрата со стороной $side см",
                    "Чему равна площадь квадрата, если его сторона $side см?",
                    "У квадрата сторона $side см. Найди площадь"
                )
            ),
            inputType = AnswerInputType.CHOICE,
            choices = TaskChoices.withAnswer(answer, wrong, random),
            acceptedAnswers = listOf(answer),
            hint = "Площадь квадрата: сторона × сторона",
            hints = Task.buildHints("Не умножай на 4: это периметр", "Площадь квадрата: сторона × сторона"),
            difficultyLevel = level,
            skillTag = SkillTag.MATH_FORMULA
        )
    }
}
