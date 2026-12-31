package io.github.rizkyycell.podsmanager.service

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.os.Handler
import android.os.SystemClock
import io.github.rizkyycell.podsmanager.core.ProximityParser
import io.github.rizkyycell.podsmanager.data.PodsRepository
import io.github.rizkyycell.podsmanager.data.ServiceStatus

@SuppressLint("MissingPermission")
class PodsScanner(
    private val adapter: BluetoothAdapter,
    private val handler: Handler,
    private val onBeacon: (address: String, rssi: Int, data: ByteArray) -> Unit,
) {
    private var wanted: Int? = null
    private var active: Int? = null
    private var startedAt = -MIN_RESTART
    private val applyTask = Runnable { apply() }
    private val renewTask = Runnable { renew() }

    private val callback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) = deliver(result)

        override fun onBatchScanResults(results: List<ScanResult>) = results.forEach { deliver(it) }

        override fun onScanFailed(errorCode: Int) {
            ServiceStatus.scanError = "kode $errorCode"
            PodsRepository.log("scan gagal, kode $errorCode")
            active = null
            handler.removeCallbacks(applyTask)
            handler.postDelayed(applyTask, RETRY_DELAY)
        }
    }

    fun setMode(mode: Int?) {
        wanted = mode
        apply()
    }

    fun forget() {
        active = null
    }

    private fun deliver(result: ScanResult) {
        val data = result.scanRecord?.getManufacturerSpecificData(ProximityParser.COMPANY_ID) ?: return
        onBeacon(result.device.address, result.rssi, data)
    }

    private fun apply() {
        handler.removeCallbacks(applyTask)
        val mode = wanted
        if (mode == active) return
        if (mode == null) {
            stop()
            return
        }
        val wait = startedAt + MIN_RESTART - SystemClock.elapsedRealtime()
        if (wait > 0) {
            handler.postDelayed(applyTask, wait)
            return
        }
        stop()
        val scanner = adapter.bluetoothLeScanner ?: return
        val mask = byteArrayOf(0xFF.toByte())
        val filter = ScanFilter.Builder()
            .setManufacturerData(ProximityParser.COMPANY_ID, byteArrayOf(ProximityParser.MESSAGE_TYPE.toByte()), mask)
            .build()
        val settings = ScanSettings.Builder().setScanMode(mode).setReportDelay(0).build()
        startedAt = SystemClock.elapsedRealtime()
        runCatching { scanner.startScan(listOf(filter), settings, callback) }
            .onSuccess {
                active = mode
                ServiceStatus.scanError = null
                handler.postDelayed(renewTask, RENEW_EVERY)
            }
            .onFailure {
                ServiceStatus.scanError = it.message
                PodsRepository.log("scan ditolak: ${it.message}")
            }
    }

    private fun renew() {
        stop()
        apply()
    }

    private fun stop() {
        handler.removeCallbacks(renewTask)
        if (active != null) runCatching { adapter.bluetoothLeScanner?.stopScan(callback) }
        active = null
    }

    private companion object {
        const val MIN_RESTART = 7_000L
        const val RETRY_DELAY = 15_000L
        const val RENEW_EVERY = 270_000L
    }
}
