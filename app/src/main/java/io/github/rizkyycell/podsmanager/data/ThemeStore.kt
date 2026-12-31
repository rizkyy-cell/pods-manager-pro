package io.github.rizkyycell.podsmanager.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class PopupTheme(
    val id: String,
    val name: String,
    val background: PopupBackground = PopupBackground.GLASS,
    val start: Int = 0xFF1C1C20.toInt(),
    val end: Int = 0xFF1C1C20.toInt(),
    val dim: Int = 40,
    val blur: Int = 0,
    val art: ArtColor = ArtColor.WHITE,
    val spin: Boolean = false,
    val intro: Boolean = true,
    val motion: PopupMotion = PopupMotion.SLIDE,
    val stickers: Set<String> = emptySet(),
    val video: Boolean = false,
    val custom: Boolean = false,
    val place: String = "",
    val shape: PopupShape = PopupShape.WIDE,
)

object ThemeStore {
    private val slots = listOf(
        MediaSlot.IMAGE,
        MediaSlot.VIDEO,
        MediaSlot.INTRO,
        MediaSlot.STICKER_LEFT,
        MediaSlot.STICKER_RIGHT,
        MediaSlot.STICKER_CASE,
    )

    val builtIn = listOf(
        PopupTheme("Kaca", "Kaca"),
        PopupTheme("Dinamis", "Dinamis", spin = true, intro = false),
        gradient("Malam", 0xFF0B0B0D, 0xFF2A2A31),
        gradient("Samudra", 0xFF12253A, 0xFF2E5C73),
        gradient("Senja", 0xFF43293A, 0xFF9A6250),
        gradient("Mint", 0xFFDDEBE2, 0xFFA9CDB9, ArtColor.WHITE),
        gradient("Salju", 0xFFFFFFFF, 0xFFE3E4EA, ArtColor.BLACK),
        gradient("Grafit", 0xFF3A3A42, 0xFF606069, ArtColor.BLACK),
    )

    private fun gradient(name: String, start: Long, end: Long, art: ArtColor = ArtColor.WHITE) =
        PopupTheme(name, name, PopupBackground.COLOR, start.toInt(), end.toInt(), art = art, motion = PopupMotion.BOUNCE)

    fun custom(settings: Settings): List<PopupTheme> = runCatching {
        val items = JSONArray(settings.savedThemes)
        (0 until items.length()).map { read(items.getJSONObject(it)) }
    }.getOrDefault(emptyList())

    fun apply(context: Context, theme: PopupTheme) {
        if (theme.custom) slots.forEach { MediaFiles.copy(MediaFiles.themeFile(context, theme.id, it), MediaFiles.file(context, it)) }
        Prefs.update {
            it.copy(
                popupTheme = theme.id,
                popupBackground = theme.background,
                popupColorStart = theme.start,
                popupColorEnd = theme.end,
                popupDim = theme.dim,
                popupBlur = theme.blur,
                art = theme.art,
                popupSpin = theme.spin,
                popupIntro = theme.intro,
                popupMotion = theme.motion,
                stickers = theme.stickers,
                introVideo = theme.video,
                popupPlace = theme.place,
                popupShape = theme.shape,
                mediaVersion = it.mediaVersion + 1,
            )
        }
    }

    fun save(context: Context, name: String, id: String?) {
        val settings = Prefs.settings.value
        val theme = PopupTheme(
            id = id ?: "tema${System.currentTimeMillis()}",
            name = name.trim().take(24).ifEmpty { "Temaku" },
            background = settings.popupBackground,
            start = settings.popupColorStart,
            end = settings.popupColorEnd,
            dim = settings.popupDim,
            blur = settings.popupBlur,
            art = settings.art,
            spin = settings.popupSpin,
            intro = settings.popupIntro,
            motion = settings.popupMotion,
            stickers = settings.stickers,
            video = settings.introVideo,
            custom = true,
            place = settings.popupPlace,
            shape = settings.popupShape,
        )
        slots.forEach { MediaFiles.copy(MediaFiles.file(context, it), MediaFiles.themeFile(context, theme.id, it)) }
        val old = custom(settings)
        val next = if (old.any { it.id == theme.id }) old.map { if (it.id == theme.id) theme else it } else old + theme
        store(next)
        Prefs.update { it.copy(popupTheme = theme.id) }
    }

    fun remove(context: Context, id: String) {
        slots.forEach { MediaFiles.themeFile(context, id, it).delete() }
        store(custom(Prefs.settings.value).filter { it.id != id })
        if (Prefs.settings.value.popupTheme == id) apply(context, builtIn.first())
    }

    private fun store(themes: List<PopupTheme>) {
        val items = JSONArray()
        themes.forEach { items.put(write(it)) }
        Prefs.update { it.copy(savedThemes = items.toString()) }
    }

    private fun write(theme: PopupTheme) = JSONObject()
        .put("id", theme.id)
        .put("name", theme.name)
        .put("background", theme.background.name)
        .put("start", theme.start)
        .put("end", theme.end)
        .put("dim", theme.dim)
        .put("blur", theme.blur)
        .put("art", theme.art.name)
        .put("spin", theme.spin)
        .put("intro", theme.intro)
        .put("motion", theme.motion.name)
        .put("stickers", theme.stickers.joinToString(","))
        .put("video", theme.video)
        .put("place", theme.place)
        .put("shape", theme.shape.name)

    private fun read(item: JSONObject) = PopupTheme(
        id = item.getString("id"),
        name = item.getString("name"),
        background = PopupBackground.valueOf(item.getString("background")),
        start = item.getInt("start"),
        end = item.getInt("end"),
        dim = item.getInt("dim"),
        blur = item.getInt("blur"),
        art = ArtColor.valueOf(item.getString("art")),
        spin = item.getBoolean("spin"),
        intro = item.getBoolean("intro"),
        motion = PopupMotion.valueOf(item.getString("motion")),
        stickers = item.getString("stickers").split(",").filter { it.isNotEmpty() }.toSet(),
        video = item.getBoolean("video"),
        custom = true,
        place = item.optString("place"),
        shape = PopupShape.entries.firstOrNull { it.name == item.optString("shape") } ?: PopupShape.WIDE,
    )
}
