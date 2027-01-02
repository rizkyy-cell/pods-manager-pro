package io.github.rizkyycell.podsmanager.data

import android.content.Context
import android.content.res.Resources
import io.github.rizkyycell.podsmanager.core.Lang
import org.json.JSONObject
import java.util.Locale

object Languages {
    val all = listOf(
        "id" to "Bahasa Indonesia",
        "ms" to "Bahasa Melayu",
        "en" to "English",
        "es" to "Español",
        "pt" to "Português",
        "fr" to "Français",
        "de" to "Deutsch",
        "ru" to "Русский",
        "tr" to "Türkçe",
        "ar" to "العربية",
        "hi" to "हिन्दी",
        "th" to "ไทย",
        "vi" to "Tiếng Việt",
        "fil" to "Filipino",
        "zh" to "中文",
        "ja" to "日本語",
        "ko" to "한국어",
    )
    var code = "id"
        private set
    val locale: Locale get() = Locale.forLanguageTag(code)
    val rightToLeft: Boolean get() = code == "ar"

    fun name(chosen: String): String? = all.firstOrNull { it.first == chosen }?.second

    fun apply(context: Context, chosen: String) {
        code = resolve(chosen)
        Lang.words = when (code) {
            "id" -> emptyMap()
            "en" -> read(context, "en")
            "ms" -> read(context, "ms")
            else -> read(context, "en") + read(context, code)
        }
    }

    fun english(context: Context): Map<String, String> = if (code == "en") Lang.words else read(context, "en")

    private fun resolve(chosen: String): String {
        if (all.any { it.first == chosen }) return chosen
        val locales = Resources.getSystem().configuration.locales
        for (index in 0 until locales.size()) {
            val language = when (val value = locales[index].language) {
                "in" -> "id"
                "tl" -> "fil"
                else -> value
            }
            if (all.any { it.first == language }) return language
        }
        return "en"
    }

    private fun read(context: Context, name: String): Map<String, String> = runCatching {
        val text = context.assets.open("lang/$name.json").bufferedReader().use { it.readText() }
        val item = JSONObject(text)
        item.keys().asSequence().associateWith { item.getString(it) }
    }.getOrDefault(emptyMap())
}
