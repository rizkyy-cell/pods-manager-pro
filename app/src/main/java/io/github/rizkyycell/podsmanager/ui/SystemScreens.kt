package io.github.rizkyycell.podsmanager.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import io.github.rizkyycell.podsmanager.data.Access

fun startupPermissions(): Array<String> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Access.bluetoothPermissions + Manifest.permission.POST_NOTIFICATIONS
    } else {
        Access.bluetoothPermissions
    }

fun openAppSettings(context: Context) = open(context, Settings.ACTION_APPLICATION_DETAILS_SETTINGS)

fun openOverlaySettings(context: Context) = open(context, Settings.ACTION_MANAGE_OVERLAY_PERMISSION)

fun openInstallSettings(context: Context) = open(context, Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES)

@SuppressLint("BatteryLife")
fun openBatterySettings(context: Context) = open(context, Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)

private fun open(context: Context, action: String) {
    val target = Uri.parse("package:${context.packageName}")
    runCatching { context.startActivity(Intent(action, target)) }
        .onFailure { runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS)) } }
}
