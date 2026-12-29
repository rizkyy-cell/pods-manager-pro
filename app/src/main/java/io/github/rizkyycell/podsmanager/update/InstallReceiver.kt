package io.github.rizkyycell.podsmanager.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import androidx.core.content.IntentCompat

class InstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
                if (confirm == null) {
                    Updater.onInstallFailed("Layar instal tidak bisa dibuka")
                } else {
                    runCatching { context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                        .onFailure { Updater.onInstallFailed("Layar instal tidak bisa dibuka") }
                }
            }
            PackageInstaller.STATUS_SUCCESS -> Unit
            PackageInstaller.STATUS_FAILURE_ABORTED -> Updater.onInstallCancelled()
            PackageInstaller.STATUS_FAILURE_CONFLICT, PackageInstaller.STATUS_FAILURE_INCOMPATIBLE ->
                Updater.onInstallFailed("Tanda tangan aplikasi berbeda, pasang ulang manual")
            PackageInstaller.STATUS_FAILURE_STORAGE -> Updater.onInstallFailed("Penyimpanan penuh")
            else -> Updater.onInstallFailed("Pemasangan gagal (kode $status)")
        }
    }
}
