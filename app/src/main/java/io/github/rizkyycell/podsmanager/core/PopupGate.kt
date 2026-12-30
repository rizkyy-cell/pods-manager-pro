package io.github.rizkyycell.podsmanager.core

class PopupGate(var cooldown: Long = 30_000L) {
    private var armed = false
    private var lastShown: Long? = null
    private var disconnectedAt: Long? = null
    private var closedAt: Long? = null
    private var everConnected = false

    fun onConnected(now: Long, show: Boolean = true) {
        val gap = disconnectedAt?.let { now - it }
        if (show && (!everConnected || (gap != null && gap >= STABLE_GAP))) armed = true
        everConnected = true
        disconnectedAt = null
        closedAt = null
    }

    fun onDisconnected(now: Long) {
        if (disconnectedAt == null) disconnectedAt = now
        armed = false
    }

    fun onLid(now: Long, open: Boolean?) {
        when (open) {
            false -> if (closedAt == null) closedAt = now
            true -> {
                val closed = closedAt
                if (closed != null && now - closed >= STABLE_GAP) armed = true
                closedAt = null
            }
            null -> Unit
        }
    }

    fun tryShow(now: Long): Boolean {
        if (!armed) return false
        armed = false
        val last = lastShown
        if (last != null && now - last < cooldown) return false
        lastShown = now
        return true
    }

    private companion object {
        const val STABLE_GAP = 3_000L
    }
}
