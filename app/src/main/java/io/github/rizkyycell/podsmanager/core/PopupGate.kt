package io.github.rizkyycell.podsmanager.core

class LidWatcher {
    private var candidate: Boolean? = null
    private var count = 0
    var open: Boolean? = null
        private set

    fun reset() {
        open = null
        candidate = null
        count = 0
    }

    fun accept(value: Boolean?): Boolean {
        if (value == null) return false
        if (value == open) {
            candidate = null
            count = 0
            return false
        }
        if (value != candidate) {
            candidate = value
            count = 0
        }
        count++
        if (count < CONFIRM) return false
        val known = open != null
        open = value
        candidate = null
        count = 0
        return known
    }

    private companion object {
        const val CONFIRM = 2
    }
}

class PopupGate(var cooldown: Long = 5_000L) {
    private val lid = LidWatcher()
    private var armed = false
    private var lastShown: Long? = null
    private var disconnectedAt: Long? = null
    private var connectedAt: Long? = null
    private var lastBeacon: Long? = null
    private var waiting = false
    private var everConnected = false
    val lidOpen: Boolean? get() = lid.open

    fun onConnected(now: Long, show: Boolean = true) {
        val gap = disconnectedAt?.let { now - it }
        val fresh = !everConnected || (gap != null && gap >= STABLE_GAP)
        if (show && fresh) armed = true
        waiting = !show && fresh && everConnected
        connectedAt = now
        everConnected = true
        disconnectedAt = null
        lastBeacon = null
        lid.reset()
    }

    fun onDisconnected(now: Long) {
        if (disconnectedAt == null) disconnectedAt = now
        armed = false
        waiting = false
        lastBeacon = null
        lid.reset()
    }

    fun resume() {
        lastBeacon = null
    }

    fun onBeacon(now: Long, open: Boolean?, inCase: Boolean, presence: Boolean): Boolean {
        val silence = lastBeacon?.let { now - it }
        lastBeacon = now
        val changed = !presence && lid.accept(open)
        if (changed && lid.open == true) armed = true
        if (presence && inCase && silence != null && silence >= SILENCE) armed = true
        if (waiting) {
            val age = now - (connectedAt ?: now)
            if (age > OPEN_WINDOW) {
                waiting = false
            } else if (inCase && (presence || lid.open == true)) {
                waiting = false
                armed = true
            }
        }
        return changed
    }

    fun tryShow(now: Long, visible: Boolean = false): Boolean {
        if (!armed) return false
        armed = false
        val last = lastShown
        if (!visible && last != null && now - last < cooldown) return false
        lastShown = now
        return true
    }

    private companion object {
        const val STABLE_GAP = 2_000L
        const val SILENCE = 8_000L
        const val OPEN_WINDOW = 10_000L
    }
}
