package io.github.rizkyycell.podsmanager.data

import io.github.rizkyycell.podsmanager.core.DeviceKind
import io.github.rizkyycell.podsmanager.core.PodLevel
import io.github.rizkyycell.podsmanager.core.PodsReading
import io.github.rizkyycell.podsmanager.core.mergeCase
import io.github.rizkyycell.podsmanager.core.tr
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class PodsState(
    val connected: Boolean = false,
    val deviceName: String? = null,
    val deviceAddress: String? = null,
    val model: Int? = null,
    val left: PodLevel = PodLevel(),
    val right: PodLevel = PodLevel(),
    val case: PodLevel = PodLevel(),
    val single: Int? = null,
    val updatedAt: Long? = null,
    val caseSeenAt: Long? = null,
    val earSeen: Boolean = false,
    val rssi: Int? = null,
    val custom: String = "",
    val kind: DeviceKind = DeviceKind.TWS,
) {
    val hasPods: Boolean get() = left.percent != null || right.percent != null
    val hasData: Boolean get() = hasPods || single != null
    val wired: Boolean get() = kind == DeviceKind.WIRED
    val ready: Boolean get() = hasData || wired
    val solo: PodLevel? get() = when {
        kind == DeviceKind.TWS && (hasPods || single == null) -> null
        else -> PodLevel(single ?: left.percent ?: right.percent, left.charging || right.charging)
    }
    val headline: Int? get() = listOfNotNull(left.percent, right.percent).minOrNull() ?: single

    fun caseAge(now: Long): Long? = caseSeenAt?.let { now - it }?.takeIf { it > CASE_FRESH }

    val shownName: String? get() = deviceName?.let { if (wired) tr(it) else custom.ifBlank { it } }

    fun summary(): String = when {
        wired -> tr("Tidak punya baterai")
        solo?.percent != null -> tr("Baterai {0}%", solo?.percent) + if (solo?.charging == true) " ⚡" else ""
        hasPods -> listOf("Kiri" to left, "Kanan" to right, "Case" to case)
            .filter { it.second.percent != null }
            .joinToString(" · ") { (name, level) -> "${tr(name)} ${level.percent}%" + if (level.charging) " ⚡" else "" }
        else -> tr("Belum ada data baterai")
    }

    private companion object {
        const val CASE_FRESH = 60_000L
    }
}

object PodsRepository {
    private const val LOG_SIZE = 150
    private val current = MutableStateFlow(PodsState())
    private val lines = MutableStateFlow<List<String>>(emptyList())
    val state: StateFlow<PodsState> = current.asStateFlow()
    val log: StateFlow<List<String>> = lines.asStateFlow()
    val uiVisible = MutableStateFlow(false)

    fun connected(address: String, name: String, kind: DeviceKind) = current.update {
        if (it.deviceAddress == address) it.copy(connected = true, deviceName = name, kind = kind)
        else PodsState(connected = true, deviceName = name, deviceAddress = address, custom = it.custom, kind = kind)
    }

    fun kind(value: DeviceKind) = current.update { it.copy(kind = value) }

    fun silent() = current.update { it.copy(rssi = null) }

    fun rename(name: String) = current.update { it.copy(custom = name) }

    fun disconnected() = current.update { it.copy(connected = false, rssi = null) }

    fun reading(value: PodsReading, rssi: Int? = null) = current.update {
        val now = System.currentTimeMillis()
        it.copy(
            model = value.model ?: it.model,
            left = value.left,
            right = value.right,
            case = mergeCase(it.case, value, it.caseSeenAt != null),
            updatedAt = now,
            caseSeenAt = if (value.caseTrusted && value.case.percent != null) now else it.caseSeenAt,
            earSeen = it.earSeen || value.left.inEar || value.right.inEar,
            rssi = smooth(it.rssi, rssi),
        )
    }

    fun signal(rssi: Int) = current.update { it.copy(rssi = smooth(it.rssi, rssi)) }

    private fun smooth(old: Int?, new: Int?): Int? = when {
        new == null -> old
        old == null -> new
        else -> (old * 3 + new) / 4
    }

    fun restore(state: PodsState) {
        current.value = state.copy(connected = false, custom = current.value.custom)
    }

    fun single(percent: Int) = current.update {
        it.copy(single = percent, updatedAt = if (it.hasPods) it.updatedAt else System.currentTimeMillis())
    }

    fun clearLog() {
        lines.value = emptyList()
    }

    fun log(message: String) {
        val time = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        lines.update { (listOf("$time $message") + it).take(LOG_SIZE) }
    }
}
