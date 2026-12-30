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
    private const val MAX_GAP = 30 * 60_000L
    private const val MIN_DROP = 10
    private const val MIN_TIME = 10 * 60_000L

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
        samples.zipWithNext { before, after ->
            val from = before.of(side)
            val to = after.of(side)
            val gap = after.time - before.time
            if (from != null && to != null && to <= from && gap in 1..MAX_GAP) {
                drop += from - to
                time += gap
            }
        }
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
