package com.lightpotion.app.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationManagerCompat
import com.lightpotion.app.ble.BleConnectionManager

/** Snapshot of everything the app needs the user to grant. */
data class SetupStatus(
    val bluetoothGranted: Boolean,
    val notificationsGranted: Boolean,
    val listenerEnabled: Boolean,
    val batteryExempt: Boolean,
) {
    /** Battery exemption is recommended but optional. */
    val requiredGranted: Boolean
        get() = bluetoothGranted && notificationsGranted && listenerEnabled
}

fun readSetupStatus(context: Context): SetupStatus = SetupStatus(
    bluetoothGranted = BleConnectionManager.hasBlePermissions(context),
    notificationsGranted = if (Build.VERSION.SDK_INT >= 33) {
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    } else {
        true
    },
    listenerEnabled = NotificationManagerCompat
        .getEnabledListenerPackages(context)
        .contains(context.packageName),
    batteryExempt = context.getSystemService(PowerManager::class.java)
        ?.isIgnoringBatteryOptimizations(context.packageName) == true,
)
