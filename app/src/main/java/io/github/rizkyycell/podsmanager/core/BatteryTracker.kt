package io.github.rizkyycell.podsmanager.core

import kotlin.math.abs

class LevelFilter(private val againstTrend: Long = 20_000L) {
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
            pendingCount--
            if (pendingCount <= 0) pendingUp = null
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

class Hold(private val time: Long = 15_000L) {
    private var until: Long? = null

    fun reset() {
        until = null
    }

    fun apply(now: Long, active: Boolean, cancel: Boolean = false): Boolean {
        if (cancel) {
            until = null
            return active
        }
        if (active) {
            until = now + time
            return true
        }
        return until?.let { now < it } ?: false
    }
}

class BatteryTracker {
    private val left = LevelFilter()
    private val right = LevelFilter()
    private val case = LevelFilter(againstTrend = 10_000L)
    private val leftCased = Hold()
    private val rightCased = Hold()
    private val leftCharge = Hold()
    private val rightCharge = Hold()
    private val caseTrust = Hold()
    private val casePower = Hold()
    private var caseSeen = false
    private var caseLevel: Int? = null
    private var caseCharging = false

    fun reset() {
        left.reset()
        right.reset()
        case.reset()
        listOf(leftCased, rightCased, leftCharge, rightCharge, caseTrust, casePower).forEach { it.reset() }
        caseSeen = false
        caseLevel = null
        caseCharging = false
    }

    fun accept(now: Long, reading: PodsReading): PodsReading {
        val trusted = caseTrust.apply(now, reading.caseTrusted)
        return reading.copy(
            left = pod(now, left, leftCased, leftCharge, reading.left),
            right = pod(now, right, rightCased, rightCharge, reading.right),
            case = case(now, reading, trusted),
            caseTrusted = trusted,
        )
    }

    private fun pod(now: Long, filter: LevelFilter, cased: Hold, charge: Hold, raw: PodLevel): PodLevel {
        val inCase = cased.apply(now, raw.inCase, cancel = raw.inEar)
        val real = charge.apply(now, raw.charging, cancel = raw.inEar)
        val percent = filter.accept(now, raw.percent, rising = real || inCase)
        val guess = !real && inCase && percent != null && percent < 100
        return raw.copy(percent = percent, charging = real || guess, inCase = inCase, estimated = guess)
    }

    private fun case(now: Long, reading: PodsReading, trusted: Boolean): PodLevel {
        val raw = reading.case
        if (reading.caseTrusted) {
            if (!caseSeen) case.reset()
            caseSeen = true
            caseLevel = case.accept(now, raw.percent, raw.charging) ?: caseLevel
            caseCharging = raw.charging
            return PodLevel(caseLevel, raw.charging)
        }
        if (trusted) return PodLevel(caseLevel, caseCharging)
        if (!caseSeen) caseLevel = case.accept(now, raw.percent, raw.charging) ?: caseLevel
        return PodLevel(caseLevel, casePower.apply(now, raw.charging && raw.percent == caseLevel))
    }
}

fun mergeCase(known: PodLevel, reading: PodsReading, seenBefore: Boolean): PodLevel {
    val fresh = reading.case
    if (fresh.percent == null) return known.copy(charging = false)
    if (reading.caseTrusted) return fresh
    if (seenBefore) return known.copy(charging = fresh.charging && fresh.percent == known.percent)
    return fresh.copy(charging = false)
}

enum class BatteryTone { GOOD, WARN, LOW }

fun batteryTone(percent: Int?): BatteryTone = when {
    percent == null || percent > 20 -> BatteryTone.GOOD
    percent > 10 -> BatteryTone.WARN
    else -> BatteryTone.LOW
}
