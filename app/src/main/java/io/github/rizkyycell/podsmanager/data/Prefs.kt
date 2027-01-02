package io.github.rizkyycell.podsmanager.data

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import io.github.rizkyycell.podsmanager.core.DeviceKind
import io.github.rizkyycell.podsmanager.core.EqCurve
import io.github.rizkyycell.podsmanager.core.LidMode
import io.github.rizkyycell.podsmanager.core.ModeState
import io.github.rizkyycell.podsmanager.core.NoiseKind
import io.github.rizkyycell.podsmanager.core.Orbit
import io.github.rizkyycell.podsmanager.core.PodLevel
import io.github.rizkyycell.podsmanager.core.PodsLook
import io.github.rizkyycell.podsmanager.core.SoundMode
import io.github.rizkyycell.podsmanager.core.SoundSetup
import io.github.rizkyycell.podsmanager.core.Spatial
import io.github.rizkyycell.podsmanager.core.VolumeCap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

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

enum class ArtColor(val label: String) {
    WHITE("Putih"),
    BLACK("Hitam"),
}

enum class PopupMotion(val label: String) {
    SLIDE("Geser"),
    BOUNCE("Pantul"),
    ZOOM("Zoom"),
    FADE("Pudar"),
}

enum class PopupSound(val label: String) {
    NONE("Mati"),
    DROP("Tetes"),
    CHIME("Denting"),
    SOFT("Lembut"),
}

enum class StatusIcon(val label: String) {
    BUDS("Earbud"),
    CASE("Case"),
    HEADSET("Headset"),
    PERCENT("Persen"),
}

enum class NoticeStyle(val label: String) {
    NORMAL("Biasa"),
    SHORT("Ringkas"),
    PICTURE("Bergambar"),
}

enum class PopupShape(val label: String, val height: Float) {
    WIDE("Lebar", 0f),
    SQUARE("Kotak", 1f),
    PORTRAIT("Potret", 1.35f),
}

enum class PopupTitle(val label: String) {
    TOP("Atas"),
    LEFT("Atas kiri"),
    BOTTOM("Bawah"),
    HIDDEN("Sembunyi"),
}

enum class Reverb(val label: String, val preset: Short) {
    OFF("Mati", 0),
    ROOM("Kamar", 1),
    LARGE("Ruang besar", 3),
    HALL("Aula", 4),
    CONCERT("Konser", 5),
}

enum class ConnectMusic(val label: String) {
    OFF("Biarkan"),
    BLOCK("Cegah"),
    PLAY("Putar"),
}

data class Settings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val monitor: Boolean = true,
    val popup: Boolean = true,
    val popupSeconds: Int = 5,
    val popupCooldown: Int = 5,
    val popupStyle: PopupStyle = PopupStyle.CARD,
    val popupPosition: PopupPosition = PopupPosition.BOTTOM,
    val popupLandscape: Boolean = false,
    val popupVibrate: Boolean = false,
    val popupRange: PopupRange = PopupRange.FAR,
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
    val balance: Int = 0,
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
    val onboarded: Boolean = false,
    val popupTheme: String = "Kaca",
    val savedThemes: String = "",
    val art: ArtColor = ArtColor.WHITE,
    val popupSpin: Boolean = false,
    val popupIntro: Boolean = true,
    val popupMotion: PopupMotion = PopupMotion.SLIDE,
    val popupSound: PopupSound = PopupSound.NONE,
    val popupText: Int = 100,
    val popupConnect: Boolean = true,
    val popupLocked: Boolean = false,
    val introVideo: Boolean = false,
    val swapSides: Boolean = false,
    val accentCustom: Int = 0,
    val statusIcon: StatusIcon = StatusIcon.BUDS,
    val noticeStyle: NoticeStyle = NoticeStyle.NORMAL,
    val connectNotice: Boolean = false,
    val notCharging: Boolean = false,
    val connectText: String = "",
    val announceContent: Boolean = false,
    val sleepNight: Boolean = true,
    val loudMinutes: Int = 60,
    val treble: Int = 0,
    val loudness: Int = 0,
    val eqName: String = "Bass",
    val myEffects: String = "",
    val buttonsOn: Boolean = false,
    val buttonMap: String = "",
    val hideRecents: Boolean = false,
    val eqBands: List<Int> = EqCurve.music[1].gains,
    val stickers: Set<String> = emptySet(),
    val language: String = "",
    val saver: Boolean = true,
    val lidMode: LidMode = LidMode.NORMAL,
    val connectMusic: ConnectMusic = ConnectMusic.OFF,
    val guardSeconds: Int = 5,
    val connectQuiet: Boolean = false,
    val kinds: String = "",
    val autoUpdate: Boolean = false,
    val popupPlace: String = "",
    val popupShape: PopupShape = PopupShape.WIDE,
    val popupTitle: PopupTitle = PopupTitle.TOP,
    val reverb: Reverb = Reverb.OFF,
    val tutorial: Boolean = false,
    val soundMode: SoundMode = SoundMode.NONE,
    val soundBackup: String = "",
    val musicProfile: String = "",
    val intro: Boolean = true,
    val glass: Boolean = true,
    val recent: String = "",
    val spatial: Spatial = Spatial.OFF,
    val orbit3: String = "",
    val orbit8: String = "",
    val orbit16: String = "",
    val trim: Int = 0,
    val volumeLimit: Int = VolumeCap.OFF,
    val equalLoud: Boolean = false,
    val look: PodsLook = PodsLook.AUTO,
)

