package io.github.rizkyycell.podsmanager.core

import kotlin.math.PI
import kotlin.random.Random

enum class NoiseKind(val label: String) {
    WHITE("Putih"),
    PINK("Pink"),
    BROWN("Cokelat"),
    RAIN("Hujan"),
    OCEAN("Ombak"),
}

class NoiseGenerator(private val kind: NoiseKind, private val rate: Int, private val random: Random = Random.Default) {
    private var brown = 0.0
    private var slow = 0.0
    private var drop = 0.0
    private var position = 0L
    private val pink = DoubleArray(3)

    fun fill(buffer: ShortArray) {
        for (index in buffer.indices) {
            buffer[index] = (next().coerceIn(-1.0, 1.0) * Short.MAX_VALUE * 0.9).toInt().toShort()
        }
    }

    private fun next(): Double {
        val white = random.nextDouble() * 2 - 1
        return when (kind) {
            NoiseKind.WHITE -> white * 0.35
            NoiseKind.PINK -> pink(white)
            NoiseKind.BROWN -> brown(white)
            NoiseKind.RAIN -> {
                if (random.nextDouble() < 90.0 / rate) drop = random.nextDouble() * 0.5
                drop *= 0.995
                pink(white) * 0.7 + white * drop
            }
            NoiseKind.OCEAN -> {
                val wave = 0.5 - 0.5 * kotlin.math.cos(2 * PI * position++ / (rate * 9.0))
                slow += 0.08 * (white - slow)
                brown(white) * (0.25 + wave) + slow * wave * wave
            }
        }
    }

    private fun pink(white: Double): Double {
        pink[0] = 0.99765 * pink[0] + white * 0.0990460
        pink[1] = 0.96300 * pink[1] + white * 0.2965164
        pink[2] = 0.57000 * pink[2] + white * 1.0526913
        return (pink[0] + pink[1] + pink[2] + white * 0.1848) * 0.11
    }

    private fun brown(white: Double): Double {
        brown = (brown + white * 0.02) / 1.02
        return brown * 3.0
    }
}
