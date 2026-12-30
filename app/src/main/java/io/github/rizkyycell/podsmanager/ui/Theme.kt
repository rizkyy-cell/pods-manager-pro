package io.github.rizkyycell.podsmanager.ui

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
)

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
)

val LocalPalette = staticCompositionLocalOf { DarkPalette }

@Composable
fun PodsTheme(dark: Boolean, content: @Composable () -> Unit) {
    val settings by Prefs.settings.collectAsState()
    val accent = settings.accent
    val palette = if (dark) {
        DarkPalette.copy(accent = Color(accent.dark))
    } else {
        LightPalette.copy(accent = Color(accent.light))
    }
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
