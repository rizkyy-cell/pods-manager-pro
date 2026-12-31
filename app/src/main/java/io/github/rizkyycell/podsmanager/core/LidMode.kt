package io.github.rizkyycell.podsmanager.core

enum class LidMode(val label: String) {
    NORMAL("Bawaan"),
    INVERTED("Dibalik"),
    PRESENCE("Dari sinyal"),
}

data class LidSample(val time: Long, val value: Int)

object LidCalibration {
    private const val BIT = 0x08
    private const val QUIET = 4_000L

    fun open(raw: Int?, mode: LidMode): Boolean? {
        if (raw == null || mode == LidMode.PRESENCE) return null
        val set = raw and BIT != 0
        return if (mode == LidMode.INVERTED) set else !set
    }

    fun decide(opened: List<LidSample>, closed: List<LidSample>, end: Long): LidMode? {
        if (opened.isEmpty()) return null
        val first = major(opened.takeLast(maxOf(2, opened.size / 2)))
        val tail = closed.takeLast(maxOf(2, closed.size / 3))
        if (tail.isNotEmpty()) {
            val second = major(tail)
            if (first != second) return if (first) LidMode.INVERTED else LidMode.NORMAL
        }
        val last = closed.lastOrNull()?.time
        return if (last == null || end - last >= QUIET) LidMode.PRESENCE else null
    }

    private fun major(samples: List<LidSample>): Boolean = samples.count { it.value and BIT != 0 } * 2 > samples.size
}
