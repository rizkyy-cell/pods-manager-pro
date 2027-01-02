package io.github.rizkyycell.podsmanager.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.rizkyycell.podsmanager.R
import io.github.rizkyycell.podsmanager.core.Orbit
import io.github.rizkyycell.podsmanager.core.Spatial
import io.github.rizkyycell.podsmanager.core.tr
import io.github.rizkyycell.podsmanager.data.Prefs
import io.github.rizkyycell.podsmanager.data.orbit
import io.github.rizkyycell.podsmanager.data.with
import io.github.rizkyycell.podsmanager.service.EffectState
import io.github.rizkyycell.podsmanager.service.SoundEffects
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun SpatialPage() {
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    val effect by SoundEffects.state.collectAsStateWithLifecycle()
    val kind = settings.spatial
    val orbit = settings.orbit()
    Group(null) {
        Physical { Stage(kind, orbit) }
        Choice("Efek", Spatial.entries.map { it to it.label }, kind) { value -> Prefs.update { it.copy(spatial = value) } }
        Note(
            when (kind) {
                Spatial.OFF -> "Pilih efek, lalu putar musik dengan kedua earbud terpasang."
                Spatial.WIDE -> "Suara terasa lebih lebar tanpa berputar."
                Spatial.EIGHT -> "Suara berputar pelan di sekitar kepala."
                Spatial.SIXTEEN -> "Suara berputar lebih cepat dan lebar, ditambah gema."
            },
        )
    }
    var shown by remember { mutableStateOf(kind) }
    if (kind != Spatial.OFF) shown = kind
    Reveal(kind != Spatial.OFF) { Tuning(shown, settings.orbit(shown), effect) }
}

@Composable
private fun Tuning(kind: Spatial, orbit: Orbit, effect: EffectState) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Group("Atur efek", R.drawable.ic_eq) {
            fun save(next: Orbit?) = Prefs.update { it.with(kind, next) }
            Reveal(kind.turns) {
                SliderRow("Waktu satu putaran", orbit.seconds, Orbit.speeds, 1, { tr("{0} detik", it) }) { save(orbit.copy(seconds = it)) }
            }
            SliderRow("Lebar suara", orbit.width, Orbit.widths, 5, { "$it%" }) { save(orbit.copy(width = it)) }
            SwitchRow("Gema ruangan", "Hanya di pemutar yang mendukung", orbit.echo, R.drawable.ic_moon) { save(orbit.copy(echo = it)) }
            ActionRow("Kembalikan bawaan", null, "Atur ulang", enabled = orbit != Orbit.start(kind)) { save(null) }
        }
        if (effect == EffectState.OFF) Note("Aktif setelah TWS atau headset tersambung.")
        if (kind.turns && (effect == EffectState.SIMPLE || effect == EffectState.UNSUPPORTED)) Note("HP ini tidak mendukung efek berputar.")
        Note("Mode Game mematikan efek ini supaya suara tidak tertunda.")
    }
}

@Composable
private fun Stage(kind: Spatial, orbit: Orbit) {
    val palette = LocalPalette.current
    val turn by SoundEffects.position.collectAsStateWithLifecycle()
    Box(Modifier.fillMaxWidth().padding(vertical = 14.dp).height(150.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(230.dp, 130.dp)) {
            val middle = Offset(size.width / 2, size.height / 2)
            val share = if (kind == Spatial.OFF) 0.25f else orbit.width / 100f
            val wide = (size.width / 2 - 10.dp.toPx()) * (0.3f + 0.7f * share)
            val tall = size.height / 2 - 10.dp.toPx()
            drawOval(palette.divider, Offset(middle.x - wide, middle.y - tall), Size(wide * 2, tall * 2), style = Stroke(2.dp.toPx()))
            if (kind == Spatial.WIDE) {
                listOf(-1, 1).forEach { drawCircle(palette.accent, 8.dp.toPx(), Offset(middle.x + it * wide, middle.y)) }
            } else if (kind.turns) {
                val angle = (turn ?: 0f) * 2 * PI
                val spot = Offset(middle.x + (sin(angle) * wide).toFloat(), middle.y - (cos(angle) * tall).toFloat())
                drawCircle(palette.accent, 8.dp.toPx(), spot)
            }
        }
        Icon(painterResource(R.drawable.ic_headset), null, Modifier.size(38.dp), palette.text)
    }
}
