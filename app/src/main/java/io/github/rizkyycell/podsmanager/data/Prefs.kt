package io.github.rizkyycell.podsmanager.data

import android.content.Context
import android.content.SharedPreferences
import io.github.rizkyycell.podsmanager.core.EqPreset
import io.github.rizkyycell.podsmanager.core.NoiseKind
import io.github.rizkyycell.podsmanager.core.PodLevel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode(val label: String) {
    SYSTEM("Sistem"),
    DARK("Gelap"),
    LIGHT("Terang"),
}

enum class PopupStyle(val label: String) {
    CARD("Kartu"),
    COMPACT("Ringkas"),
}

enum class PopupPosition(val label: String) {
    TOP("Atas"),
    CENTER("Tengah"),
    BOTTOM("Bawah"),
}

enum class PopupBackground(val label: String) {
    GLASS("Kaca"),
    COLOR("Warna"),
    IMAGE("Foto/GIF"),
    VIDEO("Video"),
}

enum class PopupRange(val label: String, val minRssi: Int) {
    FAR("Jauh", -100),
    NORMAL("Sedang", -72),
    CLOSE("Dekat", -55),
}

enum class Accent(val label: String, val dark: Long, val light: Long) {
    MINT("Mint", 0xFF8FCBA6, 0xFF2F7D4F),
    BLUE("Biru", 0xFF9DB8E0, 0xFF2F5D9B),
    SAND("Pasir", 0xFFD9C49A, 0xFF7A6030),
    ROSE("Mawar", 0xFFE0A9B4, 0xFF9B3F55),
}

data class Settings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val monitor: Boolean = true,
    val popup: Boolean = true,
    val popupSeconds: Int = 5,
    val popupCooldown: Int = 30,
    val popupStyle: PopupStyle = PopupStyle.CARD,
    val popupPosition: PopupPosition = PopupPosition.BOTTOM,
    val popupLandscape: Boolean = false,
    val popupVibrate: Boolean = false,
    val popupRange: PopupRange = PopupRange.FAR,
    val statusPercent: Boolean = false,
    val fullAlert: Boolean = false,
    val noiseKind: NoiseKind = NoiseKind.BROWN,
    val noiseVolume: Int = 40,
    val noiseMix: Boolean = false,
    val sleepPause: Boolean = false,
    val sleepMinutes: Int = 20,
    val connectVolume: Int = 0,
    val connectApp: String? = null,
    val loudAlert: Boolean = false,
    val bassBoost: Int = 0,
    val surround: Int = 0,
    val accent: Accent = Accent.MINT,
    val customName: String = "",
    val announceApps: Boolean = false,
    val announceCalls: Boolean = false,
    val announceScreenOff: Boolean = true,
    val announcePackages: Set<String> = emptySet(),
    val popupBackground: PopupBackground = PopupBackground.GLASS,
    val popupColorStart: Int = 0xFF1C1C20.toInt(),
    val popupColorEnd: Int = 0xFF1C1C20.toInt(),
    val popupDim: Int = 40,
    val popupBlur: Int = 0,
    val podsPhoto: Boolean = false,
    val mediaVersion: Int = 0,
    val deviceAddress: String? = null,
    val autoPause: Boolean = true,
    val autoResume: Boolean = true,
    val lowBattery: Boolean = true,
    val lowBatteryLevel: Int = 20,
    val announceConnect: Boolean = false,
    val announceLow: Boolean = false,
    val savePlace: Boolean = false,
    val directLink: Boolean = false,
    val equalizer: Boolean = false,
    val eqPreset: EqPreset = EqPreset.BASS,
    val eqBands: List<Int> = EqPreset.FLAT.gains,
)

object Prefs {
    private lateinit var store: SharedPreferences
    private val state = MutableStateFlow(Settings())
    val settings: StateFlow<Settings> = state.asStateFlow()

