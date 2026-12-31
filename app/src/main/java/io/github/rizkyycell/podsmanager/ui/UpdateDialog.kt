package io.github.rizkyycell.podsmanager.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.rizkyycell.podsmanager.core.tr
import io.github.rizkyycell.podsmanager.update.Release
import io.github.rizkyycell.podsmanager.update.UpdateState
import io.github.rizkyycell.podsmanager.update.Updater

@Composable
fun UpdateDialog() {
    val state by Updater.state.collectAsStateWithLifecycle()
    val dismissed by Updater.dismissed.collectAsStateWithLifecycle()
    val current = state
    val release: Release = when (current) {
        is UpdateState.Available -> current.release
        is UpdateState.Downloading -> current.release
        is UpdateState.Installing -> current.release
        is UpdateState.Failed -> current.release
        else -> null
    } ?: return
    val working = current is UpdateState.Downloading || current is UpdateState.Installing
    if (dismissed == release.version && !working) return

    val context = LocalContext.current
    val palette = LocalPalette.current
    val shape = RoundedCornerShape(28.dp)
    val close = { Updater.dismissed.value = release.version }
    Dialog(onDismissRequest = { if (!working) close() }) {
        Column(
            Modifier
                .fillMaxWidth()
                .popIn()
                .clip(shape)
                .background(palette.bar.copy(alpha = 1f))
                .border(1.dp, palette.line, shape)
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(tr("Update tersedia"), color = palette.text, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            Text(
                tr("Versi {0}", release.version) + " · ${"%.1f".format(release.size / 1_048_576f)} MB",
                color = palette.muted,
                fontSize = 14.sp,
            )
            if (release.notes.isNotEmpty()) {
                Text(
                    release.notes,
                    color = palette.text,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    modifier = Modifier.heightIn(max = 220.dp).verticalScroll(rememberScrollState()),
                )
            }
            when (current) {
                is UpdateState.Downloading -> {
                    LinearProgressIndicator(
                        progress = { current.progress },
                        modifier = Modifier.fillMaxWidth(),
                        color = palette.solid,
                        trackColor = palette.glass,
                    )
                    Text(tr("Mengunduh {0}%", (current.progress * 100).toInt()), color = palette.muted, fontSize = 14.sp)
                    TextButton(onClick = { Updater.cancel() }, modifier = Modifier.fillMaxWidth()) {
                        Text(tr("Batal"), color = palette.muted)
                    }
                }
                is UpdateState.Installing -> Text(tr("Memasang update"), color = palette.muted, fontSize = 14.sp)
                else -> {
                    if (current is UpdateState.Failed) {
                        Text(current.message, color = palette.text, fontSize = 14.sp)
                    }
                    val allowed = Updater.canInstall(context)
                    if (!allowed) {
                        Text(
                            tr("Izinkan pemasangan dari aplikasi ini sekali saja, lalu kembali ke sini."),
                            color = palette.muted,
                            fontSize = 14.sp,
                        )
                    }
                    Pill(if (current is UpdateState.Failed) "Coba lagi" else "Update", modifier = Modifier.fillMaxWidth()) {
                        if (Updater.canInstall(context)) Updater.install(context, release) else openInstallSettings(context)
                    }
                    TextButton(onClick = close, modifier = Modifier.fillMaxWidth()) {
                        Text(tr("Nanti"), color = palette.muted)
                    }
                }
            }
        }
    }
}
