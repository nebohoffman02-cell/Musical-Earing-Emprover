package ru.slyshumuzyku.app.music

import kotlin.random.Random

enum class IntervalKind(val id: String, val title: String, val semitones: Int, val shortTitle: String) {
    MINOR_SECOND("m2", "Малая секунда", 1, "м. 2"),
    MAJOR_SECOND("M2", "Большая секунда", 2, "б. 2"),
    MINOR_THIRD("m3", "Малая терция", 3, "м. 3"),
    MAJOR_THIRD("M3", "Большая терция", 4, "б. 3"),
    PERFECT_FOURTH("P4", "Чистая кварта", 5, "ч. 4"),
    PERFECT_FIFTH("P5", "Чистая квинта", 7, "ч. 5");

    companion object { fun fromId(id: String): IntervalKind? = entries.firstOrNull { it.id == id } }
}

enum class IntervalMode(val title: String) { COMPARE("Какой интервал шире?"), RECOGNIZE("Узнай интервал") }
enum class IntervalMotion(val title: String) { ASCENDING("Восходящее"), DESCENDING("Нисходящее"), HARMONIC("Одновременно") }
enum class AnchorMode(val title: String) { SAME("Общая опорная нота"), DIFFERENT("Разные опорные ноты") }

data class IntervalExerciseSet(
    val id: String,
    val title: String,
    val mode: IntervalMode,
    val intervalIds: List<String>,
    val motion: IntervalMotion = IntervalMotion.ASCENDING,
    val minMidi: Int = 55,
    val maxMidi: Int = 79,
    val questionCount: Int = 10,
    val anchorMode: AnchorMode = AnchorMode.SAME,
    val custom: Boolean = false
) {
    val intervals: List<IntervalKind> get() = intervalIds.mapNotNull(IntervalKind::fromId).distinct()

    fun validationError(): String? {
        if (title.isBlank()) return "Добавь название набора."
        if (intervals.size != intervalIds.distinct().size || intervals.size != intervalIds.size) return "Выбери только доступные интервалы."
        if (intervals.size < 2) return "Для упражнения нужно выбрать минимум два интервала."
        if (mode == IntervalMode.COMPARE && intervals.map { it.semitones }.distinct().size < 2) return "Для сравнения выбери интервалы разной ширины."
        if (questionCount !in 3..20) return "Количество вопросов должно быть от 3 до 20."
        if (minMidi !in 48..84 || maxMidi !in 48..84 || minMidi >= maxMidi) return "Проверь границы диапазона нот."
        if (feasibleRoots(intervals, motion, minMidi, maxMidi).isEmpty()) return "В этом диапазоне выбранные интервалы не помещаются. Расширь диапазон нот."
        if (mode == IntervalMode.COMPARE && anchorMode == AnchorMode.DIFFERENT && !canCompareFromDifferentRoots(intervals, motion, minMidi, maxMidi)) {
            return "Для разных опор расширь диапазон: обе ноты должны отличаться."
        }
        return null
    }

    fun encode(): String = listOf(
        id.replace("~", " "), title.replace("~", " ").replace("\n", " "), mode.name, intervalIds.joinToString(","), motion.name, minMidi, maxMidi,
        questionCount, anchorMode.name
    ).joinToString("~")

    companion object {
        fun decode(encoded: String): IntervalExerciseSet? = runCatching {
            val parts = encoded.split('~')
            require(parts.size == 9)
            IntervalExerciseSet(
                id = parts[0], title = parts[1], mode = IntervalMode.valueOf(parts[2]),
                intervalIds = parts[3].split(',').filter(String::isNotBlank),
                motion = IntervalMotion.valueOf(parts[4]), minMidi = parts[5].toInt(), maxMidi = parts[6].toInt(),
                questionCount = parts[7].toInt(), anchorMode = AnchorMode.valueOf(parts[8]), custom = true
            ).takeIf { it.validationError() == null }
        }.getOrNull()
    }
}

