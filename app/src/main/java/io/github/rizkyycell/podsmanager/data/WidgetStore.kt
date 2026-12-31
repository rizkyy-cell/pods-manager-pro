package io.github.rizkyycell.podsmanager.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

enum class WidgetStyle(val label: String) {
    RINGS("Cincin"),
    BARS("Bar"),
    PICTURE("Gambar"),
    LIST("Daftar"),
    STRIP("Strip"),
    MINIMAL("Minimal"),
    MUSIC("Musik"),
    VINYL("Vinyl"),
    ;

    val music: Boolean get() = this == MUSIC || this == VINYL
}

enum class WidgetSize(val label: String, val width: Int, val height: Int, val style: WidgetStyle) {
    SMALL("2×2", 160, 160, WidgetStyle.RINGS),
    WIDE("4×2", 330, 160, WidgetStyle.PICTURE),
    STRIP("4×1", 330, 76, WidgetStyle.STRIP),
    TINY("2×1", 160, 76, WidgetStyle.MINIMAL),
}

data class WidgetLook(
    val style: WidgetStyle,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val picture: Boolean = true,
    val percent: Boolean = true,
    val phone: Boolean = false,
    val colored: Boolean = false,
    val start: Int = 0xFF1C1C20.toInt(),
    val end: Int = 0xFF1C1C20.toInt(),
    val photo: String? = null,
    val opacity: Int = 100,
    val ink: Int = 0,
    val bar: Int = 0,
    val corner: Int = 24,
    val left: Boolean = true,
    val right: Boolean = true,
    val case: Boolean = true,
    val place: String = "",
    val album: Boolean = false,
    val own: Boolean = false,
)

data class SavedWidget(val id: String, val size: WidgetSize, val look: WidgetLook)

object WidgetStore {
    private const val MAX_SAVED = 20
    private const val FRESH = 3_600_000L
    private lateinit var store: SharedPreferences

    fun init(context: Context) {
        store = context.getSharedPreferences("widgets", Context.MODE_PRIVATE)
    }

    fun look(id: Int, size: WidgetSize): WidgetLook = read("w$id") ?: WidgetLook(size.style)

    fun claim(id: Int, size: WidgetSize) {
        if (store.contains("w$id")) return
        val waiting = read("next${size.name}") ?: return
        store.edit().remove("next${size.name}").apply()
        save(id, waiting)
    }

    fun save(id: Int, look: WidgetLook) = write("w$id", look)

    fun prepare(size: WidgetSize, look: WidgetLook) = write("next${size.name}", look)

    fun forget(context: Context, id: Int) {
        store.edit().remove("w$id").apply()
        sweep(context)
    }

    fun saved(): List<SavedWidget> = runCatching {
        val items = JSONArray(store.getString("saved", null) ?: return emptyList())
        (0 until items.length()).mapNotNull { index ->
            val item = items.optJSONObject(index) ?: return@mapNotNull null
            val size = WidgetSize.entries.firstOrNull { it.name == item.optString("size") } ?: return@mapNotNull null
            val look = decode(item.optJSONObject("look") ?: return@mapNotNull null) ?: return@mapNotNull null
            SavedWidget(item.optString("id"), size, look)
        }
    }.getOrDefault(emptyList())

    fun keep(size: WidgetSize, look: WidgetLook, id: String = "gaya${System.currentTimeMillis()}") {
        val item = SavedWidget(id, size, look)
        val old = saved()
        keepAll(if (old.any { it.id == id }) old.map { if (it.id == id) item else it } else (old + item).takeLast(MAX_SAVED))
    }

    fun drop(context: Context, id: String) {
        keepAll(saved().filter { it.id != id })
        sweep(context)
    }

    fun keepAll(items: List<SavedWidget>) = store.edit().putString("saved", encodeAll(items).toString()).apply()

    fun encodeAll(items: List<SavedWidget>): JSONArray = JSONArray().apply {
        items.forEach { put(JSONObject().put("id", it.id).put("size", it.size.name).put("look", encode(it.look))) }
    }

    fun restore(items: JSONArray) {
        store.edit().putString("saved", items.toString()).apply()
        keepAll(saved().take(MAX_SAVED))
    }

    fun sweep(context: Context) {
        val used = store.all.keys.filter { it != "saved" }.mapNotNull { read(it)?.photo } + saved().mapNotNull { it.look.photo }
        val limit = System.currentTimeMillis() - FRESH
        context.filesDir.listFiles { file -> file.name.startsWith("widget_") }.orEmpty()
            .filter { it.name !in used && it.lastModified() < limit }
            .forEach { it.delete() }
    }

    private fun write(key: String, look: WidgetLook) = store.edit().putString(key, encode(look).toString()).apply()

    private fun encode(look: WidgetLook): JSONObject = JSONObject()
        .put("style", look.style.name)
        .put("theme", look.theme.name)
        .put("picture", look.picture)
        .put("percent", look.percent)
        .put("phone", look.phone)
        .put("colored", look.colored)
        .put("start", look.start)
        .put("end", look.end)
        .put("photo", look.photo.orEmpty())
        .put("opacity", look.opacity)
        .put("ink", look.ink)
        .put("bar", look.bar)
        .put("corner", look.corner)
        .put("left", look.left)
        .put("right", look.right)
        .put("case", look.case)
        .put("place", look.place)
        .put("album", look.album)
        .put("own", look.own)

    private fun read(key: String): WidgetLook? =
        runCatching { store.getString(key, null)?.let { decode(JSONObject(it)) } }.getOrNull()

    private fun decode(item: JSONObject): WidgetLook? = runCatching {
        WidgetLook(
            style = WidgetStyle.valueOf(item.getString("style")),
            theme = ThemeMode.valueOf(item.getString("theme")),
            picture = item.getBoolean("picture"),
            percent = item.getBoolean("percent"),
            phone = item.getBoolean("phone"),
            colored = item.getBoolean("colored"),
            start = item.getInt("start"),
            end = item.getInt("end"),
            photo = item.getString("photo").takeIf { name -> Regex("widget_[0-9]+").matches(name) },
            opacity = item.getInt("opacity"),
            ink = item.optInt("ink", 0),
            bar = item.optInt("bar", 0),
            corner = item.optInt("corner", 24),
            left = item.optBoolean("left", true),
            right = item.optBoolean("right", true),
            case = item.optBoolean("case", true),
            place = item.optString("place"),
            album = item.optBoolean("album", false),
            own = item.optBoolean("own", false),
        )
    }.getOrNull()
}
