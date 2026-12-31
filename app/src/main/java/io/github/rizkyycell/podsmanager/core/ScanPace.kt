package io.github.rizkyycell.podsmanager.core

enum class ScanPace(val label: String) {
    OFF("mati"),
    BURST("berkala"),
    LOW("hemat"),
    BALANCED("sedang"),
    FAST("cepat"),
}

fun scanPace(
    active: Boolean,
    screenOn: Boolean,
    visible: Boolean,
    fresh: Boolean,
    inCase: Boolean,
    saver: Boolean,
    needsWear: Boolean,
): ScanPace = when {
    !active -> ScanPace.OFF
    screenOn && (visible || fresh) -> ScanPace.FAST
    screenOn && inCase -> ScanPace.BALANCED
    screenOn -> if (saver) ScanPace.LOW else ScanPace.BALANCED
    needsWear || !saver -> ScanPace.LOW
    else -> ScanPace.BURST
}
