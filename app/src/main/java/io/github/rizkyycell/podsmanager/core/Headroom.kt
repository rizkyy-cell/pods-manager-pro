package io.github.rizkyycell.podsmanager.core

object Headroom {
    fun decibels(gains: List<Int>, bass: Int): Float =
        (gains.maxOrNull() ?: 0).coerceAtLeast(0) * 0.5f + bass.coerceIn(0, 100) / 100f * 3f
}
