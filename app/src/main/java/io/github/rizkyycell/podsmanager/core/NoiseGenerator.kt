package io.github.rizkyycell.podsmanager.core

import kotlin.random.Random

enum class NoiseGroup(val label: String) {
    HISS("Desis"),
    RAIN("Hujan"),
    NATURE("Alam"),
    PLACE("Suasana"),
}

enum class NoiseKind(val label: String, val detail: String, val group: NoiseGroup, val file: String? = null) {
    WHITE("Desis tajam", "Menutupi obrolan", NoiseGroup.HISS),
    PINK("Desis lembut", "Fokus dan tidur", NoiseGroup.HISS),
    BROWN("Gemuruh", "Rendah, seperti kabin pesawat", NoiseGroup.HISS),
    RAIN("Hujan ringan", "Rintik yang rata", NoiseGroup.RAIN, "rain"),
    STORM("Hujan badai", "Hujan deras dan angin", NoiseGroup.RAIN, "storm"),
    THUNDER("Hujan petir", "Ada suara guntur", NoiseGroup.RAIN, "thunder"),
    OCEAN("Ombak", "Pantai", NoiseGroup.NATURE, "waves"),
    STREAM("Sungai", "Air mengalir", NoiseGroup.NATURE, "stream"),
    WIND("Angin", "Angin kencang", NoiseGroup.NATURE, "wind"),
    NIGHT("Kebun malam", "Jangkrik", NoiseGroup.NATURE, "night"),
    BIRDS("Kebun pagi", "Kicau burung", NoiseGroup.NATURE, "birds"),
    CITY("Perkotaan", "Lalu lintas", NoiseGroup.PLACE, "city"),
    CAFE("Kafe", "Obrolan samar", NoiseGroup.PLACE, "cafe"),
    FIRE("Api unggun", "Kayu terbakar", NoiseGroup.PLACE, "fire"),
    TRAIN("Kereta", "Dari dalam gerbong", NoiseGroup.PLACE, "train"),
}

interface SoundSource {
    fun fill(buffer: ShortArray)
}

class LoopSource(private val samples: ShortArray) : SoundSource {
    private var position = 0

    override fun fill(buffer: ShortArray) {
        var done = 0
        while (done < buffer.size) {
            val count = minOf(buffer.size - done, samples.size - position)
            samples.copyInto(buffer, done, position, position + count)
            done += count
            position = (position + count) % samples.size
        }
    }
}

class NoiseGenerator(private val kind: NoiseKind, private val random: Random = Random.Default) : SoundSource {
    private var brown = 0.0
    private val pink = DoubleArray(3)

    override fun fill(buffer: ShortArray) {
        for (index in buffer.indices) {
            buffer[index] = (next().coerceIn(-1.0, 1.0) * Short.MAX_VALUE * 0.9).toInt().toShort()
        }
    }

    private fun next(): Double {
        val white = random.nextDouble() * 2 - 1
        return when (kind) {
            NoiseKind.WHITE -> white * 0.35
            NoiseKind.BROWN -> brown(white)
            else -> pink(white)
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
