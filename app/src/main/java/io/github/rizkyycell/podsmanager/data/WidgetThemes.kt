package io.github.rizkyycell.podsmanager.data

data class WidgetTheme(
    val name: String,
    val start: Int,
    val end: Int,
    val ink: Int = 0,
    val bar: Int = 0,
    val opacity: Int = 100,
)

object WidgetThemes {
    val all = listOf(
        theme("Malam", 0xFF0B0B0D, 0xFF2A2A31),
        theme("Kaca", 0xFF1C1C20, 0xFF1C1C20, opacity = 45),
        theme("Transparan", 0xFF1C1C20, 0xFF1C1C20, ink = 0xFFF2F2F5, opacity = 0),
        theme("Samudra", 0xFF12253A, 0xFF2E5C73, bar = 0xFF9DD3E0),
        theme("Senja", 0xFF43293A, 0xFF9A6250, bar = 0xFFF0C08A),
        theme("Hutan", 0xFF16281F, 0xFF3C6650, bar = 0xFFA9DDBB),
        theme("Mint", 0xFFDDEBE2, 0xFFA9CDB9, ink = 0xFF16281F, bar = 0xFF2F7D4F),
        theme("Salju", 0xFFFFFFFF, 0xFFE3E4EA, ink = 0xFF111113, bar = 0xFF2F8F57),
        theme("Grafit", 0xFF3A3A42, 0xFF606069),
    )

    fun apply(theme: WidgetTheme, look: WidgetLook): WidgetLook = look.copy(
        colored = true,
        photo = null,
        album = false,
        start = theme.start,
        end = theme.end,
        ink = theme.ink,
        bar = theme.bar,
        opacity = theme.opacity,
    )

    fun matches(theme: WidgetTheme, look: WidgetLook): Boolean = apply(theme, look) == look

    private fun theme(name: String, start: Long, end: Long, ink: Long = 0, bar: Long = 0, opacity: Int = 100) =
        WidgetTheme(name, start.toInt(), end.toInt(), ink.toInt(), bar.toInt(), opacity)
}
