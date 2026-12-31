package io.github.rizkyycell.podsmanager.ui

import android.content.Intent
import android.media.AudioManager
import android.provider.Settings
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.rizkyycell.podsmanager.R
import io.github.rizkyycell.podsmanager.core.tr
import io.github.rizkyycell.podsmanager.data.Apps
import io.github.rizkyycell.podsmanager.data.MediaHub
import io.github.rizkyycell.podsmanager.data.Prefs

@Composable
fun PlayerCard() {
    val context = LocalContext.current
    val palette = LocalPalette.current
    val now by MediaHub.now.collectAsStateWithLifecycle()
    val playing = now ?: return
    val audio = remember { context.getSystemService(AudioManager::class.java) }
    val shape = RoundedCornerShape(24.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .appear()
            .clip(shape)
            .background(palette.glass)
            .border(1.dp, palette.line, shape)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(54.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(palette.glass)
                .pressable {
                    context.packageManager.getLaunchIntentForPackage(playing.app)?.let { context.startActivity(it) }
                },
            contentAlignment = Alignment.Center,
        ) {
            val cover = playing.cover
            if (cover != null) {
                Image(cover.asImageBitmap(), tr("Sampul lagu"), Modifier.size(54.dp), contentScale = ContentScale.Crop)
            } else {
                Icon(painterResource(R.drawable.ic_music), null, Modifier.size(24.dp), palette.muted)
            }
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            val label = remember(playing.app) { Apps.label(context, playing.app) }
            Text(playing.title.ifEmpty { label }, color = palette.text, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                playing.artist.ifEmpty { label },
                color = palette.muted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        RoundButton(R.drawable.ic_previous, "Lagu sebelumnya") { MediaHub.previous(audio) }
        RoundButton(if (playing.playing) R.drawable.ic_pause else R.drawable.ic_play, "Putar atau jeda") { MediaHub.toggle(audio) }
        RoundButton(R.drawable.ic_next, "Lagu berikutnya") { MediaHub.next(audio) }
    }
}

@Composable
fun RoundButton(@DrawableRes icon: Int, name: String, onClick: () -> Unit) {
    Box(
        Modifier.size(42.dp).pressable(onClick).clip(CircleShape).semantics { contentDescription = tr(name) },
        contentAlignment = Alignment.Center,
    ) { Icon(painterResource(icon), null, Modifier.size(22.dp), LocalPalette.current.text) }
}

@Composable
fun NotificationAccessRow(reason: String) {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(MediaHub.allowed(context)) }
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
        allowed = MediaHub.allowed(context)
        if (allowed) MediaHub.start(context)
    }
    if (allowed) return
    ActionRow("Akses notifikasi", reason, "Izinkan", icon = R.drawable.ic_shield) {
        runCatching { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
    }
}
