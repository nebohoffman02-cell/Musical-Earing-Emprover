package ru.slyshumuzyku.app.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class IntervalsTest {
    @Test fun starterIntervalsUseTheirStandardSemitoneWidths() {
        assertEquals(listOf(1, 2, 3, 4, 5, 7), IntervalKind.entries.map { it.semitones })
    }

    @Test fun comparisonAlwaysPairsDifferentWidthsAndKeepsEveryNoteInRange() {
        builtInIntervalSets().filter { it.mode == IntervalMode.COMPARE }.forEach { set ->
            repeat(150) { seed ->
                val q = IntervalQuestionFactory.create(set, Random(seed))
                val second = requireNotNull(q.second)
                assertNotEquals(q.first.semitones, second.semitones)
                assertEquals(if (q.first.semitones > second.semitones) 0 else 1, q.correctIndex)
                listOf(q.first to q.firstRoot, second to q.secondRoot).forEach { (kind, root) ->
                    val notes = intervalNotePair(root, kind, q.motion)
                    assertTrue(notes.first in set.minMidi..set.maxMidi)
                    assertTrue(notes.second in set.minMidi..set.maxMidi)
                }
                if (set.anchorMode == AnchorMode.SAME) assertEquals(q.firstRoot, q.secondRoot)
            }
        }
    }

    @Test fun recognitionAlwaysIncludesItsAnswerAndFitsRangeForEveryMotion() {
        IntervalMotion.entries.forEachIndexed { index, motion ->
            val set = builtInIntervalSets().first { it.id == "recognize-foundation" }.copy(motion = motion)
            repeat(150) { seed ->
                val q = IntervalQuestionFactory.create(set, Random(seed + index * 10_000))
                assertEquals(q.first, q.options[q.correctIndex])
                val pair = intervalNotePair(q.firstRoot, q.first, motion)
                assertTrue(pair.first in set.minMidi..set.maxMidi)
                assertTrue(pair.second in set.minMidi..set.maxMidi)
            }
        }
    }

    @Test fun differentSupportModeAlwaysUsesDifferentStartingNotes() {
        IntervalMotion.entries.forEachIndexed { index, motion ->
            val set = builtInIntervalSets().first { it.id == "compare-fourths-fifths" }.copy(motion = motion, anchorMode = AnchorMode.DIFFERENT)
            repeat(120) { seed ->
                val q = IntervalQuestionFactory.create(set, Random(seed + index * 10_000))
                assertNotEquals(q.firstRoot, q.secondRoot)
            }
        }
    }

    @Test fun invalidOrImpossibleSavedSetsAreRejected() {
        val base = builtInIntervalSets().first()
        assertFalse(base.copy(intervalIds = listOf("m2")).validationError().isNullOrBlank())
        assertFalse(base.copy(minMidi = 60, maxMidi = 61, intervalIds = listOf("m2", "M2")).validationError().isNullOrBlank())
        assertFalse(base.copy(questionCount = 21).validationError().isNullOrBlank())
        assertFalse(base.copy(intervalIds = listOf("m2", "M2"), minMidi = 60, maxMidi = 62, anchorMode = AnchorMode.DIFFERENT).validationError().isNullOrBlank())
        assertEquals(null, IntervalExerciseSet.decode(base.copy(intervalIds = listOf("unknown", "m2")).encode()))
    }

    @Test fun customSetRoundTripsOnlyAfterValidation() {
        val custom = builtInIntervalSets().first().copy(id = "mine", title = "Мой набор", minMidi = 54, maxMidi = 76, custom = true)
        assertEquals(custom.copy(custom = true), IntervalExerciseSet.decode(custom.encode()))
    }

    @Test fun motionsProduceAscendingDescendingAndSimultaneousPairs() {
        assertEquals(60 to 64, intervalNotePair(60, IntervalKind.MAJOR_THIRD, IntervalMotion.ASCENDING))
        assertEquals(60 to 56, intervalNotePair(60, IntervalKind.MAJOR_THIRD, IntervalMotion.DESCENDING))
        assertEquals(60 to 64, intervalNotePair(60, IntervalKind.MAJOR_THIRD, IntervalMotion.HARMONIC))
    }
}
