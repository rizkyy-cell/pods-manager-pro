package io.github.rizkyycell.podsmanager.core

enum class WearChange { NONE, REMOVED, RETURNED }

class WearTracker {
    private var usesEar: Boolean? = null
    private var stable: Int? = null
    private var candidate: Int? = null

    fun reset() {
        usesEar = null
        stable = null
        candidate = null
    }

    fun update(left: PodLevel, right: PodLevel, earSeen: Boolean, confirmed: Boolean = false): WearChange {
        val pods = listOf(left, right)
        val worn = if (earSeen) pods.count { it.inEar } else pods.count { !it.inCase }
        if (usesEar != earSeen) {
            reset()
            usesEar = earSeen
        }
        val before = stable
        if (before == null) {
            stable = worn
            return WearChange.NONE
        }
        if (worn == before) {
            candidate = null
            return WearChange.NONE
        }
        if (candidate != worn && !confirmed) {
            candidate = worn
            return WearChange.NONE
        }
        stable = worn
        candidate = null
        return if (worn < before) WearChange.REMOVED else WearChange.RETURNED
    }
}

class LowBatteryGate {
    private val warned = HashSet<String>()

    fun reset() = warned.clear()

    fun check(name: String, level: PodLevel, threshold: Int): Boolean {
        val percent = level.percent ?: return false
        if (level.charging || percent > threshold + REARM) {
            warned.remove(name)
            return false
        }
        return percent <= threshold && warned.add(name)
    }

    private companion object {
        const val REARM = 10
    }
}
