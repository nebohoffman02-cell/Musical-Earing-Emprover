package ru.slyshumuzyku.app.music

import kotlin.random.Random

enum class ScaleMode(val title: String, val formula: List<Int>) {
    MAJOR("Мажор", listOf(2, 2, 1, 2, 2, 2, 1)),
    NATURAL_MINOR("Натуральный минор", listOf(2, 1, 2, 2, 1, 2, 2))
}

data class ScaleKey(val letter: Char, val accidental: Int, val tonicMidi: Int) {
    init { require(letter.uppercaseChar() in NATURAL_PITCH_CLASS); require(accidental in -1..1) }
    val tonicPitchClass: Int get() = Math.floorMod(NATURAL_PITCH_CLASS.getValue(letter.uppercaseChar()) + accidental, 12)
    val tonicName: String get() = formatNote(letter.uppercaseChar(), accidental)
    fun title(mode: ScaleMode): String = "$tonicName ${if (mode == ScaleMode.MAJOR) "мажор" else "минор"}"
}

data class ScaleNote(val midi: Int, val letter: Char, val accidental: Int, val degree: Int) {
    val spelling: String get() = "${letter.uppercaseChar()}${when (accidental) { -1 -> "b"; 1 -> "#"; else -> "" }}"
    val russianName: String get() = formatNote(letter.uppercaseChar(), accidental)
}

data class MusicalScale(val key: ScaleKey, val mode: ScaleMode, val notes: List<ScaleNote>) {
    val title: String get() = key.title(mode)
    val semitoneSteps: List<Int> get() = mode.formula
}

fun generateScale(key: ScaleKey, mode: ScaleMode): MusicalScale {
    require(Math.floorMod(key.tonicMidi, 12) == key.tonicPitchClass) { "Высота тоники не совпадает с её записью" }
    val firstLetter = LETTERS.indexOf(key.letter.uppercaseChar())
    var midi = key.tonicMidi
    val notes = (0..7).map { degree ->
        val letter = LETTERS[(firstLetter + degree) % LETTERS.size]
        val naturalPc = NATURAL_PITCH_CLASS.getValue(letter)
        val targetPc = Math.floorMod(midi, 12)
        val accidental = normalizeAccidental(targetPc - naturalPc)
        val note = ScaleNote(midi, letter, accidental, degree + 1)
        if (degree < 7) midi += mode.formula[degree]
        note
    }
    return MusicalScale(key, mode, notes)
}

private fun normalizeAccidental(value: Int): Int = when (Math.floorMod(value, 12)) {
    0 -> 0
    1 -> 1
    11 -> -1
    else -> error("Требуется двойной диез/бемоль: $value")
}

fun relativeKey(key: ScaleKey, mode: ScaleMode): Pair<ScaleKey, ScaleMode> {
    val targetMode = if (mode == ScaleMode.MAJOR) ScaleMode.NATURAL_MINOR else ScaleMode.MAJOR
    val offset = if (mode == ScaleMode.MAJOR) -3 else 3
    val letterOffset = if (mode == ScaleMode.MAJOR) -2 else 2
    val oldIndex = LETTERS.indexOf(key.letter.uppercaseChar())
    val newLetter = LETTERS[Math.floorMod(oldIndex + letterOffset, LETTERS.size)]
    val newMidi = key.tonicMidi + offset
    val newAccidental = normalizeAccidental(Math.floorMod(newMidi, 12) - NATURAL_PITCH_CLASS.getValue(newLetter))
    return ScaleKey(newLetter, newAccidental, newMidi) to targetMode
}

data class RelativeKeyPair(val major: ScaleKey, val minor: ScaleKey) {
    init {
        require(relativeKey(major, ScaleMode.MAJOR) == (minor to ScaleMode.NATURAL_MINOR))
        require(relativeKey(minor, ScaleMode.NATURAL_MINOR) == (major to ScaleMode.MAJOR))
    }
    val majorScale = generateScale(major, ScaleMode.MAJOR)
    val minorScale = generateScale(minor, ScaleMode.NATURAL_MINOR)
}

fun beginnerRelativePairs() = listOf(
    RelativeKeyPair(ScaleKey('C', 0, 60), ScaleKey('A', 0, 57)),
    RelativeKeyPair(ScaleKey('G', 0, 67), ScaleKey('E', 0, 64)),
    RelativeKeyPair(ScaleKey('D', 0, 62), ScaleKey('B', 0, 59))
)

data class RelativeKeyQuestion(val pair: RelativeKeyPair, val targetMode: ScaleMode, val phrase: List<Int>) {
    val targetKey: ScaleKey get() = if (targetMode == ScaleMode.MAJOR) pair.major else pair.minor
    val sourceMode: ScaleMode get() = if (targetMode == ScaleMode.MAJOR) ScaleMode.NATURAL_MINOR else ScaleMode.MAJOR
    val sourceKey: ScaleKey get() = if (sourceMode == ScaleMode.MAJOR) pair.major else pair.minor
    val answerIndex: Int get() = if (targetMode == ScaleMode.MAJOR) 0 else 1
}

fun createRelativeKeyQuestion(pair: RelativeKeyPair, targetMode: ScaleMode): RelativeKeyQuestion {
    val scale = if (targetMode == ScaleMode.MAJOR) pair.majorScale else pair.minorScale
    // A short ordered, cadential phrase that lands on the target tonic.
    val phrase = if (targetMode == ScaleMode.MAJOR) listOf(0, 2, 4, 3, 1, 0) else listOf(0, 2, 3, 5, 4, 0)
    return RelativeKeyQuestion(pair, targetMode, phrase.map { scale.notes[it].midi })
}

fun createModeQuestion(random: Random = Random.Default): Pair<MusicalScale, List<MusicalScale>> {
    val key = listOf(
        ScaleKey('C', 0, 60), ScaleKey('D', 0, 62), ScaleKey('E', -1, 63),
        ScaleKey('F', 0, 65), ScaleKey('G', 0, 67), ScaleKey('A', 0, 69), ScaleKey('B', -1, 70)
    ).random(random)
    val answer = ScaleMode.entries.random(random)
    val correct = generateScale(key, answer)
    return correct to ScaleMode.entries.map { generateScale(key, it) }
}

fun formatNote(letter: Char, accidental: Int): String {
    val russian = when (letter.uppercaseChar()) {
        'C' -> "До"; 'D' -> "Ре"; 'E' -> "Ми"; 'F' -> "Фа"; 'G' -> "Соль"; 'A' -> "Ля"; 'B' -> "Си"
        else -> error("Неизвестная нота")
    }
    return russian + when (accidental) { -1 -> "-бемоль"; 1 -> "-диез"; else -> "" }
}

private val LETTERS = listOf('C', 'D', 'E', 'F', 'G', 'A', 'B')
private val NATURAL_PITCH_CLASS = mapOf('C' to 0, 'D' to 2, 'E' to 4, 'F' to 5, 'G' to 7, 'A' to 9, 'B' to 11)
