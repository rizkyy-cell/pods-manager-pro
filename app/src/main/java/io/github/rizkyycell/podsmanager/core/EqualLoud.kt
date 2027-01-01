package io.github.rizkyycell.podsmanager.core

import kotlin.math.roundToInt

object EqualLoud {
    private const val FULL = 60
    private val shape = listOf(7, 6, 4, 2, 0, 0, 0, 1, 3, 4)

    fun add(bands: List<Int>, volume: Int): List<Int> {
        val part = ((FULL - volume.coerceIn(0, 100)) / FULL.toFloat()).coerceIn(0f, 1f)
        return bands.mapIndexed { index, gain ->
            (gain + shape[index] * part).roundToInt().coerceIn(-EqCurve.MAX_GAIN, EqCurve.MAX_GAIN)
        }
    }
}

object VolumeCap {
    const val OFF = 100

    fun index(top: Int, percent: Int): Int = (top * percent / 100).coerceIn(1, top.coerceAtLeast(1))

    fun lowered(now: Int, top: Int, percent: Int): Int? =
        if (percent >= OFF) null else index(top, percent).takeIf { now > it }
}
