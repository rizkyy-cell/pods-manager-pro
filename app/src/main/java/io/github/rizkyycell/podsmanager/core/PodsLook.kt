package io.github.rizkyycell.podsmanager.core

enum class PodsLook(val label: String, val kind: DeviceKind?) {
    AUTO("Otomatis", null),
    OPEN("AirPods", DeviceKind.TWS),
    PRO("AirPods Pro", DeviceKind.TWS),
    MAX("AirPods Max", DeviceKind.HEADPHONE),
    ;

    companion object {
        fun name(current: String, next: PodsLook): String = when {
            next != AUTO -> next.label
            entries.any { it != AUTO && it.label == current } -> ""
            else -> current
        }
    }
}
