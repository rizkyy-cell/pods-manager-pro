package io.github.rizkyycell.podsmanager.core

import kotlin.math.abs

class LevelFilter(private val againstTrend: Long = 60_000L) {
    private var value: Int? = null
    private var pendingUp: Boolean? = null
    private var pendingSince = 0L
    private var pendingCount = 0
    private var lastAt = 0L

    fun reset() {
        value = null
        pendingUp = null
    }

    fun accept(now: Long, raw: Int?, rising: Boolean): Int? {
        if (raw == null) {
            if (value != null && now - lastAt > UNKNOWN_HOLD) reset()
            return value
        }
        val current = value
        val gap = now - lastAt
        lastAt = now
        if (current == null || gap > STALE) return set(raw)
        if (raw == current) {
            pendingUp = null
            return current
        }
        val up = raw > current
        val natural = up == rising
        if (natural && abs(raw - current) <= STEP) return set(raw)
        if (pendingUp != up) {
            pendingUp = up
            pendingSince = now
            pendingCount = 0
        }
        pendingCount++
        val wait = if (natural) WITH_TREND else againstTrend
        return if (pendingCount >= MIN_COUNT && now - pendingSince >= wait) set(raw) else current
    }

    private fun set(raw: Int): Int {
        value = raw
        pendingUp = null
        return raw
    }

    private companion object {
        const val STEP = 10
        const val MIN_COUNT = 3
        const val WITH_TREND = 10_000L
        const val UNKNOWN_HOLD = 30_000L
        const val STALE = 5 * 60_000L
    }
}

class BatteryTracker {
    private val left = LevelFilter()
    private val right = LevelFilter()
    private val case = LevelFilter(againstTrend = 10_000L)
    private var caseSeen = false
    private var caseLevel: Int? = null

    fun reset() {
        left.reset()
        right.reset()
        case.reset()
        caseSeen = false
        caseLevel = null
    }

    fun accept(now: Long, reading: PodsReading): PodsReading = reading.copy(
        left = pod(now, left, reading.left),
        right = pod(now, right, reading.right),
        case = case(now, reading),
    )

    private fun pod(now: Long, filter: LevelFilter, raw: PodLevel): PodLevel {
        val percent = filter.accept(now, raw.percent, rising = raw.charging || raw.inCase)
        val guess = !raw.charging && raw.inCase && percent != null && percent < 100
        return raw.copy(percent = percent, charging = raw.charging || guess, estimated = guess)
    }

    private fun case(now: Long, reading: PodsReading): PodLevel {
        val raw = reading.case
        if (reading.caseTrusted) {
            if (!caseSeen) case.reset()
            caseSeen = true
            caseLevel = case.accept(now, raw.percent, raw.charging) ?: caseLevel
            return PodLevel(caseLevel, raw.charging)
        }
        if (!caseSeen) caseLevel = case.accept(now, raw.percent, raw.charging) ?: caseLevel
        return PodLevel(caseLevel)
    }
}
