package io.github.rizkyycell.podsmanager.core

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.sin

enum class Spatial(val label: String) {
    OFF("Mati"),
    WIDE("3D"),
    EIGHT("8D"),
    SIXTEEN("16D"),
    ;

    val turns: Boolean get() = this == EIGHT || this == SIXTEEN
}

data class Orbit(val seconds: Int, val width: Int, val echo: Boolean) {
    fun encode(): String = "$seconds,$width,${if (echo) 1 else 0}"

    fun left(turn: Float): Float = gain(turn, -1)

    fun right(turn: Float): Float = gain(turn, 1)

    private fun gain(turn: Float, side: Int): Float {
        val angle = turn * 2 * PI
        val share = width / 100.0
        val place = sin(angle) * share * side
        val level = sin((place + 1) * PI / 4)
        val depth = (1 - cos(angle)) / 2 * share * DEPTH
        return max(20 * log10(max(level, 0.0001)) - depth, FLOOR).toFloat()
    }

    companion object {
        private const val DEPTH = 1.5
        private const val FLOOR = -30.0
        val speeds = 2..20
        val widths = 10..100

        fun start(kind: Spatial): Orbit = when (kind) {
            Spatial.SIXTEEN -> Orbit(5, 90, true)
            Spatial.EIGHT -> Orbit(10, 75, false)
            else -> Orbit(10, 60, false)
        }

        fun decode(text: String, kind: Spatial): Orbit {
            val parts = text.split(",").map { it.toIntOrNull() ?: return start(kind) }
            if (parts.size != 3) return start(kind)
            return Orbit(
                parts[0].coerceIn(speeds.first, speeds.last),
                parts[1].coerceIn(widths.first, widths.last),
                parts[2] == 1,
            )
        }
    }
}
