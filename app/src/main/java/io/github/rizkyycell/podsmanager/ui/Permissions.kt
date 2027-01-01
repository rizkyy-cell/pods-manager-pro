package io.github.rizkyycell.podsmanager.ui

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.github.rizkyycell.podsmanager.R
import io.github.rizkyycell.podsmanager.data.Access
import io.github.rizkyycell.podsmanager.data.Prefs
import io.github.rizkyycell.podsmanager.service.PodsService
import io.github.rizkyycell.podsmanager.system.Pin

class PermissionStep(
    val title: String,
    val detail: String,
    @DrawableRes val icon: Int,
    val needed: Boolean,
    val done: Boolean,
    val action: String,
    val request: () -> Unit,
)

@Composable
fun permissionSteps(): List<PermissionStep> {
    val context = LocalContext.current
    var refresh by remember { mutableIntStateOf(0) }
    var asked by remember { mutableStateOf("") }
    var tiles by remember { mutableStateOf(false) }
    var started by remember { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        refresh++
        PodsService.sync(context)
        if (result.isNotEmpty() && result.values.none { it } && asked == result.keys.first()) openAppSettings(context)
        asked = result.keys.firstOrNull().orEmpty()
    }
    return remember(refresh, asked, tiles, started) {
        buildList {
            add(
                PermissionStep(
                    "Bluetooth",
                    "Untuk membaca baterai kiri, kanan, dan case. Tanpa ini aplikasi tidak bisa bekerja.",
                    R.drawable.ic_buds,
                    true,
                    Access.bluetooth(context),
                    "Izinkan",
                ) { launcher.launch(Access.bluetoothPermissions) },
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(
                    PermissionStep(
                        "Notifikasi",
                        "Menampilkan baterai di panel atas dan memberi tahu saat baterai lemah.",
                        R.drawable.ic_bell,
                        false,
                        Access.notifications(context),
                        "Izinkan",
                    ) { launcher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS)) },
                )
            }
            add(
                PermissionStep(
                    "Tampil di atas aplikasi lain",
                    "Supaya popup baterai bisa muncul saat case dibuka, walau kamu sedang di aplikasi lain.",
                    R.drawable.ic_popup,
                    false,
                    Access.overlay(context),
                    "Buka pengaturan",
                ) { openOverlaySettings(context) },
            )
            add(
                PermissionStep(
                    "Berjalan di latar",
                    "Supaya sistem tidak mematikan pemantauan baterai. Pilih izinkan atau tanpa batasan.",
                    R.drawable.ic_battery,
                    false,
                    Access.background(context),
                    "Izinkan",
                ) { openBatterySettings(context) },
            )
            if (AutoStart.needed) {
                add(
                    PermissionStep(
                        "Mulai otomatis",
                        AutoStart.guide,
                        R.drawable.ic_automatic,
                        false,
                        started,
                        "Buka",
                    ) {
                        started = true
                        AutoStart.open(context)
                    },
                )
            }
            add(
                PermissionStep(
                    "Lokasi",
                    "Menyimpan tempat terakhir TWS tersambung. Datanya hanya ada di HP ini.",
                    R.drawable.ic_location,
                    false,
                    Access.location(context),
                    "Izinkan",
                ) {
                    Prefs.update { it.copy(savePlace = true) }
                    launcher.launch(locationPermissions)
                },
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(
                    PermissionStep(
                        "Tombol Control Center",
                        "Android akan bertanya untuk tiap tombol: baterai, popup, dan suara latar.",
                        R.drawable.ic_tile,
                        false,
                        tiles,
                        "Tambahkan",
                    ) { Pin.tiles(context) { tiles = true } },
                )
            }
        }
    }
}

object AutoStart {
    private val maker = Build.MANUFACTURER.lowercase()
    private val transsion = maker in setOf("infinix", "tecno", "itel")
    private val xiaomi = maker in setOf("xiaomi", "redmi", "poco")
    private val other = maker in setOf("oppo", "realme", "vivo", "iqoo", "huawei", "honor", "asus", "oneplus")
    val needed = transsion || xiaomi || other

    val guide: String = when {
        transsion -> "Di Phone Master, cari Manajemen mulai otomatis di Toolbox atau Akselerasi. Kalau tidak ada, tambahkan ke Aplikasi terlindungi."
        xiaomi -> "Nyalakan Pods Manager Pro di daftar Mulai otomatis."
        else -> "Cari Mulai otomatis atau Aktivitas latar di info aplikasi, lalu izinkan."
    }

    fun open(context: Context) {
        val targets = when {
            transsion -> listOfNotNull(
                screen("com.transsion.phonemaster", "com.cyin.himgr.autostart.AutoStartActivity"),
                context.packageManager.getLaunchIntentForPackage("com.transsion.phonemaster"),
            )
            xiaomi -> listOf(screen("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"))
            else -> emptyList()
        }
        if (targets.none { runCatching { context.startActivity(it) }.isSuccess }) openAppSettings(context)
    }

    private fun screen(app: String, name: String): Intent = Intent().setComponent(ComponentName(app, name))
}

@Composable
fun PermissionsPage() {
    val steps = permissionSteps()
    listOf(true to "Wajib", false to "Pelengkap").forEach { (needed, title) ->
        Group(title, R.drawable.ic_shield) {
            steps.filter { it.needed == needed }.forEach { step ->
                ActionRow(
                    step.title,
                    step.detail,
                    if (step.done) "Aktif" else step.action,
                    enabled = !step.done,
                    icon = step.icon,
                    onClick = step.request,
                )
            }
        }
    }
    Group("Diminta saat fiturnya dipakai", R.drawable.ic_help) {
        InfoRow("Mikrofon", "Mikrofon HP ke TWS")
        InfoRow("Jangan Ganggu", "Bisukan notifikasi")
        InfoRow("Akses notifikasi", "Bacakan, tombol, musik")
    }
}
