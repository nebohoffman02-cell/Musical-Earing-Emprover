package ru.slyshumuzyku.app.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class CourseTest {
    @Test fun beginnerCourseHasThreeOrderedChaptersWithRussianLessonContent() {
        val chapters = beginnerCourseChapters()
        assertEquals(listOf("Высота звука", "Полутон и тон", "Терции"), chapters.map { it.title })
        chapters.forEach {
            assertTrue(it.explanation.isNotBlank())
            assertTrue(it.exampleDescription.isNotBlank())
            assertTrue(it.trainingDescription.isNotBlank())
            assertTrue(it.checkpointDescription.isNotBlank())
        }
    }

    @Test fun courseQuestionsUsePitchAndExpectedIntervalModes() {
        val pitch = createCourseQuestions(0, checkpoint = true, count = 6, random = Random(1))
        assertEquals(6, pitch.size)
        assertTrue(pitch.all { it is CourseQuestion.Pitch })

        listOf(1 to listOf(IntervalKind.MINOR_SECOND, IntervalKind.MAJOR_SECOND), 2 to listOf(IntervalKind.MINOR_THIRD, IntervalKind.MAJOR_THIRD)).forEach { (chapter, expected) ->
            val practice = createCourseQuestions(chapter, checkpoint = false, count = 20, random = Random(chapter))
            val checkpoint = createCourseQuestions(chapter, checkpoint = true, count = 20, random = Random(chapter + 20))
            assertTrue(practice.all { it is CourseQuestion.Interval && it.value.isComparison })
            assertTrue(checkpoint.all { it is CourseQuestion.Interval && !it.value.isComparison })
            assertTrue((practice + checkpoint).filterIsInstance<CourseQuestion.Interval>().all { it.value.first in expected })
        }
    }

    @Test fun progressRoundTripsCurrentStepCompletionAndCheckpointResult() {
        val progress = CourseProgress(chapterIndex = 2, step = CourseStep.TRAINING, completedChapters = setOf(0, 1), checkpointScores = mapOf(0 to 100, 1 to 67))
        assertEquals(progress, CourseProgress.decode(progress.encode()))
        assertEquals(CourseProgress(), CourseProgress.decode("not-a-course-state"))
        assertFalse(CourseProgress.decode("2|COMPLETE|0,1,9|0:101,2:88").completedChapters.contains(9))
        assertTrue(CourseProgress.decode("2|COMPLETE|0,1,9|0:101,2:88").checkpointScores.containsKey(2))
    }
}