data class IntervalQuestion(
    val first: IntervalKind,
    val firstRoot: Int,
    val second: IntervalKind? = null,
    val secondRoot: Int = firstRoot,
    val motion: IntervalMotion,
    val options: List<IntervalKind>,
    val correctIndex: Int
) {
    val isComparison: Boolean get() = second != null
    val correctInterval: IntervalKind get() = if (isComparison) if (correctIndex == 0) first else requireNotNull(second) else first
}

object IntervalQuestionFactory {
    fun create(set: IntervalExerciseSet, random: Random = Random.Default): IntervalQuestion {
        require(set.validationError() == null) { set.validationError() ?: "Некорректный набор" }
        val kinds = set.intervals
        if (set.mode == IntervalMode.COMPARE) {
            val pair = kinds.shuffled(random).take(2)
            val commonRoots = feasibleRoots(pair, set.motion, set.minMidi, set.maxMidi)
            val secondRoots = feasibleRoots(listOf(pair[1]), set.motion, set.minMidi, set.maxMidi)
            val firstRoot = if (set.anchorMode == AnchorMode.SAME) commonRoots.random(random) else {
                commonRoots.filter { root -> secondRoots.any { it != root } }.random(random)
            }
            val secondRoot = if (set.anchorMode == AnchorMode.SAME) firstRoot else secondRoots.filter { it != firstRoot }.random(random)
            val correct = if (pair[0].semitones > pair[1].semitones) 0 else 1
            return IntervalQuestion(pair[0], firstRoot, pair[1], secondRoot, set.motion, pair, correct)
        }
        val chosen = kinds.random(random)
        val options = kinds.shuffled(random)
        return IntervalQuestion(chosen, feasibleRoots(listOf(chosen), set.motion, set.minMidi, set.maxMidi).random(random), motion = set.motion, options = options, correctIndex = options.indexOf(chosen))
    }
}

fun feasibleRoots(intervals: List<IntervalKind>, motion: IntervalMotion, minMidi: Int, maxMidi: Int): List<Int> {
    if (intervals.isEmpty() || minMidi >= maxMidi) return emptyList()
    return (minMidi..maxMidi).filter { root ->
        val offsets = intervals.flatMap { kind -> when (motion) {
            IntervalMotion.ASCENDING, IntervalMotion.HARMONIC -> listOf(0, kind.semitones)
            IntervalMotion.DESCENDING -> listOf(0, -kind.semitones)
        } }
        offsets.all { root + it in minMidi..maxMidi }
    }
}

private fun canCompareFromDifferentRoots(intervals: List<IntervalKind>, motion: IntervalMotion, minMidi: Int, maxMidi: Int): Boolean {
    for (firstIndex in intervals.indices) for (secondIndex in firstIndex + 1 until intervals.size) {
        val pair = listOf(intervals[firstIndex], intervals[secondIndex])
        val sharedRoots = feasibleRoots(pair, motion, minMidi, maxMidi)
        val secondRoots = feasibleRoots(listOf(pair[1]), motion, minMidi, maxMidi)
        if (sharedRoots.none { firstRoot -> secondRoots.any { secondRoot -> secondRoot != firstRoot } }) return false
    }
    return true
}

fun intervalNotePair(root: Int, interval: IntervalKind, motion: IntervalMotion): Pair<Int, Int> = when (motion) {
    IntervalMotion.ASCENDING -> root to root + interval.semitones
    IntervalMotion.DESCENDING -> root to root - interval.semitones
    IntervalMotion.HARMONIC -> root to root + interval.semitones
}

fun builtInIntervalSets(): List<IntervalExerciseSet> = listOf(
    IntervalExerciseSet("compare-seconds", "Секунды: какая шире?", IntervalMode.COMPARE, listOf("m2", "M2")),
    IntervalExerciseSet("compare-thirds", "Терции: малая и большая", IntervalMode.COMPARE, listOf("m3", "M3")),
    IntervalExerciseSet("compare-fourths-fifths", "Кварта или квинта", IntervalMode.COMPARE, listOf("P4", "P5")),
    IntervalExerciseSet("recognize-foundation", "Назови интервал", IntervalMode.RECOGNIZE, IntervalKind.entries.map { it.id }),
    IntervalExerciseSet("recognize-near", "Секунды и терции", IntervalMode.RECOGNIZE, listOf("m2", "M2", "m3", "M3"))
)
