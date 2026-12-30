package io.github.rizkyycell.podsmanager.core

import kotlin.math.abs

class Stillness(private val threshold: Float = 0.35f) {
    private var last: FloatArray? = null
    private var movedAt: Long? = null
    private var seenAt = 0L

    fun reset() {
        last = null
        movedAt = null
    }

    fun sample(now: Long, x: Float, y: Float, z: Float) {
        val previous = last
        val moved = previous == null ||
            abs(previous[0] - x) + abs(previous[1] - y) + abs(previous[2] - z) > threshold
        if (moved || now - seenAt > STALE) {
            movedAt = now
            last = floatArrayOf(x, y, z)
        }
        seenAt = now
    }

    fun asleep(now: Long, needed: Long): Boolean {
        val since = movedAt ?: return false
        return now - seenAt < STALE && now - since >= needed
    }

    private companion object {
        const val STALE = 2 * 60_000L
    }
}

fun isNight(hour: Int): Boolean = hour >= 21 || hour < 8
