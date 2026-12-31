package io.github.rizkyycell.podsmanager.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONObject
import java.io.File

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
)

object WidgetStore {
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
        read("w$id")?.photo?.let { File(context.filesDir, it).delete() }
        store.edit().remove("w$id").apply()
    }

    private fun write(key: String, look: WidgetLook) {
        val item = JSONObject()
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
        store.edit().putString(key, item.toString()).apply()
    }

    private fun read(key: String): WidgetLook? = runCatching {
        val item = JSONObject(store.getString(key, null) ?: return null)
        WidgetLook(
            style = WidgetStyle.valueOf(item.getString("style")),
            theme = ThemeMode.valueOf(item.getString("theme")),
            picture = item.getBoolean("picture"),
            percent = item.getBoolean("percent"),
            phone = item.getBoolean("phone"),
            colored = item.getBoolean("colored"),
            start = item.getInt("start"),
            end = item.getInt("end"),
            photo = item.getString("photo").ifEmpty { null },
            opacity = item.getInt("opacity"),
            ink = item.optInt("ink", 0),
            bar = item.optInt("bar", 0),
            corner = item.optInt("corner", 24),
            left = item.optBoolean("left", true),
            right = item.optBoolean("right", true),
            case = item.optBoolean("case", true),
        )
    }.getOrNull()
}
