package io.github.rizkyycell.podsmanager.ui

import android.os.SystemClock
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.rizkyycell.podsmanager.R
import io.github.rizkyycell.podsmanager.core.LidCalibration
import io.github.rizkyycell.podsmanager.core.LidMode
import io.github.rizkyycell.podsmanager.core.LidSample
import io.github.rizkyycell.podsmanager.core.tr
import io.github.rizkyycell.podsmanager.data.PodsRepository
import io.github.rizkyycell.podsmanager.data.Prefs
import io.github.rizkyycell.podsmanager.data.ServiceStatus
import kotlinx.coroutines.delay

private const val STEP_TIME = 10_000L

@Composable
fun LidPage() {
    val palette = LocalPalette.current
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    val state by PodsRepository.state.collectAsStateWithLifecycle()
    var step by remember { mutableIntStateOf(0) }
    var progress by remember { mutableFloatStateOf(0f) }
    var result by remember { mutableStateOf<String?>(null) }
    val opened = remember { ArrayList<LidSample>() }
    val closed = remember { ArrayList<LidSample>() }
    LaunchedEffect(step) {
        if (step != 1 && step != 2) return@LaunchedEffect
        val target = if (step == 1) opened else closed
        ServiceStatus.lid.collect { target.add(it) }
    }
    LaunchedEffect(step) {
        if (step != 1 && step != 2) return@LaunchedEffect
        val start = SystemClock.elapsedRealtime()
        while (true) {
            val age = SystemClock.elapsedRealtime() - start
            progress = (age.toFloat() / STEP_TIME).coerceIn(0f, 1f)
            if (age >= STEP_TIME) break
            delay(100)
        }
        if (step == 1) {
            step = if (opened.isEmpty()) 0 else 2
            if (opened.isEmpty()) result = "Sinyal case tidak terbaca. Pastikan kedua earbud di dalam case dan TWS tersambung, lalu ulangi."
        } else {
            val mode = LidCalibration.decide(opened, closed, SystemClock.elapsedRealtime())
            PodsRepository.log(
                "kalibrasi case: buka ${codes(opened)} tutup ${codes(closed)} hasil ${mode?.name}",
            )
            if (mode != null) Prefs.update { it.copy(lidMode = mode) }
            result = when (mode) {
                null -> "TWS ini tidak mengirim tanda buka atau tutup. Popup tetap muncul saat tersambung."
                LidMode.PRESENCE -> "Berhasil. Popup muncul saat sinyal case kembali."
                else -> "Berhasil. Buka tutup case terbaca."
            }
            step = 0
        }
    }
    Group("Kalibrasi", R.drawable.ic_case) {
        if (step == 0) {
            Note("Taruh kedua earbud di dalam case dan pastikan TWS tersambung. Prosesnya sekitar 20 detik.")
            ActionRow("Mulai kalibrasi", if (state.connected) "Siap" else "TWS belum tersambung", "Mulai", state.connected && !state.wired) {
                opened.clear()
                closed.clear()
                result = null
                step = 1
            }
        } else {
            Text(
                tr(if (step == 1) "Buka case dan biarkan terbuka" else "Sekarang tutup case dan biarkan tertutup"),
                color = palette.text,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(vertical = 14.dp),
            )
            LinearProgressIndicator(
                { progress },
                Modifier.fillMaxWidth().padding(bottom = 16.dp).height(6.dp),
                color = palette.solid,
                trackColor = palette.divider,
            )
        }
        result?.let { Note(it) }
    }
    Group("Cara membaca", R.drawable.ic_settings) {
        Choice("Mode", LidMode.entries.map { it to it.label }, settings.lidMode) { value -> Prefs.update { it.copy(lidMode = value) } }
        Note("Diisi sendiri oleh kalibrasi. Ubah manual kalau popup muncul saat case ditutup, bukan saat dibuka.")
    }
}

private fun codes(samples: List<LidSample>): String =
    samples.map { it.value }.distinct().takeLast(8).joinToString(",") { "%02X".format(it) }.ifEmpty { "-" }
