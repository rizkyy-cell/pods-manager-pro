package io.github.rizkyycell.podsmanager.camera

import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import io.github.rizkyycell.podsmanager.ui.Pill

@Composable
fun CameraScreen(
    controller: LifecycleCameraController,
    granted: Boolean,
    timer: Int,
    countdown: Int,
    flash: Boolean,
    saving: Boolean,
    hasPhoto: Boolean,
    onPermission: () -> Unit,
    onShoot: () -> Unit,
    onTimer: () -> Unit,
    onFlash: () -> Unit,
    onSwitch: () -> Unit,
    onOpenPhoto: () -> Unit,
    onClose: () -> Unit,
) {
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (granted) {
            AndroidView(
                factory = { context -> PreviewView(context).also { it.controller = controller } },
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Column(
                Modifier.align(Alignment.Center).padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text("Izin kamera diperlukan", color = Color.White, fontSize = 18.sp)
                Pill("Izinkan", onClick = onPermission)
            }
        }
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Glass("Tutup", onClose)
            Glass(if (timer == 0) "Timer mati" else "Timer $timer dtk", onTimer)
            Glass(if (flash) "Flash nyala" else "Flash mati", onFlash)
        }
        if (countdown > 0) {
            Text("$countdown", color = Color.White, fontSize = 110.sp, modifier = Modifier.align(Alignment.Center))
        }
        if (granted) {
            Column(
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    "Tekan TWS seperti jeda musik, atau tombol volume",
                    color = Color.White,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0x99000000))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                )
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.widthIn(min = 84.dp)) { if (hasPhoto) Glass("Lihat", onOpenPhoto) }
                    Box(
                        Modifier
                            .size(76.dp)
                            .clip(CircleShape)
                            .border(4.dp, Color.White, CircleShape)
                            .clickable(enabled = !saving, role = Role.Button, onClick = onShoot)
                            .semantics { contentDescription = "Ambil foto" }
                            .padding(9.dp)
                            .clip(CircleShape)
                            .background(if (saving) Color.Gray else Color.White),
                    )
                    Box(Modifier.widthIn(min = 84.dp), contentAlignment = Alignment.CenterEnd) { Glass("Balik", onSwitch) }
                }
            }
        }
    }
}

@Composable
private fun Glass(label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .heightIn(min = 44.dp)
            .clip(CircleShape)
            .background(Color(0x99000000))
            .border(1.dp, Color(0x33FFFFFF), CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = Color.White, fontSize = 14.sp)
    }
}
