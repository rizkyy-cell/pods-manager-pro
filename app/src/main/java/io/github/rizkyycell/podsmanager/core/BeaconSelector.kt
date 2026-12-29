package io.github.rizkyycell.podsmanager.core

class BeaconSelector(private val minRssi: Int = -80) {
    private var address: String? = null
    private var model: Int? = null
    private var rssi = 0
    private var lockedAt = 0L
    private var seenAt = 0L

    fun reset() {
        address = null
        model = null
    }

    fun accept(now: Long, candidate: String, candidateModel: Int, candidateRssi: Int): Boolean {
        if (candidateRssi < minRssi) return false
        val current = address ?: return lock(now, candidate, candidateModel, candidateRssi)
        if (candidate == current) {
            rssi = (rssi * 3 + candidateRssi) / 4
            seenAt = now
            model = candidateModel
            return true
        }
        val silence = now - seenAt
        val sameModel = candidateModel == model
        val muchStronger = candidateRssi >= rssi + STRONGER_BY
        val replace = when {
            sameModel && silence > SAME_MODEL_STALE -> true
            silence > ANY_MODEL_STALE -> true
            muchStronger && now - lockedAt < SETTLE_TIME -> true
            else -> false
        }
        return replace && lock(now, candidate, candidateModel, candidateRssi)
    }

    private fun lock(now: Long, newAddress: String, newModel: Int, newRssi: Int): Boolean {
        address = newAddress
        model = newModel
        rssi = newRssi
        lockedAt = now
        seenAt = now
        return true
    }

    private companion object {
        const val STRONGER_BY = 12
        const val SETTLE_TIME = 10_000L
        const val SAME_MODEL_STALE = 8_000L
        const val ANY_MODEL_STALE = 60_000L
    }
}
