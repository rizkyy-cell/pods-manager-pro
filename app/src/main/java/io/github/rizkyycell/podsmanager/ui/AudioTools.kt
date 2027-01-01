package io.github.rizkyycell.podsmanager.ui

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.rizkyycell.podsmanager.R
import io.github.rizkyycell.podsmanager.core.tr
import io.github.rizkyycell.podsmanager.service.EarTest
import io.github.rizkyycell.podsmanager.service.FindSide
import io.github.rizkyycell.podsmanager.service.MicPhase
import io.github.rizkyycell.podsmanager.service.MicResult
import io.github.rizkyycell.podsmanager.service.MicTest

private enum class Hearing(val label: String) { CLEAR("Jernih"), BROKEN("Pecah"), QUIET("Pelan") }

@Composable
fun HealthGroup() {
    val context = LocalContext.current
    val sweep by EarTest.frequency.collectAsStateWithLifecycle()
    var left by remember { mutableStateOf<Hearing?>(null) }
    var right by remember { mutableStateOf<Hearing?>(null) }
    val check = { ready: Boolean ->
        if (!ready) Toast.makeText(context, tr("Sambungkan TWS atau headset dulu"), Toast.LENGTH_SHORT).show()
    }
    Group("Cek kesehatan earbud", R.drawable.ic_ear) {
        ActionRow(
            "Nada rendah ke tinggi",
            sweep?.let { "$it Hz" } ?: "Kiri dulu, lalu kanan",
            if (sweep == null) "Mulai" else "Hentikan",
        ) { if (sweep == null) check(EarTest.sweep(context)) else EarTest.stop() }
        listOf("Nada rendah" to 80, "Nada sedang" to 1_000, "Nada tinggi" to 8_000).forEach { (title, tone) ->
            ActionRow(title, "Kiri, lalu kanan", "Bunyikan") { check(EarTest.compare(context, tone)) }
        }
        Choice("Kiri terdengar", Hearing.entries.map { it to it.label }, left) { left = it }
        Choice("Kanan terdengar", Hearing.entries.map { it to it.label }, right) { right = it }
        if (left != null && right != null) {
            Note(
                when {
                    left == Hearing.BROKEN || right == Hearing.BROKEN ->
                        "Kecilkan volume lalu ulangi. Kalau tetap pecah, speaker earbud mungkin rusak."
                    left == Hearing.QUIET || right == Hearing.QUIET ->
                        "Bersihkan saringan earbud yang pelan, lalu ulangi. Cek juga keseimbangan kiri dan kanan di equalizer."
                    else -> "Kedua sisi terdengar baik."
                },
            )
        }
    }
    Note("Hasilnya dari pendengaranmu, aplikasi tidak bisa mengukur kerusakan. Mulai dari volume kecil.")
}

@Composable
fun MicGroup() {
    val context = LocalContext.current
    val palette = LocalPalette.current
    val state by MicTest.state.collectAsStateWithLifecycle()
    val level by animateFloatAsState(state.level.coerceIn(0f, 1f), label = "mic")
    val start = {
        if (!MicTest.record(context.applicationContext)) {
            Toast.makeText(context, tr("TWS harus tersambung ke HP"), Toast.LENGTH_SHORT).show()
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) start() else openAppSettings(context)
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { MicTest.stop() }
    DisposableEffect(Unit) { onDispose { MicTest.clear() } }
    val busy = state.phase != MicPhase.IDLE
    val heard = state.result in listOf(MicResult.GOOD, MicResult.PHONE, MicResult.QUIET)
    Group("Tes mic TWS", R.drawable.ic_mic) {
        ActionRow(
            when (state.phase) {
                MicPhase.CONNECTING -> "Menyambungkan mic TWS"
                MicPhase.RECORDING -> "Bicara sekarang"
                MicPhase.PLAYING -> "Sedang diputar"
                MicPhase.IDLE -> "Rekam 6 detik"
            },
            "Musik berhenti sebentar selama merekam",
            if (busy) "Hentikan" else "Mulai",
        ) {
            when {
                busy -> MicTest.stop()
                ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                    PackageManager.PERMISSION_GRANTED -> start()
                else -> permission.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
        if (state.phase == MicPhase.RECORDING) {
            Box(Modifier.fillMaxWidth().padding(vertical = 10.dp).height(8.dp).clip(CircleShape).background(palette.glass)) {
                Box(Modifier.fillMaxWidth(level).fillMaxHeight().clip(CircleShape).background(palette.accent))
            }
        }
        if (state.result != MicResult.NONE) {
            InfoRow(
                "Hasil",
                when (state.result) {
                    MicResult.GOOD -> "Mic TWS berfungsi"
                    MicResult.QUIET -> "Suara terlalu pelan"
                    MicResult.PHONE -> "Yang terpakai mic HP"
                    else -> "Mic tidak terbaca"
                },
            )
        }
        if (heard && !busy) {
            ActionRow("Dengarkan rekaman asli", null, "Putar") { MicTest.play(false) }
            ActionRow("Dengarkan tanpa bising", "Bising dikurangi aplikasi", "Putar") { MicTest.play(true) }
        }
    }
    Note("Rekaman hanya ada di memori dan hilang saat keluar dari halaman ini. Mic TWS lewat Bluetooth biasanya mono.")
}
