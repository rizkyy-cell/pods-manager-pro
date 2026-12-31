package io.github.rizkyycell.podsmanager.ui

import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import io.github.rizkyycell.podsmanager.R
import io.github.rizkyycell.podsmanager.core.Devices
import io.github.rizkyycell.podsmanager.core.PodsReading
import io.github.rizkyycell.podsmanager.core.ProximityParser
import io.github.rizkyycell.podsmanager.core.tr
import io.github.rizkyycell.podsmanager.data.Access
import io.github.rizkyycell.podsmanager.data.PodsRepository
import kotlinx.coroutines.delay

private const val LIFE = 10_000L

private data class Nearby(val reading: PodsReading, val rssi: Int, val time: Long)

@SuppressLint("MissingPermission")
private fun scan(context: Context, onFound: (String, Nearby) -> Unit): (() -> Unit)? {
    if (!Access.bluetooth(context)) return null
    val scanner = context.getSystemService(BluetoothManager::class.java)?.adapter?.takeIf { it.isEnabled }?.bluetoothLeScanner ?: return null
    val callback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val data = result.scanRecord?.getManufacturerSpecificData(ProximityParser.COMPANY_ID) ?: return
            val reading = ProximityParser.parse(data) ?: return
            onFound(result.device.address, Nearby(reading, result.rssi, SystemClock.elapsedRealtime()))
        }

        override fun onScanFailed(errorCode: Int) = PodsRepository.log("scan sekitar gagal, kode $errorCode")
    }
    val filter = ScanFilter.Builder()
        .setManufacturerData(ProximityParser.COMPANY_ID, byteArrayOf(ProximityParser.MESSAGE_TYPE.toByte()), byteArrayOf(-1))
        .build()
    val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
    return runCatching {
        scanner.startScan(listOf(filter), settings, callback)
        val stop: () -> Unit = { runCatching { scanner.stopScan(callback) } }
        stop
    }.getOrNull()
}

@Composable
fun NearbyPage() {
    val context = LocalContext.current
    val found = remember { mutableStateMapOf<String, Nearby>() }
    var ready by remember { mutableStateOf(true) }
    DisposableEffect(Unit) {
        val stop = scan(context) { address, item ->
            val old = found[address]
            if (old == null || item.time - old.time > 700) found[address] = item
        }
        ready = stop != null
        onDispose { stop?.invoke() }
    }
    LaunchedEffect(Unit) {
        while (true) {
            delay(2_000)
            val now = SystemClock.elapsedRealtime()
            found.filterValues { now - it.time > LIFE }.keys.toList().forEach { found.remove(it) }
        }
    }
    Group("Di sekitar", R.drawable.ic_find) {
        if (!ready) {
            Note("Nyalakan Bluetooth dan izinkan Perangkat terdekat.")
        } else if (found.isEmpty()) {
            Note("Mencari. Buka case earbud di dekat HP.")
        }
        found.entries.sortedByDescending { it.value.rssi }.forEach { (_, item) ->
            val name = Devices.model(item.reading.model) ?: tr("Model tidak dikenal")
            InfoRow(name, levels(item.reading) + " · ${item.rssi} dBm")
        }
    }
    Note("Hanya earbud yang memancarkan sinyal gaya AirPods. Satu pasang bisa muncul dua kali karena kiri dan kanan memancar sendiri. TWS tiruan memakai nama model yang ditirunya.")
}

private fun levels(reading: PodsReading): String = listOf("L" to reading.left, "R" to reading.right, "C" to reading.case)
    .mapNotNull { (name, level) -> level.percent?.let { "$name $it%" } }
    .joinToString(" ")
    .ifEmpty { "–" }
