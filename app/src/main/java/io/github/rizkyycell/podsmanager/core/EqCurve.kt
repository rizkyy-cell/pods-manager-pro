package io.github.rizkyycell.podsmanager.core

import kotlin.math.ln

enum class EqPreset(val label: String, val gains: List<Int>) {
    FLAT("Datar", listOf(0, 0, 0, 0, 0)),
    BASS("Bass", listOf(7, 4, 0, 0, 1)),
    VOCAL("Vokal", listOf(-2, 0, 4, 4, 0)),
    TREBLE("Treble", listOf(0, 0, 0, 4, 6)),
    CUSTOM("Kustom", listOf(0, 0, 0, 0, 0)),
}

object EqCurve {
    const val MAX_GAIN = 12
    val frequencies = listOf(60, 230, 910, 3_600, 14_000)

    fun gainAt(frequency: Double, gains: List<Int>): Double {
        if (frequency <= frequencies.first()) return gains.first().toDouble()
        if (frequency >= frequencies.last()) return gains.last().toDouble()
        val upper = frequencies.indexOfFirst { it >= frequency }
        val low = frequencies[upper - 1]
        val high = frequencies[upper]
        val part = ln(frequency / low) / ln(high.toDouble() / low)
        return gains[upper - 1] + (gains[upper] - gains[upper - 1]) * part
    }
}
