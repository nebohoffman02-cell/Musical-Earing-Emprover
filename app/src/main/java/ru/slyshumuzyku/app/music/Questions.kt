package ru.slyshumuzyku.app.music

import kotlin.random.Random

enum class Direction(val title: String) { HIGHER("Выше"), LOWER("Ниже"), SAME("Одинаково") }

data class PitchQuestion(val firstMidi: Int, val secondMidi: Int, val correct: Direction) {
    companion object {
        fun create(random: Random = Random.Default): PitchQuestion {
            val first = random.nextInt(55, 73)
            val direction = Direction.entries[random.nextInt(Direction.entries.size)]
            val second = when (direction) {
                Direction.HIGHER -> first + random.nextInt(1, 8)
                Direction.LOWER -> first - random.nextInt(1, 8)
                Direction.SAME -> first
            }
            return PitchQuestion(first, second, direction)
        }
    }
}

object MusicMath {
    private val noteNames = listOf("До", "До♯", "Ре", "Ре♯", "Ми", "Фа", "Фа♯", "Соль", "Соль♯", "Ля", "Ля♯", "Си")
    fun frequency(midi: Int): Double = 440.0 * Math.pow(2.0, (midi - 69) / 12.0)
    fun noteName(midi: Int): String = "${noteNames[Math.floorMod(midi, 12)]}${Math.floorDiv(midi, 12) - 1}"
    fun intervalSemitones(firstMidi: Int, secondMidi: Int): Int = kotlin.math.abs(secondMidi - firstMidi)
}
