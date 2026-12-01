package com.learnlock.taskengine

/**
 * Возрастные рамки заданий по ориентирам Минпросвещения РФ.
 *
 * Опора:
 * - Приказ Минпросвещения России от 18.05.2023 № 372
 *   (федеральная образовательная программа НОО);
 * - Федеральная рабочая программа «Математика» 1–4 классы
 *   (содержание по классам: пределы чисел, введение ×/÷).
 *
 * [gradeBand]: 0 = дошколка (≤5), далее как школьный класс.
 * [schoolGrade]: 1..4 — совпадает с [SchoolVocabulary.gradeForAge]
 * (≤7 → 1, 8 → 2, 9 → 3, 10+ → 4).
 *
 * READING с 12 лет: без [SkillTag.READ_LETTER] (пропуски букв НОО),
 * остаются «лишнее слово», синонимы и антонимы на более сложном словаре.
 *
 * Это практический потолок для генератора LearnLock, а не полный
 * учебный план: приложение выдаёт короткие устные задания.
 */
object AgeCurriculum {

    /**
     * Класс-ориентир навыков: 0 (дошколка) … 4+.
     * Дошколка отделена от 1 класса, чтобы резать ×/÷ и EN раньше словаря.
     */
    fun gradeBand(ageYears: Int): Int = when {
        ageYears <= 5 -> 0
        ageYears <= 7 -> 1
        ageYears == 8 -> 2
        ageYears == 9 -> 3
        else -> 4
    }

    /** Школьный класс 1..4 для словаря и «классных» ориентиров; делегирует [SchoolVocabulary]. */
    fun schoolGrade(ageYears: Int): Int = SchoolVocabulary.gradeForAge(ageYears)

    /**
     * Навыки, допустимые для возраста без ручного preferredSkill.
     */
    fun allowedSkills(ageYears: Int): Set<SkillTag> {
        val grade = gradeBand(ageYears)
        val math = when (grade) {
            0 -> setOf(SkillTag.MATH_ADD, SkillTag.MATH_COMPARE, SkillTag.MATH_DEFINE)
            1 -> setOf(
                SkillTag.MATH_ADD,
                SkillTag.MATH_SUB,
                SkillTag.MATH_COMPARE,
                SkillTag.MATH_DEFINE
            )
            2 -> setOf(
                SkillTag.MATH_ADD,
                SkillTag.MATH_SUB,
                SkillTag.MATH_COMPARE,
                SkillTag.MATH_MUL,
                SkillTag.MATH_DIV,
                SkillTag.MATH_DEFINE
            )
            else -> setOf(
                SkillTag.MATH_ADD,
                SkillTag.MATH_SUB,
                SkillTag.MATH_COMPARE,
                SkillTag.MATH_MUL,
                SkillTag.MATH_DIV,
                SkillTag.MATH_MIX,
                SkillTag.MATH_FORMULA,
                SkillTag.MATH_DEFINE
            )
        }
        // READING: «вставь букву» — навык НОО; с ~12 лет уходим в семантику (лишнее/синоним/антоним/определения).
        val reading = when {
            grade <= 1 -> setOf(SkillTag.READ_LETTER, SkillTag.READ_ODD, SkillTag.READ_DEFINE)
            grade == 2 -> setOf(
                SkillTag.READ_LETTER,
                SkillTag.READ_ODD,
                SkillTag.READ_SYNONYM,
                SkillTag.READ_ANTONYM,
                SkillTag.READ_DEFINE
            )
            ageYears <= 11 -> setOf(
                SkillTag.READ_LETTER,
                SkillTag.READ_ODD,
                SkillTag.READ_SYNONYM,
                SkillTag.READ_ANTONYM,
                SkillTag.READ_DEFINE
            )
            else -> setOf(
                SkillTag.READ_ODD,
                SkillTag.READ_SYNONYM,
                SkillTag.READ_ANTONYM,
                SkillTag.READ_DEFINE
            )
        }
        val logic = when (grade) {
            0 -> setOf(SkillTag.LOGIC_SEQ, SkillTag.LOGIC_ANALOGY)
            1 -> setOf(SkillTag.LOGIC_SEQ, SkillTag.LOGIC_ANALOGY, SkillTag.LOGIC_PATTERN)
            2 -> setOf(
                SkillTag.LOGIC_SEQ,
                SkillTag.LOGIC_ANALOGY,
                SkillTag.LOGIC_PATTERN,
                SkillTag.LOGIC_WORD
            )
            else -> SkillTag.entries.filter { it.category == TaskCategory.LOGIC }.toSet()
        }
        // Английский в НОО обычно со 2 класса; до этого категория EN пропускается ротатором.
        val english = when (grade) {
            0, 1 -> emptySet()
            2 -> setOf(SkillTag.ENG_VOCAB, SkillTag.ENG_IRREGULAR)
            else -> setOf(SkillTag.ENG_VOCAB, SkillTag.ENG_IRREGULAR, SkillTag.ENG_THREE_FORMS)
        }
        return math + reading + logic + english
    }

    fun isSkillAllowed(ageYears: Int, skill: SkillTag): Boolean =
        skill in allowedSkills(ageYears)

    /**
     * Верхняя граница операнда для устных примеров.
     *
     * 1 класс: сложение/вычитание в пределах 20 (ФРП).
     * 2 класс: действия в пределах 100; табличное ×/÷ в пределах 50.
     * 3–4: шире, но для устного режима держим умеренный потолок.
     */
    fun maxOperand(ageYears: Int, skill: SkillTag): Int {
        val grade = gradeBand(ageYears)
        return when (skill) {
            SkillTag.MATH_ADD, SkillTag.MATH_SUB, SkillTag.MATH_COMPARE -> when (grade) {
                0 -> 10
                1 -> 20
                2 -> 100
                3 -> 200
                else -> 500
            }
            SkillTag.MATH_MUL, SkillTag.MATH_DIV -> when (grade) {
                0, 1 -> 1 // навык запрещён; значение не используется
                2 -> 10 // таблица в пределах ~50: множители до 10
                3 -> 12
                else -> 15
            }
            SkillTag.MATH_MIX -> when (grade) {
                0, 1 -> 20
                2 -> 50
                3 -> 100
                else -> 200
            }
            SkillTag.MATH_FORMULA -> when (grade) {
                0, 1, 2 -> 10
                3 -> 20
                else -> 50
            }
            else -> 20
        }
    }

    /** Максимальный результат умножения (ориентир «в пределах 50» для 2 класса). */
    fun maxProduct(ageYears: Int): Int = when (gradeBand(ageYears)) {
        0, 1 -> 0
        2 -> 50
        3 -> 100
        else -> 144
    }

    fun clampSkill(ageYears: Int, skill: SkillTag?, category: TaskCategory): SkillTag? {
        if (skill == null) return null
        if (skill.category != category) return null
        if (isSkillAllowed(ageYears, skill)) return skill
        return null
    }
}
