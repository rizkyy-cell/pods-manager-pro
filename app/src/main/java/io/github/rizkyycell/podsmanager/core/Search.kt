package io.github.rizkyycell.podsmanager.core

import java.text.Normalizer

object Search {
    private val marks = Regex("\\p{M}+")
    private val spaces = Regex("[\\s,.·/+-]+")

    fun plain(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFD).replace(marks, "").lowercase().trim()

    fun score(query: String, titles: List<String>, words: String): Int {
        val wanted = plain(query)
        val tokens = wanted.split(spaces).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return 0
        val names = titles.map { plain(it) }
        val extra = plain(words)
        var total = 0
        for (token in tokens) {
            total += maxOf(names.maxOf { rate(token, it) * 3 }, rate(token, extra))
                .also { if (it == 0) return 0 }
        }
        return total + if (names.any { it.startsWith(wanted) }) 10 else 0
    }

    private fun rate(token: String, text: String): Int = when {
        text.split(spaces).any { it.startsWith(token) } -> 2
        token.length > 1 && token in text -> 1
        else -> 0
    }
}