    fun init(context: Context) {
        store = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        val base = Settings()
        state.value = Settings(
            theme = choice("theme", base.theme),
            monitor = store.getBoolean("monitor", base.monitor),
            popup = store.getBoolean("popup", base.popup),
            popupSeconds = store.getInt("popupSeconds", base.popupSeconds),
            popupCooldown = store.getInt("popupCooldown", base.popupCooldown),
            popupStyle = choice("popupStyle", base.popupStyle),
            popupPosition = choice("popupPosition", base.popupPosition),
            popupLandscape = store.getBoolean("popupLandscape", base.popupLandscape),
            popupVibrate = store.getBoolean("popupVibrate", base.popupVibrate),
            popupRange = choice("popupRange", base.popupRange),
            statusPercent = store.getBoolean("statusPercent", base.statusPercent),
            fullAlert = store.getBoolean("fullAlert", base.fullAlert),
            noiseKind = choice("noiseKind", base.noiseKind),
            noiseVolume = store.getInt("noiseVolume", base.noiseVolume),
            noiseMix = store.getBoolean("noiseMix", base.noiseMix),
            sleepPause = store.getBoolean("sleepPause", base.sleepPause),
            sleepMinutes = store.getInt("sleepMinutes", base.sleepMinutes),
            connectVolume = store.getInt("connectVolume", base.connectVolume),
            connectApp = store.getString("connectApp", null),
            loudAlert = store.getBoolean("loudAlert", base.loudAlert),
            bassBoost = store.getInt("bassBoost", base.bassBoost),
            surround = store.getInt("surround", base.surround),
            accent = choice("accent", base.accent),
            customName = store.getString("customName", null).orEmpty(),
            announceApps = store.getBoolean("announceApps", base.announceApps),
            announceCalls = store.getBoolean("announceCalls", base.announceCalls),
            announceScreenOff = store.getBoolean("announceScreenOff", base.announceScreenOff),
            announcePackages = store.getStringSet("announcePackages", null)?.toSet().orEmpty(),
            popupBackground = choice("popupBackground", base.popupBackground),
            popupColorStart = store.getInt("popupColorStart", base.popupColorStart),
            popupColorEnd = store.getInt("popupColorEnd", base.popupColorEnd),
            popupDim = store.getInt("popupDim", base.popupDim),
            popupBlur = store.getInt("popupBlur", base.popupBlur),
            podsPhoto = store.getBoolean("podsPhoto", base.podsPhoto),
            mediaVersion = store.getInt("mediaVersion", base.mediaVersion),
            deviceAddress = store.getString("deviceAddress", null),
            autoPause = store.getBoolean("autoPause", base.autoPause),
            autoResume = store.getBoolean("autoResume", base.autoResume),
            lowBattery = store.getBoolean("lowBattery", base.lowBattery),
            lowBatteryLevel = store.getInt("lowBatteryLevel", base.lowBatteryLevel),
            announceConnect = store.getBoolean("announceConnect", base.announceConnect),
            announceLow = store.getBoolean("announceLow", base.announceLow),
            savePlace = store.getBoolean("savePlace", base.savePlace),
            directLink = store.getBoolean("directLink", base.directLink),
            equalizer = store.getBoolean("equalizer", base.equalizer),
            eqPreset = choice("eqPreset", base.eqPreset),
            eqBands = store.getString("eqBands", null)
                ?.split(",")
                ?.mapNotNull { it.toIntOrNull() }
                ?.takeIf { it.size == base.eqBands.size }
                ?: base.eqBands,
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
            .putString("popupStyle", next.popupStyle.name)
            .putString("popupPosition", next.popupPosition.name)
            .putBoolean("popupLandscape", next.popupLandscape)
            .putBoolean("popupVibrate", next.popupVibrate)
            .putString("popupRange", next.popupRange.name)
            .putBoolean("statusPercent", next.statusPercent)
            .putBoolean("fullAlert", next.fullAlert)
            .putString("noiseKind", next.noiseKind.name)
            .putInt("noiseVolume", next.noiseVolume)
            .putBoolean("noiseMix", next.noiseMix)
            .putBoolean("sleepPause", next.sleepPause)
            .putInt("sleepMinutes", next.sleepMinutes)
            .putInt("connectVolume", next.connectVolume)
            .putString("connectApp", next.connectApp)
            .putBoolean("loudAlert", next.loudAlert)
            .putInt("bassBoost", next.bassBoost)
            .putInt("surround", next.surround)
            .putString("accent", next.accent.name)
            .putString("customName", next.customName)
            .putBoolean("announceApps", next.announceApps)
            .putBoolean("announceCalls", next.announceCalls)
            .putBoolean("announceScreenOff", next.announceScreenOff)
            .putStringSet("announcePackages", next.announcePackages)
            .putString("popupBackground", next.popupBackground.name)
            .putInt("popupColorStart", next.popupColorStart)
            .putInt("popupColorEnd", next.popupColorEnd)
            .putInt("popupDim", next.popupDim)
            .putInt("popupBlur", next.popupBlur)
            .putBoolean("podsPhoto", next.podsPhoto)
            .putInt("mediaVersion", next.mediaVersion)
            .putString("deviceAddress", next.deviceAddress)
            .putBoolean("autoPause", next.autoPause)
            .putBoolean("autoResume", next.autoResume)
            .putBoolean("lowBattery", next.lowBattery)
            .putInt("lowBatteryLevel", next.lowBatteryLevel)
            .putBoolean("announceConnect", next.announceConnect)
            .putBoolean("announceLow", next.announceLow)
            .putBoolean("savePlace", next.savePlace)
            .putBoolean("directLink", next.directLink)
            .putBoolean("equalizer", next.equalizer)
            .putString("eqPreset", next.eqPreset.name)
            .putString("eqBands", next.eqBands.joinToString(","))
            .apply()
    }

    private inline fun <reified T : Enum<T>> choice(key: String, fallback: T): T {
        val saved = store.getString(key, null)
        return enumValues<T>().firstOrNull { it.name == saved } ?: fallback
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
