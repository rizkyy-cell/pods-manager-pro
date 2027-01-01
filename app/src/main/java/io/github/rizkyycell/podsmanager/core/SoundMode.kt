package io.github.rizkyycell.podsmanager.core

enum class SoundMode { NONE, GAME, MUSIC }

data class SoundSetup(
    val equalizer: Boolean,
    val bands: List<Int>,
    val name: String,
    val bass: Int,
    val treble: Int,
    val surround: Int,
    val loudness: Int,
    val balance: Int,
    val reverb: String,
    val spatial: String = Spatial.OFF.name,
) {
    fun encode(): String = listOf(
        if (equalizer) "1" else "0",
        bands.joinToString(","),
        bass,
        treble,
        surround,
        loudness,
        balance,
        reverb,
        name.replace("\n", " "),
        spatial,
    ).joinToString("\n")

    companion object {
        fun decode(text: String): SoundSetup? {
            val parts = text.split("\n")
            if (parts.size !in 9..10) return null
            val bands = parts[1].split(",").map { it.toIntOrNull() ?: return null }
            if (bands.size != EqCurve.frequencies.size) return null
            val numbers = parts.subList(2, 7).map { it.toIntOrNull() ?: return null }
            return SoundSetup(parts[0] == "1", bands, parts[8], numbers[0], numbers[1], numbers[2], numbers[3], numbers[4], parts[7], parts.getOrElse(9) { Spatial.OFF.name })
        }
    }
}

data class ModeState(val mode: SoundMode, val current: SoundSetup, val backup: String, val music: String) {
    fun switch(target: SoundMode): ModeState {
        if (target == mode) return this
        val before = if (mode == SoundMode.NONE) current else SoundSetup.decode(backup) ?: current
        val profile = music.ifEmpty { before.encode() }
        val next = when (target) {
            SoundMode.NONE -> before
            SoundMode.GAME -> before.copy(equalizer = false, spatial = Spatial.OFF.name)
            SoundMode.MUSIC -> (SoundSetup.decode(profile) ?: before).copy(equalizer = true)
        }
        return ModeState(target, next, if (target == SoundMode.NONE) "" else before.encode(), profile)
    }

    fun edited(next: SoundSetup): ModeState {
        if (next == current) return this
        if (mode == SoundMode.GAME) return ModeState(SoundMode.NONE, next, "", next.encode())
        return copy(current = next, music = next.encode())
    }
}
