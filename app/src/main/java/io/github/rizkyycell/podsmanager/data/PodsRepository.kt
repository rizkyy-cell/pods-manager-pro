package io.github.rizkyycell.podsmanager.data

import io.github.rizkyycell.podsmanager.core.PodLevel
import io.github.rizkyycell.podsmanager.core.PodsReading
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
) {
    val hasPods: Boolean get() = left.percent != null || right.percent != null
    val hasData: Boolean get() = hasPods || single != null
    val headline: Int? get() = listOfNotNull(left.percent, right.percent).minOrNull() ?: single
}

object PodsRepository {
    private const val LOG_SIZE = 40
    private val current = MutableStateFlow(PodsState())
    private val lines = MutableStateFlow<List<String>>(emptyList())
    val state: StateFlow<PodsState> = current.asStateFlow()
    val log: StateFlow<List<String>> = lines.asStateFlow()
    val uiVisible = MutableStateFlow(false)

    fun connected(address: String, name: String) = current.update {
        if (it.deviceAddress == address) it.copy(connected = true, deviceName = name)
        else PodsState(connected = true, deviceName = name, deviceAddress = address)
    }

    fun disconnected() = current.update { it.copy(connected = false) }

    fun reading(value: PodsReading) = current.update {
        it.copy(
            model = value.model,
            left = value.left,
            right = value.right,
            case = if (value.case.percent == null) it.case.copy(charging = false) else value.case,
            updatedAt = System.currentTimeMillis(),
        )
    }

    fun single(percent: Int) = current.update {
        it.copy(single = percent, updatedAt = if (it.hasPods) it.updatedAt else System.currentTimeMillis())
    }

    fun log(message: String) {
        val time = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        lines.update { (listOf("$time $message") + it).take(LOG_SIZE) }
    }
}