fun Settings.orbit(kind: Spatial = spatial): Orbit = Orbit.decode(
    when (kind) {
        Spatial.EIGHT -> orbit8
        Spatial.SIXTEEN -> orbit16
        else -> orbit3
    },
    kind,
)

fun Settings.with(kind: Spatial, orbit: Orbit?): Settings {
    val text = orbit?.encode().orEmpty()
    return when (kind) {
        Spatial.EIGHT -> copy(orbit8 = text)
        Spatial.SIXTEEN -> copy(orbit16 = text)
        else -> copy(orbit3 = text)
    }
}

private fun Settings.sound() =
    SoundSetup(equalizer, eqBands, eqName, bassBoost, treble, surround, loudness, balance, reverb.name, spatial.name)

private fun Settings.modes() = ModeState(soundMode, sound(), soundBackup, musicProfile)

private fun Settings.with(state: ModeState): Settings = copy(
    soundMode = state.mode,
    soundBackup = state.backup,
    musicProfile = state.music,
    equalizer = state.current.equalizer,
    eqBands = state.current.bands,
    eqName = state.current.name,
    bassBoost = state.current.bass,
    treble = state.current.treble,
    surround = state.current.surround,
    loudness = state.current.loudness,
    balance = state.current.balance,
    reverb = Reverb.entries.firstOrNull { it.name == state.current.reverb } ?: Reverb.OFF,
    spatial = Spatial.entries.firstOrNull { it.name == state.current.spatial } ?: Spatial.OFF,
)

object Prefs {
    private const val SCHEMA = 2
    private const val OLD_COOLDOWN = 30
    private lateinit var store: SharedPreferences
    private val state = MutableStateFlow(Settings())
    val settings: StateFlow<Settings> = state.asStateFlow()

    fun init(context: Context) {
        store = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        migrate()
        load()
    }

