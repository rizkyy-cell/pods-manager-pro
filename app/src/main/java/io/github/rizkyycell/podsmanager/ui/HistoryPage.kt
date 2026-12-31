package io.github.rizkyycell.podsmanager.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.rizkyycell.podsmanager.R
import io.github.rizkyycell.podsmanager.core.HistoryMath
import io.github.rizkyycell.podsmanager.core.HistorySide
import io.github.rizkyycell.podsmanager.core.Sample
import io.github.rizkyycell.podsmanager.core.tr
import io.github.rizkyycell.podsmanager.data.HistoryStore
import io.github.rizkyycell.podsmanager.data.Languages
import io.github.rizkyycell.podsmanager.data.PodsRepository
import io.github.rizkyycell.podsmanager.data.Prefs
import java.text.SimpleDateFormat
import java.util.Date

private const val HOUR = 3_600_000L
private const val BARS = 24

@Composable
fun HistoryPage() {
    val state by PodsRepository.state.collectAsStateWithLifecycle()
    val samples by HistoryStore.samples.collectAsStateWithLifecycle()
    var range by remember { mutableIntStateOf(24) }
    var side by remember { mutableStateOf(HistorySide.LEFT) }
    var asking by remember { mutableStateOf(false) }
    Group("Grafik", R.drawable.ic_chart) {
        Choice("Bagian", HistorySide.entries.map { it to it.label }, side) { side = it }
        Choice("Rentang", listOf(24 to tr("{0} jam", 24), 168 to tr("{0} hari", 7), 720 to tr("{0} hari", 30)), range) { range = it }
        if (samples.isEmpty()) {
            Note("Belum ada data. Riwayat terisi sendiri saat TWS tersambung.")
        } else {
            BatteryChart(samples, range, side, Modifier.padding(vertical = 14.dp))
        }
    }
    val current = when (side) {
        HistorySide.LEFT -> state.left.percent
        HistorySide.RIGHT -> state.right.percent
        HistorySide.CASE -> state.case.percent
    }
    Group(tr("Ringkasan") + " · " + tr(side.label), R.drawable.ic_battery) {
        InfoRow("Sekarang", current?.let { "$it%" } ?: "–")
        val lowest = HistoryMath.buckets(samples, System.currentTimeMillis(), range * HOUR, BARS, side).filterNotNull().minOrNull()
        InfoRow("Terendah", lowest?.let { "$it%" } ?: "–")
        if (side != HistorySide.CASE) {
            val left = HistoryMath.minutesLeft(samples, current, side)
            InfoRow("Perkiraan sisa pemakaian", left?.let { duration(it) } ?: "Belum cukup data")
        }
        ActionRow("Hapus riwayat", "Disimpan 30 hari, hanya di HP ini", if (asking) "Yakin hapus" else "Hapus", icon = R.drawable.ic_trash) {
            if (asking) HistoryStore.clear()
            asking = !asking
        }
    }
    Note("TWS mengirim baterai per 10%, jadi angkanya naik turun bertahap.")
}

@Composable
fun BatteryChart(samples: List<Sample>, hours: Int, side: HistorySide?, modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    val now = System.currentTimeMillis()
    val bars = HistoryMath.buckets(samples, now, hours * HOUR, BARS, side)
    val grow = remember { Animatable(0f) }
    LaunchedEffect(hours, side) {
        grow.snapTo(0f)
        grow.animateTo(1f, tween(600))
    }
    Physical { Column(modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Canvas(
                Modifier.weight(1f).height(130.dp).semantics {
                    contentDescription = tr("Grafik baterai, terendah {0}%", bars.filterNotNull().minOrNull() ?: 0)
                },
            ) {
                listOf(0f, 0.5f, 1f).forEach { part ->
                    drawLine(palette.divider, Offset(0f, size.height * part), Offset(size.width, size.height * part), 1.dp.toPx())
                }
                val slot = size.width / BARS
                val wide = slot * 0.62f
                bars.forEachIndexed { index, value ->
                    if (value == null) return@forEachIndexed
                    val tall = (size.height * value / 100f * grow.value).coerceAtLeast(3.dp.toPx())
                    val tint = when {
                        value <= 10 -> palette.low
                        value <= 20 -> palette.warn
                        else -> palette.solid
                    }
                    drawRoundRect(
                        tint,
                        Offset(slot * index + (slot - wide) / 2, size.height - tall),
                        Size(wide, tall),
                        CornerRadius(wide / 2.4f),
                    )
                }
            }
            Column(Modifier.height(130.dp), verticalArrangement = Arrangement.SpaceBetween) {
                listOf("100%", "50%", "0%").forEach { Text(it, color = palette.muted, fontSize = 10.sp) }
            }
        }
        val pattern = SimpleDateFormat(if (hours <= 24) "HH.mm" else "d MMM", Languages.locale)
        Row(
            Modifier.fillMaxWidth().padding(top = 6.dp, end = 36.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            for (step in 4 downTo 0) {
                Text(
                    if (step == 0) tr("Kini") else pattern.format(Date(now - hours * HOUR * step / 4)),
                    color = palette.muted,
                    fontSize = 10.sp,
                )
            }
        }
    } }
}
