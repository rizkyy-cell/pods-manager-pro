package io.github.rizkyycell.podsmanager.core

import java.io.ByteArrayOutputStream

enum class ReportKind(val label: String) {
    CRASH("Aplikasi tertutup sendiri"),
    FROZEN("Aplikasi tidak merespons"),
    BROKEN("Fitur tidak berfungsi"),
    LINK("TWS tidak terhubung"),
    BATTERY("Boros baterai"),
    DATA("Pemakaian data"),
    NOTICE("Notifikasi"),
    HOW("Tidak tahu cara pakai"),
    IDEA("Saran"),
}

enum class SenderName(val label: String) {
    TYPED("Ketik nama"),
    ANONYMOUS("Anonim"),
    NONE("Tanpa nama"),
}

data class Report(
    val kind: ReportKind,
    val details: String,
    val sender: SenderName,
    val name: String,
    val contact: String,
    val device: String?,
) {
    val subject: String get() = "Pods Manager Pro: ${kind.label}"

    fun lines(): List<Pair<String, String>> = buildList {
        add("Jenis" to kind.label)
        when (sender) {
            SenderName.TYPED -> if (name.isNotBlank()) add("Nama" to name.trim())
            SenderName.ANONYMOUS -> add("Nama" to "Anonymous")
            SenderName.NONE -> Unit
        }
        if (contact.isNotBlank()) add("Kontak" to contact.trim())
        add("Detail" to details.trim())
        device?.let { add("HP" to it) }
    }

    fun fields(): List<Pair<String, String>> = lines() + buildList {
        add("_subject" to subject)
        add("_template" to "table")
        add("_captcha" to "false")
        if (mail.matches(contact.trim())) add("_replyto" to contact.trim())
    }

    fun text(): String = lines().joinToString("\n\n") { "${it.first}:\n${it.second}" }

    companion object {
        const val MAX_DETAILS = 500
        const val MAX_IMAGES = 4
        private val mail = Regex("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")

        fun ready(kind: ReportKind?, details: String, sender: SenderName, name: String): Boolean =
            kind != null && details.isNotBlank() && (sender != SenderName.TYPED || name.isNotBlank())
    }
}

object Multipart {
    fun body(boundary: String, fields: List<Pair<String, String>>, images: List<ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        fun write(text: String) = out.write(text.toByteArray())
        fields.forEach { (name, value) ->
            write("--$boundary\r\nContent-Disposition: form-data; name=\"$name\"\r\n\r\n$value\r\n")
        }
        images.forEachIndexed { index, image ->
            val name = "gambar${index + 1}"
            write("--$boundary\r\nContent-Disposition: form-data; name=\"$name\"; filename=\"$name.jpg\"\r\nContent-Type: image/jpeg\r\n\r\n")
            out.write(image)
            write("\r\n")
        }
        write("--$boundary--\r\n")
        return out.toByteArray()
    }
}
