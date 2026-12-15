package ru.slyshumuzyku.app.music

import kotlin.random.Random

enum class CourseStep { THEORY, EXAMPLE, TRAINING, CHECKPOINT, COMPLETE }

data class CourseProgress(
    val chapterIndex: Int = 0,
    val step: CourseStep = CourseStep.THEORY,
    val completedChapters: Set<Int> = emptySet(),
    val checkpointScores: Map<Int, Int> = emptyMap()
) {
    fun encode(): String = listOf(
        chapterIndex.toString(),
        step.name,
        completedChapters.sorted().joinToString(","),
        checkpointScores.toSortedMap().entries.joinToString(",") { "${it.key}:${it.value}" }
    ).joinToString("|")

    companion object {
        fun decode(value: String?): CourseProgress {
            if (value.isNullOrBlank()) return CourseProgress()
            return runCatching {
                val parts = value.split('|')
                val chapter = parts[0].toInt().coerceIn(0, 2)
                val step = CourseStep.valueOf(parts[1])
                val completed = parts.getOrElse(2) { "" }.split(',').mapNotNull(String::toIntOrNull).filter { it in 0..2 }.toSet()
                val scores = parts.getOrElse(3) { "" }.split(',').mapNotNull { encoded ->
                    val pair = encoded.split(':')
                    val index = pair.getOrNull(0)?.toIntOrNull()
                    val score = pair.getOrNull(1)?.toIntOrNull()
                    if (index != null && index in 0..2 && score != null && score in 0..100) index to score else null
                }.toMap()
                CourseProgress(chapter, step, completed, scores)
            }.getOrDefault(CourseProgress())
        }
    }
}

data class CourseChapter(
    val title: String,
    val explanation: String,
    val exampleDescription: String,
    val trainingDescription: String,
    val checkpointDescription: String
)

fun beginnerCourseChapters() = listOf(
    CourseChapter(
        "Высота звука",
        "У каждой ноты есть высота. Если колебания становятся чаще, звук кажется выше; если реже — ниже. Иногда две разные сыгранные ноты могут оказаться на одной высоте.",
        "Сравни две ноты: сначала До, затем Соль. Услышь, как меняется высота.",
        "В короткой серии определи, стала вторая нота выше, ниже или осталась такой же.",
        "Ответь на три новых вопроса без подсказки."
    ),
    CourseChapter(
        "Полутон и тон",
        "Полутон — ближайшее расстояние между соседними клавишами фортепиано. Два полутона составляют тон. Малая секунда охватывает один полутон, большая — два.",
        "Послушай восходящую малую секунду, а затем большую. Большая секунда звучит чуть шире.",
        "Сравни малую и большую секунды и выбери более широкую.",
        "Теперь услышь одну секунду и назови её: малая или большая."
    ),
    CourseChapter(
        "Терции",
        "Малая терция включает три полутона, большая — четыре. Сравнивай расстояние между крайними нотами, не пытаясь угадать мелодию.",
        "Сначала сравни малую и большую терции от одной опорной ноты.",
        "В тренировке сравнивай терции. В короткой проверке перейди от сравнения к распознаванию названия.",
        "Узнай малую или большую терцию в трёх новых звучаниях."
    )
)

sealed interface CourseQuestion {
    data class Pitch(val value: PitchQuestion) : CourseQuestion
    data class Interval(val value: IntervalQuestion) : CourseQuestion
}

fun courseIntervalSet(chapterIndex: Int, checkpoint: Boolean, questionCount: Int = 4): IntervalExerciseSet {
    val mode = when {
        checkpoint -> IntervalMode.RECOGNIZE
        else -> IntervalMode.COMPARE
    }
    val intervals = when (chapterIndex) {
        1 -> listOf(IntervalKind.MINOR_SECOND, IntervalKind.MAJOR_SECOND)
        2 -> listOf(IntervalKind.MINOR_THIRD, IntervalKind.MAJOR_THIRD)
        else -> error("Интервальные главы: 1 или 2")
    }
    return IntervalExerciseSet(
        id = "course-$chapterIndex-${if (checkpoint) "check" else "practice"}",
        title = beginnerCourseChapters()[chapterIndex].title,
        mode = mode,
        intervalIds = intervals.map { it.id },
        minMidi = 55,
        maxMidi = 79,
        questionCount = questionCount,
        custom = false
    )
}

fun createCourseQuestions(chapterIndex: Int, checkpoint: Boolean, count: Int, random: Random = Random.Default): List<CourseQuestion> = when (chapterIndex) {
    0 -> List(count) { CourseQuestion.Pitch(PitchQuestion.create(random)) }
    1, 2 -> {
        val set = courseIntervalSet(chapterIndex, checkpoint, count)
        List(count) { CourseQuestion.Interval(IntervalQuestionFactory.create(set, random)) }
    }
    else -> error("Неизвестная глава курса")
}
