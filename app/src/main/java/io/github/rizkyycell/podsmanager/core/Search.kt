package io.github.rizkyycell.podsmanager.core

import java.text.Normalizer
import kotlin.math.abs

object Search {
    private val marks = Regex("\\p{M}+")
    private val spaces = Regex("[\\s,.·/+-]+")
    private val fillers = setOf(
        "yang", "di", "ke", "dari", "untuk", "dan", "cara", "gimana", "bagaimana", "kenapa", "ada", "mau", "saya", "gw", "aku",
        "the", "to", "how", "for", "of", "my", "and", "is", "in",
    )
    private val groups = listOf(
        "suara volume audio sound bunyi",
        "keras kencang nyaring loud penguat booster",
        "pelan kecil quiet halus lirih",
        "cari temukan hilang find lost search lacak",
        "baterai batre batere battery daya",
        "tws earbud earbuds headset earphone airpods pods",
        "tombol button sentuh touch ketuk tap gesture",
        "popup muncul pop jendela",
        "widget layar home",
        "tema theme latar background wallpaper",
        "warna color colour aksen",
        "gelap malam dark night",
        "terang siang light",
        "mikrofon mic microphone mik rekam",
        "notifikasi notification notif pemberitahuan",
        "sambung tersambung connect connected koneksi pairing",
        "bahasa language translate terjemahan",
        "pengaturan setelan setting settings",
        "jeda berhenti pause stop",
        "putar play musik music lagu song",
        "getar vibrate vibration",
        "bantuan help tolong panduan tutorial",
        "lapor laporan report bug error masalah rusak crash keluhan feedback saran",
        "cadangkan cadangan backup simpan save",
        "pulihkan restore kembalikan reset",
        "update perbarui pembaruan versi version",
        "izin permission akses access",
        "tidur sleep istirahat",
        "lokasi location peta map gps",
        "model gambar foto image picture tampilan",
        "nama name rename ganti ubah",
        "game gaming latency delay telat",
        "keliling surround spatial 3d 8d 16d",
        "bising noise anc peredam",
    ).map { it.split(" ") }

    fun plain(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFD).replace(marks, "").lowercase().trim()

    fun score(query: String, titles: List<String>, words: String): Int {
        val wanted = plain(query)
        val all = wanted.split(spaces).filter { it.isNotEmpty() }
        val tokens = all.filter { it !in fillers }.ifEmpty { all }
        if (tokens.isEmpty()) return 0
        val names = titles.map { plain(it) }
        val extra = plain(words)
        var total = 0
        for (token in tokens) {
            total += value(token, names, extra).also { if (it == 0) return 0 }
        }
        return total + if (names.any { it.startsWith(wanted) }) 40 else 0
    }

    private fun value(token: String, names: List<String>, extra: String): Int {
        val direct = maxOf(names.maxOf { rate(token, it) } * 12, rate(token, extra) * 5)
        if (direct > 0) return direct
        val meanings = meanings { it == token || token.length >= 3 && it.startsWith(token) }
        val alike = same(meanings, names, extra)
        if (alike > 0) return alike
        if (token.length < 4) return 0
        if (names.any { close(token, it) }) return 3
        if (close(token, extra)) return 2
        return if (same(meanings { near(token, it) }, names, extra) > 0) 1 else 0
    }

    private fun meanings(fits: (String) -> Boolean): Set<String> = groups.filter { group -> group.any(fits) }.flatten().toSet()

    private fun same(meanings: Set<String>, names: List<String>, extra: String): Int = when {
        meanings.isEmpty() -> 0
        names.any { name -> name.split(spaces).any { it in meanings } } -> 5
        extra.split(spaces).any { it in meanings } -> 4
        else -> 0
    }

    private fun rate(token: String, text: String): Int = when {
        text.split(spaces).any { it.startsWith(token) } -> 2
        token.length > 1 && token in text -> 1
        else -> 0
    }

    private fun close(token: String, text: String): Boolean = text.split(spaces).any { near(token, it) }

    private fun near(token: String, word: String): Boolean {
        if (token.length < 4 || word.length < 4) return false
        val room = if (token.length >= 8) 2 else 1
        if (distance(token, word, room) <= room) return true
        return token.length >= 5 && word.length > token.length && token[0] == word[0] && distance(token, word.take(token.length), room) <= room
    }

    private fun distance(first: String, second: String, room: Int): Int {
        if (abs(first.length - second.length) > room) return room + 1
        var older = IntArray(second.length + 1)
        var old = IntArray(second.length + 1) { it }
        for (i in 1..first.length) {
            val now = IntArray(second.length + 1)
            now[0] = i
            for (j in 1..second.length) {
                val cost = if (first[i - 1] == second[j - 1]) 0 else 1
                now[j] = minOf(old[j] + 1, now[j - 1] + 1, old[j - 1] + cost)
                if (i > 1 && j > 1 && first[i - 1] == second[j - 2] && first[i - 2] == second[j - 1]) {
                    now[j] = minOf(now[j], older[j - 2] + 1)
                }
            }
            older = old
            old = now
        }
        return old[second.length]
    }
}

object Recent {
    private const val LIMIT = 5

    fun add(saved: String, id: String): String = (listOf(id) + list(saved).filter { it != id }).take(LIMIT).joinToString("\n")

    fun list(saved: String): List<String> = saved.split("\n").filter { it.isNotEmpty() }
}
