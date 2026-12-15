package ru.slyshumuzyku.app.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScalesTest {
    @Test fun majorAndNaturalMinorUseCorrectSemitoneFormulas() {
        assertEquals(listOf(2, 2, 1, 2, 2, 2, 1), ScaleMode.MAJOR.formula)
        assertEquals(listOf(2, 1, 2, 2, 1, 2, 2), ScaleMode.NATURAL_MINOR.formula)
        val cMajor = generateScale(ScaleKey('C', 0, 60), ScaleMode.MAJOR)
        val aMinor = generateScale(ScaleKey('A', 0, 57), ScaleMode.NATURAL_MINOR)
        assertEquals(listOf(0, 2, 4, 5, 7, 9, 11, 12), cMajor.notes.map { it.midi - 60 })
        assertEquals(listOf(0, 2, 3, 5, 7, 8, 10, 12), aMinor.notes.map { it.midi - 57 })
    }

    @Test fun scaleSpellingFollowsDiatonicLettersForSharpsAndFlats() {
        val ebMajor = generateScale(ScaleKey('E', -1, 63), ScaleMode.MAJOR)
        assertEquals(listOf("Eb", "F", "G", "Ab", "Bb", "C", "D", "Eb"), ebMajor.notes.map { it.spelling })
        assertEquals(listOf("Ми-бемоль", "Фа", "Соль", "Ля-бемоль", "Си-бемоль", "До", "Ре", "Ми-бемоль"), ebMajor.notes.map { it.russianName })
        val gMajor = generateScale(ScaleKey('G', 0, 67), ScaleMode.MAJOR)
        assertEquals(listOf("G", "A", "B", "C", "D", "E", "F#", "G"), gMajor.notes.map { it.spelling })
        val dMajor = generateScale(ScaleKey('D', 0, 62), ScaleMode.MAJOR)
        assertEquals("C#", dMajor.notes[6].spelling)
        val eMajor = generateScale(ScaleKey('E', 0, 64), ScaleMode.MAJOR)
        assertEquals("D#", eMajor.notes[6].spelling)
        val bMinor = generateScale(ScaleKey('B', 0, 59), ScaleMode.NATURAL_MINOR)
        assertEquals("A", bMinor.notes[6].spelling)
    }

    @Test fun parallelKeysWorkFromMajorDownAndMinorUpAndUseSamePitchCollection() {
        beginnerRelativePairs().forEach { pair ->
            assertEquals(pair.minor to ScaleMode.NATURAL_MINOR, relativeKey(pair.major, ScaleMode.MAJOR))
            assertEquals(pair.major to ScaleMode.MAJOR, relativeKey(pair.minor, ScaleMode.NATURAL_MINOR))
            assertEquals(pair.majorScale.notes.dropLast(1).map { it.midi % 12 }.toSet(), pair.minorScale.notes.dropLast(1).map { it.midi % 12 }.toSet())
            assertEquals(3, pair.major.tonicMidi - pair.minor.tonicMidi)
        }
        assertEquals(listOf("До мажор" to "Ля минор", "Соль мажор" to "Ми минор", "Ре мажор" to "Си минор"), beginnerRelativePairs().map { it.major.title(ScaleMode.MAJOR) to it.minor.title(ScaleMode.NATURAL_MINOR) })
    }

    @Test fun relativeKeyExercisesResolveOrderedPhraseOnTargetTonicBothDirections() {
        beginnerRelativePairs().forEach { pair ->
            listOf(ScaleMode.MAJOR, ScaleMode.NATURAL_MINOR).forEach { target ->
                val question = createRelativeKeyQuestion(pair, target)
                val tonic = if (target == ScaleMode.MAJOR) pair.major else pair.minor
                assertEquals(tonic.tonicMidi, question.phrase.last())
                assertTrue(question.phrase.size >= 4)
                assertEquals(if (target == ScaleMode.MAJOR) 0 else 1, question.answerIndex)
            }
        }
    }
}
