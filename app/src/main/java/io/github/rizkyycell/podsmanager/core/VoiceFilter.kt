package io.github.rizkyycell.podsmanager.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.sin
import kotlin.math.sqrt

enum class FocusMode(val label: String) { NORMAL("Normal"), VOICE("Suara orang"), AROUND("Suara sekitar") }

class VoiceFilter(rate: Int, private val channels: Int) {
    private val window = FloatArray(SIZE) { sqrt(0.5 - 0.5 * cos(2 * PI * it / SIZE)).toFloat() }
    private val cosines = FloatArray(SIZE / 2) { cos(2 * PI * it / SIZE).toFloat() }
    private val sines = FloatArray(SIZE / 2) { sin(2 * PI * it / SIZE).toFloat() }
    private val voiceBand = FloatArray(HOP + 1) { weight(it * rate.toDouble() / SIZE, 90.0, 6_500.0, 0.08f) }
    private val speechBand = FloatArray(HOP + 1) { weight(it * rate.toDouble() / SIZE, 110.0, 4_500.0, 0.25f) }
    private val input = Array(2) { FloatArray(SIZE) }
    private val output = Array(2) { FloatArray(SIZE) }
    private val re = FloatArray(SIZE)
    private val im = FloatArray(SIZE)
    private val smooth = FloatArray(HOP + 1)
    private val noise = FloatArray(HOP + 1)
    private val gains = FloatArray(HOP + 1) { 1f }
    private var frames = 0

    fun process(block: ShortArray, mode: FocusMode, strength: Int) {
        for (channel in 0 until channels) {
            val source = input[channel]
            System.arraycopy(source, HOP, source, 0, HOP)
            for (index in 0 until HOP) source[HOP + index] = block[index * channels + channel].toFloat()
        }
        for (index in 0 until SIZE) {
            re[index] = input[0][index] * window[index]
            im[index] = if (channels > 1) input[1][index] * window[index] else 0f
        }
        transform(false)
        shape(mode, strength.coerceIn(0, 100) / 100f)
        transform(true)
        for (channel in 0 until channels) {
            val target = output[channel]
            val part = if (channel == 0) re else im
            System.arraycopy(target, HOP, target, 0, HOP)
            target.fill(0f, HOP, SIZE)
            for (index in 0 until SIZE) target[index] += part[index] * window[index]
            for (index in 0 until HOP) {
                block[index * channels + channel] = target[index].coerceIn(-32_768f, 32_767f).toInt().toShort()
            }
        }
    }

    private fun shape(mode: FocusMode, strength: Float) {
        frames++
        for (bin in 0..HOP) {
            val other = (SIZE - bin) % SIZE
            val power = (re[bin] * re[bin] + im[bin] * im[bin] + re[other] * re[other] + im[other] * im[other]) / 2f + 1f
            smooth[bin] = if (frames == 1) power else smooth[bin] * 0.7f + power * 0.3f
            noise[bin] = when {
                frames <= WARM -> smooth[bin]
                smooth[bin] < noise[bin] -> noise[bin] * 0.85f + smooth[bin] * 0.15f
                else -> noise[bin] * RISE
            }
            val speech = (1f - OVER * noise[bin] / smooth[bin]).coerceIn(0f, 1f)
            val wanted = when (mode) {
                FocusMode.NORMAL -> 1f
                FocusMode.VOICE -> speech * voiceBand[bin]
                FocusMode.AROUND -> 1f - speech * speechBand[bin]
            }
            val goal = 1f - strength * DEPTH * (1f - wanted)
            val speed = if ((goal > gains[bin]) == (mode == FocusMode.VOICE)) 0.6f else 0.3f
            gains[bin] += (goal - gains[bin]) * speed
            re[bin] *= gains[bin]
            im[bin] *= gains[bin]
            if (other != bin) {
                re[other] *= gains[bin]
                im[other] *= gains[bin]
            }
        }
    }

    private fun transform(inverse: Boolean) {
        var reverse = 0
        for (index in 1 until SIZE) {
            var bit = SIZE shr 1
            while (reverse and bit != 0) {
                reverse = reverse xor bit
                bit = bit shr 1
            }
            reverse = reverse or bit
            if (index < reverse) {
                val a = re[index]
                re[index] = re[reverse]
                re[reverse] = a
                val b = im[index]
                im[index] = im[reverse]
                im[reverse] = b
            }
        }
        var length = 2
        while (length <= SIZE) {
            val half = length / 2
            val step = SIZE / length
            var start = 0
            while (start < SIZE) {
                for (index in 0 until half) {
                    val c = cosines[index * step]
                    val s = if (inverse) sines[index * step] else -sines[index * step]
                    val high = start + index + half
                    val low = start + index
                    val x = re[high] * c - im[high] * s
                    val y = re[high] * s + im[high] * c
                    re[high] = re[low] - x
                    im[high] = im[low] - y
                    re[low] += x
                    im[low] += y
                }
                start += length
            }
            length *= 2
        }
        if (inverse) {
            for (index in 0 until SIZE) {
                re[index] /= SIZE
                im[index] /= SIZE
            }
        }
    }

    private fun weight(frequency: Double, from: Double, to: Double, outside: Float): Float = when {
        frequency < from * 0.6 || frequency > to * 1.4 -> outside
        frequency < from -> outside + (1f - outside) * ((frequency - from * 0.6) / (from * 0.4)).toFloat()
        frequency > to -> outside + (1f - outside) * (1f - ((frequency - to) / (to * 0.4)).toFloat())
        else -> 1f
    }

    companion object {
        const val HOP = 512
        private const val SIZE = 1_024
        private const val WARM = 8
        private const val OVER = 2.2f
        private const val DEPTH = 0.96f
        private const val RISE = 1.006f
    }
}

class Widener(rate: Int) {
    private val memory = FloatArray(rate * 13 / 1_000)
    private var position = 0

    fun process(block: ShortArray) {
        for (index in 0 until block.size / 2) {
            val middle = (block[index * 2] + block[index * 2 + 1]) / 2f
            val late = memory[position]
            memory[position] = middle
            position = (position + 1) % memory.size
            block[index * 2] = ((middle + late * 0.6f) * 0.8f).coerceIn(-32_768f, 32_767f).toInt().toShort()
            block[index * 2 + 1] = ((middle - late * 0.6f) * 0.8f).coerceIn(-32_768f, 32_767f).toInt().toShort()
        }
    }
}

class StereoCheck {
    private var difference = 0L
    private var total = 0L
    private var frames = 0

    fun add(block: ShortArray): Boolean? {
        for (index in 0 until block.size / 2) {
            difference += abs(block[index * 2] - block[index * 2 + 1])
            total += abs(block[index * 2].toInt()) + abs(block[index * 2 + 1].toInt())
        }
        frames += block.size / 2
        if (frames < 22_050 || total < frames * 8L) return null
        return difference > total * 0.03
    }
}

object Balance {
    private const val SILENT = -60f

    fun left(value: Int): Float = cut(value)

    fun right(value: Int): Float = cut(-value)

    private fun cut(value: Int): Float = when {
        value <= 0 -> 0f
        value >= 100 -> SILENT
        else -> 20f * log10(1f - value / 100f)
    }
}
