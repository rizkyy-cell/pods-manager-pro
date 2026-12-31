package io.github.rizkyycell.podsmanager.core

object Lang {
    @Volatile
    var words: Map<String, String> = emptyMap()
}

fun tr(text: String, vararg values: Any?): String {
    var result = Lang.words[text] ?: text
    values.forEachIndexed { index, value -> result = result.replace("{$index}", value.toString()) }
    return result
}
