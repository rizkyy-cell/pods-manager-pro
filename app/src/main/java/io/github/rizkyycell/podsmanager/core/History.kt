package io.github.rizkyycell.podsmanager.core

enum class HistorySide(val label: String) { LEFT("Kiri"), RIGHT("Kanan"), CASE("Case") }

data class Sample(val time: Long, val left: Int?, val right: Int?, val case: Int?) {
    val lowest: Int? get() = listOfNotNull(left, right).minOrNull()

    fun of(side: HistorySide?): Int? = when (side) {
        null -> lowest
        HistorySide.LEFT -> left
        HistorySide.RIGHT -> right
        HistorySide.CASE -> case
    }
}

object HistoryMath {
    private const val MAX_GAP = 60 * 60_000L
    private const val MIN_DROP = 20
    private const val RECHARGE = 20
    private const val MIN_TIME = 30 * 60_000L

    fun buckets(samples: List<Sample>, now: Long, span: Long, count: Int, side: HistorySide? = null): List<Int?> {
        val result = arrayOfNulls<Int>(count)
        val start = now - span
        val width = span / count
        samples.forEach { sample ->
            val value = sample.of(side) ?: return@forEach
            if (sample.time < start || sample.time > now) return@forEach
            val index = ((sample.time - start) / width).toInt().coerceAtMost(count - 1)
            result[index] = minOf(result[index] ?: value, value)
        }
        return result.toList()
    }

    fun minutesLeft(samples: List<Sample>, current: Int?, side: HistorySide? = null): Int? {
        if (current == null) return null
        var drop = 0
        var time = 0L
        var start = 0
        var startTime = 0L
        var low = 0
        var lowTime = 0L
        var lastTime = 0L
        var open = false
        fun close() {
            if (open && start > low) {
                drop += start - low
                time += lowTime - startTime
            }
        }
        samples.forEach { sample ->
            val value = sample.of(side) ?: return@forEach
            if (!open || sample.time - lastTime > MAX_GAP || value - low >= RECHARGE) {
                close()
                open = true
                start = value
                startTime = sample.time
                low = value
                lowTime = sample.time
            } else if (value < low) {
                low = value
                lowTime = sample.time
            }
            lastTime = sample.time
        }
        close()
        if (drop < MIN_DROP || time < MIN_TIME) return null
        return (current.toLong() * time / drop / 60_000L).toInt()
    }
}

class FullChargeGate {
    private val charging = HashSet<String>()

    fun reset() = charging.clear()

    fun check(name: String, level: PodLevel): Boolean {
        val percent = level.percent ?: return false
        if (percent < 100) {
            if (level.charging) charging.add(name)
            return false
        }
        return charging.remove(name)
    }
}
