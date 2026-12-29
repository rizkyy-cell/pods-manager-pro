package io.github.rizkyycell.podsmanager.data

import android.content.Context
import android.content.SharedPreferences
import io.github.rizkyycell.podsmanager.core.PodLevel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode(val label: String) {
    SYSTEM("Sistem"),
    DARK("Gelap"),
    LIGHT("Terang"),
}

data class Settings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val monitor: Boolean = true,
    val popup: Boolean = true,
    val popupSeconds: Int = 5,
    val popupCooldown: Int = 30,
    val deviceAddress: String? = null,
)

object Prefs {
    private lateinit var store: SharedPreferences
    private val state = MutableStateFlow(Settings())
    val settings: StateFlow<Settings> = state.asStateFlow()

    fun init(context: Context) {
        store = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        state.value = Settings(
            theme = ThemeMode.entries.firstOrNull { it.name == store.getString("theme", null) } ?: ThemeMode.SYSTEM,
            monitor = store.getBoolean("monitor", true),
            popup = store.getBoolean("popup", true),
            popupSeconds = store.getInt("popupSeconds", 5),
            popupCooldown = store.getInt("popupCooldown", 30),
            deviceAddress = store.getString("deviceAddress", null),
        )
    }

    fun update(change: (Settings) -> Settings) {
        val next = change(state.value)
        state.value = next
        store.edit()
            .putString("theme", next.theme.name)
            .putBoolean("monitor", next.monitor)
            .putBoolean("popup", next.popup)
            .putInt("popupSeconds", next.popupSeconds)
            .putInt("popupCooldown", next.popupCooldown)
            .putString("deviceAddress", next.deviceAddress)
            .apply()
    }
}

object Snapshot {
    private lateinit var store: SharedPreferences

    fun init(context: Context) {
        store = context.getSharedPreferences("snapshot", Context.MODE_PRIVATE)
        val updatedAt = store.getLong("updatedAt", 0L)
        if (updatedAt == 0L) return
        PodsRepository.restore(
            PodsState(
                deviceName = store.getString("name", null),
                deviceAddress = store.getString("address", null),
                left = PodLevel(level("left")),
                right = PodLevel(level("right")),
                case = PodLevel(level("case")),
                single = level("single"),
                updatedAt = updatedAt,
                caseSeenAt = store.getLong("caseSeenAt", 0L).takeIf { it > 0L },
                earSeen = store.getBoolean("earSeen", false),
            ),
        )
    }

    fun save(state: PodsState) {
        val updatedAt = state.updatedAt ?: return
        store.edit()
            .putString("name", state.deviceName)
            .putString("address", state.deviceAddress)
            .putInt("left", state.left.percent ?: -1)
            .putInt("right", state.right.percent ?: -1)
            .putInt("case", state.case.percent ?: -1)
            .putInt("single", state.single ?: -1)
            .putLong("updatedAt", updatedAt)
            .putLong("caseSeenAt", state.caseSeenAt ?: 0L)
            .putBoolean("earSeen", state.earSeen)
            .apply()
    }

    private fun level(key: String): Int? = store.getInt(key, -1).takeIf { it in 0..100 }
}
