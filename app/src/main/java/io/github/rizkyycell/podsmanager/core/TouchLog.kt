package io.github.rizkyycell.podsmanager.core

enum class Gesture(val label: String) {
    ONE("Ketuk 1x"),
    TWO("Ketuk 2x"),
    THREE("Ketuk 3x"),
    HOLD("Tekan lama"),
    UP("Geser ke atas"),
    DOWN("Geser ke bawah"),
}

data class Touch(val id: Int, val label: String, val time: Long, val from: Int? = null, val to: Int? = null)

object TouchLog {
    private const val MERGE = 1_200L
    private const val LIMIT = 8

    fun press(log: List<Touch>, button: PodButton, now: Long): List<Touch> = push(log, Touch(next(log), button.label, now))

    fun volume(log: List<Touch>, from: Int, to: Int, now: Long): List<Touch> {
        if (from == to) return log
        val label = if (to > from) ButtonAction.VOLUME_UP.label else ButtonAction.VOLUME_DOWN.label
        val last = log.firstOrNull()
        if (last?.to != null && last.label == label && now - last.time <= MERGE) {
            return listOf(last.copy(time = now, to = to)) + log.drop(1)
        }
        return push(log, Touch(next(log), label, now, from, to))
    }

    fun following(done: Set<Gesture>, current: Gesture): Gesture? {
        val all = Gesture.entries
        return (all.drop(current.ordinal + 1) + all.take(current.ordinal)).firstOrNull { it !in done }
    }

    private fun next(log: List<Touch>) = (log.firstOrNull()?.id ?: 0) + 1

    private fun push(log: List<Touch>, touch: Touch) = (listOf(touch) + log).take(LIMIT)
}
