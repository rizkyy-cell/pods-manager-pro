package io.github.rizkyycell.podsmanager.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.rizkyycell.podsmanager.R
import io.github.rizkyycell.podsmanager.core.ButtonAction
import io.github.rizkyycell.podsmanager.core.ButtonMap
import io.github.rizkyycell.podsmanager.core.PodButton
import io.github.rizkyycell.podsmanager.core.tr
import io.github.rizkyycell.podsmanager.data.MediaHub
import io.github.rizkyycell.podsmanager.data.PodsRepository
import io.github.rizkyycell.podsmanager.data.Prefs
import io.github.rizkyycell.podsmanager.service.ButtonRemap

@Composable
fun ButtonsPage() {
    val context = LocalContext.current
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    val actions = remember(settings.buttonMap) { ButtonMap.decode(settings.buttonMap) }
    var choosing by remember { mutableStateOf<PodButton?>(null) }
    DisposableEffect(Unit) { onDispose { ButtonRemap.testing.value = false } }
    TestGroup()
    Group("Ubah fungsi tombol", R.drawable.ic_button) {
        SwitchRow("Aktifkan", "Bekerja saat musik sedang diputar", settings.buttonsOn) { value ->
            Prefs.update { it.copy(buttonsOn = value) }
            if (value) MediaHub.start(context)
        }
        if (settings.buttonsOn) {
            NotificationAccessRow("Untuk mengetahui musik sedang diputar")
            PodButton.entries.forEach { button ->
                ActionRow(button.label, button.detail, (actions[button] ?: ButtonAction.DEFAULT).label) { choosing = button }
            }
        }
    }
    Note(
        "TWS sendiri yang menghitung ketukan lalu mengirim perintahnya. Tekan lama dan mode ANC ditangani TWS, jadi tidak bisa diubah dari aplikasi. Kalau musik terasa aneh, matikan fitur ini.",
    )
    choosing?.let { button ->
        ActionDialog(button, actions[button] ?: ButtonAction.DEFAULT, { choosing = null }) { action ->
            Prefs.update { it.copy(buttonMap = ButtonMap.encode(actions + (button to action))) }
            choosing = null
        }
    }
}

@Composable
private fun TestGroup() {
    val palette = LocalPalette.current
    val state by PodsRepository.state.collectAsStateWithLifecycle()
    val testing by ButtonRemap.testing.collectAsStateWithLifecycle()
    val last by ButtonRemap.last.collectAsStateWithLifecycle()
    val bump = remember { Animatable(1f) }
    LaunchedEffect(last) {
        if (testing && last != null) {
            bump.snapTo(1.25f)
            bump.animateTo(1f, spring(dampingRatio = 0.4f))
        }
    }
    Group("Tes tombol", R.drawable.ic_ear) {
        if (testing) {
            Column(Modifier.fillMaxWidth().padding(vertical = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    painterResource(R.drawable.ic_button),
                    null,
                    Modifier.size(54.dp).graphicsLayer {
                        scaleX = bump.value
                        scaleY = bump.value
                    },
                    palette.text,
                )
                Text(
                    tr(last?.button?.label ?: "Ketuk TWS sekarang"),
                    color = palette.text,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 10.dp),
                )
                Text(last?.let { tr("Diterima {0} kali", it.count) } ?: tr("Coba 1x, 2x, lalu 3x"), color = palette.muted, fontSize = 13.sp)
            }
        }
        ActionRow(
            if (testing) "Sedang mendengarkan" else "Cek perintah dari TWS",
            "Musik tidak ikut berubah selama tes",
            if (testing) "Selesai" else "Mulai",
            enabled = state.connected || testing,
        ) {
            ButtonRemap.last.value = null
            ButtonRemap.testing.value = !testing
        }
    }
}

@Composable
private fun ActionDialog(button: PodButton, selected: ButtonAction, onClose: () -> Unit, onPick: (ButtonAction) -> Unit) {
    val palette = LocalPalette.current
    AlertDialog(
        modifier = Modifier.popIn(),
        onDismissRequest = onClose,
        title = { Text(tr(button.label)) },
        confirmButton = { TextButton(onClick = onClose) { Text(tr("Tutup")) } },
        text = {
            LazyColumn(Modifier.heightIn(max = 420.dp)) {
                items(ButtonAction.entries) { action ->
                    Row(
                        Modifier.fillMaxWidth().clickable { onPick(action) }.padding(vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(tr(action.label), color = palette.text, fontSize = 16.sp, modifier = Modifier.weight(1f))
                        if (action == selected) {
                            Icon(painterResource(R.drawable.ic_check), tr("Dipilih"), Modifier.size(20.dp), palette.accent)
                        }
                    }
                }
            }
        },
    )
}
