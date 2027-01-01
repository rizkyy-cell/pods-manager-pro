package io.github.rizkyycell.podsmanager.service

import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.rizkyycell.podsmanager.data.ServiceStatus

class StartReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> PodsService.sync(context)
            BluetoothDevice.ACTION_ACL_CONNECTED, Revive.ACTION -> if (!ServiceStatus.running) PodsService.sync(context)
        }
    }
}
