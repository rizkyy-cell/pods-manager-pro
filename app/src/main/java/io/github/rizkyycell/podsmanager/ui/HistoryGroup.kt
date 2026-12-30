package io.github.rizkyycell.podsmanager.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.rizkyycell.podsmanager.core.HistoryMath
import io.github.rizkyycell.podsmanager.data.HistoryStore
import io.github.rizkyycell.podsmanager.data.PodsState

private const val HOUR = 3_600_000L
private const val BARS = 24

@Composable
fun HistoryGroup(state: PodsState) {
    val palette = LocalPalette.current
    val samples by HistoryStore.samples.collectAsStateWithLifecycle()
    var range by rememberSaveable { mutableIntStateOf(24) }
    if (samples.isEmpty()) return
    Group("Riwayat baterai") {
        Choice("Rentang", listOf(24 to "24 jam", 168 to "7 hari", 720 to "30 hari"), range) { range = it }
        val bars = HistoryMath.buckets(samples, System.currentTimeMillis(), range * HOUR, BARS)
        val lowest = bars.filterNotNull().minOrNull()
        Row(
            Modifier
                .fillMaxWidth()
                .height(90.dp)
                .padding(vertical = 8.dp)
                .semantics { contentDescription = "Grafik baterai, terendah ${lowest ?: 0} persen" },
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            bars.forEach { value ->
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight(((value ?: 0) / 100f).coerceAtLeast(0.03f))
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (value == null) palette.line else palette.solid),
                )
            }
        }
        InfoRow("Terendah", lowest?.let { "$it%" } ?: "–")
        val left = HistoryMath.minutesLeft(samples, state.headline)
        InfoRow(
            "Perkiraan sisa",
            when {
                left == null -> "Belum cukup data"
                left >= 60 -> "${left / 60} jam ${left % 60} mnt"
                else -> "$left mnt"
            },
        )
        ActionRow("Hapus riwayat", "Disimpan 30 hari di HP ini", "Hapus") { HistoryStore.clear() }
    }
}
