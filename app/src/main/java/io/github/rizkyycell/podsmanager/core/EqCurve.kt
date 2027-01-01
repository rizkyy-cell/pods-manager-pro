package io.github.rizkyycell.podsmanager.core

import kotlin.math.ln
import kotlin.math.roundToInt

data class EqEffect(val name: String, val gains: List<Int>)

object EqCurve {
    const val MAX_GAIN = 12
    private const val CODE = "PMP-EQ"
    val frequencies = listOf(31, 62, 125, 250, 500, 1_000, 2_000, 4_000, 8_000, 16_000)
    val flat = List(10) { 0 }
    private val oldFrequencies = listOf(60, 230, 910, 3_600, 14_000)

    val music = listOf(
        effect("Datar", 0, 0, 0, 0, 0, 0, 0, 0, 0, 0),
        effect("Jernih", -2, -2, -2, -2, 0, 2, 4, 4, 3, 2),
        effect("Suara tajam", 0, 0, -1, -1, 0, 1, 3, 5, 6, 6),
        effect("Bass", 7, 6, 5, 2, 0, 0, 0, 0, 1, 1),
        effect("Bass dalam", 9, 7, 3, 0, -1, -1, 0, 0, 0, 0),
        effect("Bass ritmis", 4, 6, 6, 3, -1, -1, 1, 2, 2, 1),
        effect("Treble", 0, 0, 0, 0, 0, 1, 3, 5, 6, 6),
        effect("Pop", -1, 0, 1, 3, 4, 4, 2, 1, 0, -1),
        effect("Rock", 5, 4, 2, 0, -1, -1, 1, 3, 4, 4),
        effect("Metal", 5, 4, 1, 2, 3, 1, 2, 4, 5, 4),
        effect("Jazz", 3, 3, 1, 2, -1, -1, 0, 1, 3, 3),
        effect("Klasik", 4, 3, 2, 1, -1, -1, 0, 2, 3, 3),
        effect("Dance", 6, 5, 3, 0, 0, 1, 2, 3, 3, 2),
        effect("EDM", 6, 5, 2, -1, -2, 1, 1, 2, 4, 5),
        effect("Deep house", 6, 6, 3, 1, -1, -2, 0, 1, 2, 2),
        effect("Hip hop", 6, 5, 2, 2, -1, 0, 1, 1, 2, 3),
        effect("R&B", 4, 6, 4, 1, -1, 0, 2, 2, 2, 3),
        effect("Dangdut", 5, 5, 2, 0, 1, 2, 3, 3, 3, 2),
        effect("Koplo", 6, 5, 1, 1, 2, 2, 3, 4, 4, 3),
        effect("Akustik", 3, 3, 2, 1, 1, 1, 2, 3, 2, 1),
        effect("Piano", 2, 1, 0, 2, 2, 1, 3, 3, 2, 2),
        effect("Folk", 1, 2, 2, 1, 0, 1, 2, 2, 1, 0),
        effect("Country", 3, 2, 1, 0, 1, 2, 2, 3, 3, 2),
        effect("Blues", 4, 3, 2, 1, 0, 1, 2, 1, 1, 0),
        effect("Latin", 4, 3, 0, 0, -1, -1, 0, 2, 4, 5),
        effect("Reggae", 4, 4, 1, -1, 0, 1, 3, 3, 1, 1),
        effect("Lo-fi", 3, 4, 3, 2, 1, 0, -2, -4, -5, -6),
        effect("Lagu pelan", 2, 1, 1, 2, 2, 2, 1, 0, -1, -2),
        effect("Pesta", 6, 5, 1, -1, 0, 0, 1, 3, 5, 5),
        effect("Konser", -2, 0, 2, 3, 3, 3, 2, 2, 1, 1),
        effect("DJ", 6, 4, 0, -2, -2, 0, 2, 4, 5, 4),
        effect("Anime dan game", 3, 3, 1, 0, 1, 2, 4, 4, 3, 3),
        effect("Vokal", -3, -2, -1, 1, 3, 4, 4, 3, 1, 0),
        effect("Podcast", -6, -4, -1, 2, 3, 4, 4, 2, -1, -3),
        effect("Film", 5, 4, 2, 0, 1, 3, 3, 2, 3, 2),
        effect("Malam hari", -4, -3, -1, 1, 2, 2, 1, 0, -2, -3),
        effect("Keras", 5, 4, 1, 0, 0, 1, 2, 3, 4, 5),
        effect("Langkah kaki", -5, -4, -2, 1, 2, 3, 5, 6, 4, 1),
    )

    val headsets = listOf(
        effect("TWS kedap suara", 1, 1, 0, -1, 0, 1, 2, 1, 2, 3),
        effect("Earbud terbuka", 6, 6, 4, 2, 0, 0, 1, 1, 2, 2),
        effect("Headset besar tertutup", -1, -1, -2, -1, 0, 1, 1, 2, 1, 2),
        effect("Headset terbuka", 5, 4, 2, 0, 0, 0, 0, 1, 1, 2),
        effect("Bass terlalu tebal", -4, -4, -3, -2, 0, 1, 1, 1, 1, 1),
        effect("Bass terlalu tipis", 6, 6, 4, 2, 0, 0, 0, 0, 0, 0),
        effect("Suara terlalu tajam", 1, 1, 0, 0, 0, 0, -1, -4, -5, -3),
        effect("Suara mendam", -1, -1, -2, -2, -1, 1, 3, 4, 5, 5),
        effect("Vokal tenggelam", -2, -2, -2, -1, 1, 3, 4, 3, 1, 0),
    )

    private fun effect(name: String, vararg gains: Int) = EqEffect(name, gains.toList())

    fun find(name: String): EqEffect? = (music + headsets).firstOrNull { it.name == name }

    fun migrate(gains: List<Int>): List<Int> = when (gains.size) {
        frequencies.size -> gains
        oldFrequencies.size -> frequencies.map { gainAt(it.toDouble(), gains, oldFrequencies).roundToInt() }
        else -> flat
    }

    fun gainAt(frequency: Double, gains: List<Int>, points: List<Int> = frequencies): Double {
        if (frequency <= points.first()) return gains.first().toDouble()
        if (frequency >= points.last()) return gains.last().toDouble()
        val upper = points.indexOfFirst { it >= frequency }
        val low = points[upper - 1]
        val high = points[upper]
        val part = ln(frequency / low) / ln(high.toDouble() / low)
        return gains[upper - 1] + (gains[upper] - gains[upper - 1]) * part
    }

    fun withTreble(gains: List<Int>, treble: Int): List<Int> = gains.mapIndexed { index, gain ->
        val share = when (frequencies[index]) {
            2_000 -> 0.3
            4_000 -> 0.7
            8_000, 16_000 -> 1.0
            else -> 0.0
        }
        (gain + treble / 100.0 * 8 * share).roundToInt().coerceIn(-MAX_GAIN, MAX_GAIN)
    }

    fun encode(effect: EqEffect): String = "$CODE|${clean(effect.name)}|${effect.gains.joinToString(",")}"

    fun decode(text: String): EqEffect? {
        val parts = text.trim().split("|")
        if (parts.size != 3 || parts[0] != CODE) return null
        val gains = parts[2].split(",").map { it.trim().toIntOrNull() ?: return null }
        if (gains.size != frequencies.size) return null
        val name = clean(parts[1]).ifEmpty { return null }
        return EqEffect(name, gains.map { it.coerceIn(-MAX_GAIN, MAX_GAIN) })
    }

    fun clean(name: String): String = name.replace(Regex("[|\\n\\r]"), " ").trim().take(24)
}