    private fun load() {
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
            balance = store.getInt("balance", base.balance),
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
            onboarded = store.getBoolean("onboarded", base.onboarded),
            popupTheme = store.getString("popupTheme", null) ?: base.popupTheme,
            savedThemes = store.getString("savedThemes", null) ?: base.savedThemes,
            art = choice("art", base.art),
            popupSpin = store.getBoolean("popupSpin", base.popupSpin),
            popupIntro = store.getBoolean("popupIntro", base.popupIntro),
            popupMotion = choice("popupMotion", base.popupMotion),
            popupSound = choice("popupSound", base.popupSound),
            popupText = store.getInt("popupText", base.popupText),
            popupConnect = store.getBoolean("popupConnect", base.popupConnect),
            popupLocked = store.getBoolean("popupLocked", base.popupLocked),
            introVideo = store.getBoolean("introVideo", base.introVideo),
            swapSides = store.getBoolean("swapSides", base.swapSides),
            accentCustom = store.getInt("accentCustom", base.accentCustom),
            statusIcon = choice("statusIcon", base.statusIcon),
            noticeStyle = choice("noticeStyle", base.noticeStyle),
            connectNotice = store.getBoolean("connectNotice", base.connectNotice),
            notCharging = store.getBoolean("notCharging", base.notCharging),
            connectText = store.getString("connectText", null) ?: base.connectText,
            announceContent = store.getBoolean("announceContent", base.announceContent),
            sleepNight = store.getBoolean("sleepNight", base.sleepNight),
            loudMinutes = store.getInt("loudMinutes", base.loudMinutes),
            treble = store.getInt("treble", base.treble),
            loudness = store.getInt("loudness", base.loudness),
            eqName = store.getString("eqName", null) ?: base.eqName,
            myEffects = store.getString("myEffects", null) ?: base.myEffects,
            buttonsOn = store.getBoolean("buttonsOn", base.buttonsOn),
            buttonMap = store.getString("buttonMap", null) ?: base.buttonMap,
            hideRecents = store.getBoolean("hideRecents", base.hideRecents),
            eqBands = store.getString("eqBands", null)
                ?.split(",")
                ?.mapNotNull { it.toIntOrNull() }
                ?.let { EqCurve.migrate(it) }
                ?: base.eqBands,
            stickers = store.getStringSet("stickers", null)?.toSet().orEmpty(),
            language = store.getString("language", null) ?: base.language,
            saver = store.getBoolean("saver", base.saver),
            lidMode = choice("lidMode", base.lidMode),
            connectMusic = choice("connectMusic", base.connectMusic),
            guardSeconds = store.getInt("guardSeconds", base.guardSeconds),
            connectQuiet = store.getBoolean("connectQuiet", base.connectQuiet),
            kinds = store.getString("kinds", null) ?: base.kinds,
            autoUpdate = store.getBoolean("autoUpdate", base.autoUpdate),
            popupPlace = store.getString("popupPlace", null) ?: base.popupPlace,
            popupShape = choice("popupShape", base.popupShape),
            popupTitle = choice("popupTitle", base.popupTitle),
            reverb = choice("reverb", base.reverb),
            tutorial = store.getBoolean("tutorial", base.tutorial),
            soundMode = choice("soundMode", base.soundMode),
            soundBackup = store.getString("soundBackup", null) ?: base.soundBackup,
            musicProfile = store.getString("musicProfile", null) ?: base.musicProfile,
            intro = store.getBoolean("intro", base.intro),
            glass = store.getBoolean("glass", base.glass),
            recent = store.getString("recent", null) ?: base.recent,
            spatial = choice("spatial", base.spatial),
            orbit3 = store.getString("orbit3", null) ?: base.orbit3,
            orbit8 = store.getString("orbit8", null) ?: base.orbit8,
            orbit16 = store.getString("orbit16", null) ?: base.orbit16,
            trim = store.getInt("trim", base.trim),
            volumeLimit = store.getInt("volumeLimit", base.volumeLimit),
            equalLoud = store.getBoolean("equalLoud", base.equalLoud),
            look = choice("look", base.look),
        )
    }

    fun export(): JSONObject {
        val result = JSONObject()
        store.all.forEach { (key, value) ->
            val item = JSONObject()
            when (value) {
                is Boolean -> item.put("b", value)
                is Int -> item.put("i", value)
                is Long -> item.put("l", value)
                is String -> item.put("s", value)
                is Set<*> -> item.put("t", JSONArray(value.map { it.toString() }))
                else -> return@forEach
            }
            result.put(key, item)
        }
        return result
    }

    @SuppressLint("ApplySharedPref")
    fun restore(saved: JSONObject): Boolean {
        val before = export()
        fill(saved)
        if (runCatching { load() }.isSuccess) {
            update { it.copy(onboarded = true, tutorial = true, mediaVersion = it.mediaVersion + 1) }
            return true
        }
        fill(before)
        load()
        return false
    }

    @SuppressLint("ApplySharedPref")
    private fun fill(saved: JSONObject) {
        val edit = store.edit().clear().putInt("schema", SCHEMA)
        saved.keys().forEach { key ->
            val item = saved.optJSONObject(key) ?: return@forEach
            when {
                key == "schema" -> Unit
                item.has("b") -> edit.putBoolean(key, item.optBoolean("b"))
                item.has("i") -> edit.putInt(key, item.optInt("i"))
                item.has("l") -> edit.putLong(key, item.optLong("l"))
                item.has("s") -> edit.putString(key, item.optString("s"))
                item.has("t") -> item.optJSONArray("t")?.let { list ->
                    edit.putStringSet(key, (0 until list.length()).map { list.optString(it) }.toSet())
                }
            }
        }
        edit.commit()
    }

    private fun migrate() {
        if (store.getInt("schema", 1) >= SCHEMA) return
        val edit = store.edit().putInt("schema", SCHEMA)
        if (store.getInt("popupCooldown", OLD_COOLDOWN) == OLD_COOLDOWN) edit.remove("popupCooldown")
        edit.apply()
    }

    fun mode(target: SoundMode) = save(state.value.with(state.value.modes().switch(target)))

    fun toggle(target: SoundMode) = mode(if (state.value.soundMode == target) SoundMode.NONE else target)

    fun update(change: (Settings) -> Settings) {
        val before = state.value
        val changed = change(before)
        save(changed.with(before.modes().edited(changed.sound())))
    }

    private fun save(next: Settings) {
        state.value = next
        store.edit()
            .putBoolean("onboarded", next.onboarded)
            .putString("soundMode", next.soundMode.name)
            .putString("soundBackup", next.soundBackup)
            .putString("musicProfile", next.musicProfile)
            .putBoolean("intro", next.intro)
            .putBoolean("glass", next.glass)
            .putString("recent", next.recent)
            .putString("spatial", next.spatial.name)
            .putString("orbit3", next.orbit3)
            .putString("orbit8", next.orbit8)
            .putString("orbit16", next.orbit16)
            .putInt("trim", next.trim)
            .putInt("volumeLimit", next.volumeLimit)
            .putBoolean("equalLoud", next.equalLoud)
            .putString("look", next.look.name)
            .putString("eqName", next.eqName)
            .putString("language", next.language)
            .putBoolean("saver", next.saver)
            .putString("lidMode", next.lidMode.name)
            .putString("connectMusic", next.connectMusic.name)
            .putInt("guardSeconds", next.guardSeconds)
            .putBoolean("connectQuiet", next.connectQuiet)
            .putString("kinds", next.kinds)
            .putBoolean("autoUpdate", next.autoUpdate)
            .putString("popupPlace", next.popupPlace)
            .putString("popupShape", next.popupShape.name)
            .putString("popupTitle", next.popupTitle.name)
            .putString("reverb", next.reverb.name)
            .putBoolean("tutorial", next.tutorial)
            .putString("popupTheme", next.popupTheme)
            .putString("savedThemes", next.savedThemes)
            .putString("art", next.art.name)
            .putBoolean("popupSpin", next.popupSpin)
            .putBoolean("popupIntro", next.popupIntro)
            .putString("popupMotion", next.popupMotion.name)
            .putString("popupSound", next.popupSound.name)
            .putInt("popupText", next.popupText)
            .putBoolean("popupConnect", next.popupConnect)
            .putBoolean("popupLocked", next.popupLocked)
            .putBoolean("introVideo", next.introVideo)
            .putBoolean("swapSides", next.swapSides)
            .putInt("accentCustom", next.accentCustom)
            .putString("statusIcon", next.statusIcon.name)
            .putString("noticeStyle", next.noticeStyle.name)
            .putBoolean("connectNotice", next.connectNotice)
            .putBoolean("notCharging", next.notCharging)
            .putString("connectText", next.connectText)
            .putBoolean("announceContent", next.announceContent)
            .putBoolean("sleepNight", next.sleepNight)
            .putInt("loudMinutes", next.loudMinutes)
            .putInt("treble", next.treble)
            .putInt("loudness", next.loudness)
            .putString("eqName", next.eqName)
            .putString("myEffects", next.myEffects)
            .putBoolean("buttonsOn", next.buttonsOn)
            .putString("buttonMap", next.buttonMap)
            .putBoolean("hideRecents", next.hideRecents)
            .putStringSet("stickers", next.stickers)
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
            .putInt("balance", next.balance)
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
                kind = DeviceKind.entries.firstOrNull { it.name == store.getString("kind", null) } ?: DeviceKind.TWS,
            ),
        )
    }

    fun save(state: PodsState) {
        val updatedAt = state.updatedAt ?: return
        if (state.kind == DeviceKind.WIRED) return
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
            .putString("kind", state.kind.name)
            .apply()
    }

    private fun level(key: String): Int? = store.getInt(key, -1).takeIf { it in 0..100 }
}
