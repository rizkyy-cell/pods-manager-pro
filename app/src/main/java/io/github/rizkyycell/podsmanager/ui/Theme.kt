package io.github.rizkyycell.podsmanager.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import io.github.rizkyycell.podsmanager.core.BatteryTone
import io.github.rizkyycell.podsmanager.core.PodLevel
import io.github.rizkyycell.podsmanager.core.batteryTone
import io.github.rizkyycell.podsmanager.data.Prefs

@Immutable
data class Palette(
    val background: Color,
    val text: Color,
    val muted: Color,
    val glass: Color,
    val line: Color,
    val glow: Color,
    val bar: Color,
    val solid: Color,
    val onSolid: Color,
    val accent: Color,
    val warn: Color,
    val low: Color,
    val dark: Boolean,
) {
    val divider: Color get() = if (dark) Color(0x24FFFFFF) else Color(0x1F000000)
}

private val DarkPalette = Palette(
    background = Color(0xFF0B0B0D),
    text = Color(0xFFF5F5F7),
    muted = Color(0xFFA0A0A8),
    glass = Color(0x17FFFFFF),
    line = Color(0x24FFFFFF),
    glow = Color(0xFF5C5C66),
    bar = Color(0xFF1A1A1E),
    solid = Color(0xFFF5F5F7),
    onSolid = Color(0xFF111113),
    accent = Color(0xFF8FCBA6),
    warn = Color(0xFFE0B25C),
    low = Color(0xFFE57A72),
    dark = true,
)

private val LightPalette = Palette(
    background = Color(0xFFEDEDF0),
    text = Color(0xFF111113),
    muted = Color(0xFF606068),
    glass = Color(0x99FFFFFF),
    line = Color(0xF2FFFFFF),
    glow = Color(0xFFB9B9C2),
    bar = Color(0xFFFAFAFC),
    solid = Color(0xFF111113),
    onSolid = Color(0xFFF5F5F7),
    accent = Color(0xFF2F7D4F),
    warn = Color(0xFFB07A14),
    low = Color(0xFFC2433B),
    dark = false,
)

val LocalPalette = staticCompositionLocalOf { DarkPalette }

@Composable
private fun eased(color: Color): Color = animateColorAsState(color, tween(320), label = "tema").value

@Composable
private fun eased(target: Palette): Palette = target.copy(
    background = eased(target.background),
    text = eased(target.text),
    muted = eased(target.muted),
    glass = eased(target.glass),
    line = eased(target.line),
    glow = eased(target.glow),
    bar = eased(target.bar),
    solid = eased(target.solid),
    onSolid = eased(target.onSolid),
    accent = eased(target.accent),
    warn = eased(target.warn),
    low = eased(target.low),
)

@Composable
fun PodsTheme(dark: Boolean, content: @Composable () -> Unit) {
    val settings by Prefs.settings.collectAsState()
    val custom = settings.accentCustom
    val accent = when {
        custom != 0 -> Color(custom)
        dark -> Color(settings.accent.dark)
        else -> Color(settings.accent.light)
    }
    val palette = eased((if (dark) DarkPalette else LightPalette).copy(accent = accent))
    val base = if (dark) darkColorScheme() else lightColorScheme()
    val scheme = base.copy(
        primary = palette.solid,
        onPrimary = palette.onSolid,
        background = palette.background,
        onBackground = palette.text,
        surface = palette.background,
        onSurface = palette.text,
        onSurfaceVariant = palette.muted,
    )
    CompositionLocalProvider(LocalPalette provides palette) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}

@Composable
fun toneColor(level: PodLevel): Color {
    val palette = LocalPalette.current
    if (level.charging) return palette.accent
    return when (batteryTone(level.percent)) {
        BatteryTone.GOOD -> palette.accent
        BatteryTone.WARN -> palette.warn
        BatteryTone.LOW -> palette.low
    }
}
