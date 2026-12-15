package ru.slyshumuzyku.app.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class QuestionsTest {
    @Test fun everyDirectionIsRepresentedAndCorrect() {
        repeat(500) { index ->
            val q = PitchQuestion.create(Random(index))
            val choices = Direction.entries
            assertEquals(choices.size, choices.distinct().size)
            assertTrue(choices.contains(q.correct))
            when (q.correct) {
                Direction.HIGHER -> assertTrue(q.secondMidi > q.firstMidi)
                Direction.LOWER -> assertTrue(q.secondMidi < q.firstMidi)
                Direction.SAME -> assertEquals(q.firstMidi, q.secondMidi)
            }
        }
    }

    @Test fun frequencyAndIntervalCalculationsAreCorrect() {
        assertEquals(440.0, MusicMath.frequency(69), 0.001)
        assertEquals(12, MusicMath.intervalSemitones(60, 72))
        assertEquals("До4", MusicMath.noteName(60))
    }
}
