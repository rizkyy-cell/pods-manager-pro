package io.github.rizkyycell.podsmanager.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.rizkyycell.podsmanager.R

private enum class Tab(val label: String, @DrawableRes val icon: Int) {
    HOME("Beranda", R.drawable.ic_home),
    CONTROL("Kontrol", R.drawable.ic_control),
    LOOK("Tampilan", R.drawable.ic_theme),
    SETTINGS("Pengaturan", R.drawable.ic_tune),
}

@Composable
fun AppScreen() {
    val palette = LocalPalette.current
    var index by rememberSaveable { mutableIntStateOf(0) }
    val tab = Tab.entries[index]
    val labelSize = with(LocalDensity.current) { 12.dp.toSp() }
    Box(
        Modifier
            .fillMaxSize()
            .background(palette.background)
            .drawBehind {
                fun glow(center: Offset, radius: Float) = drawCircle(
                    Brush.radialGradient(listOf(palette.glow.copy(alpha = 0.75f), Color.Transparent), center, radius),
                    radius,
                    center,
                )
                glow(Offset(size.width * 0.95f, size.height * 0.16f), size.width * 0.65f)
                glow(Offset(0f, size.height * 0.72f), size.width * 0.6f)
            },
    ) {
        key(tab) {
            Column(
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp),
            ) {
                when (tab) {
                    Tab.HOME -> HomeTab()
                    Tab.CONTROL -> ControlTab()
                    Tab.LOOK -> LookTab()
                    Tab.SETTINGS -> SettingsTab()
                }
            }
        }
        Row(
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 14.dp)
                .fillMaxWidth()
                .clip(CircleShape)
                .background(palette.bar)
                .border(1.dp, palette.line, CircleShape)
                .padding(6.dp)
                .selectableGroup(),
        ) {
            Tab.entries.forEachIndexed { position, item ->
                val active = position == index
                Column(
                    Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .selectable(active, role = Role.Tab, onClick = { index = position })
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val tint = if (active) palette.text else palette.muted
                    Icon(painterResource(item.icon), null, Modifier.size(22.dp), tint)
                    Text(item.label, color = tint, fontSize = labelSize, maxLines = 1, softWrap = false)
                }
            }
        }
        UpdateDialog()
    }
}
