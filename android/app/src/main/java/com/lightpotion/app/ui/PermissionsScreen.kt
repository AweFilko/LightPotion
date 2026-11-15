package com.lightpotion.app.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.lightpotion.app.ui.theme.Faded
import com.lightpotion.app.ui.theme.Lavender

/**
 * Checklist of everything the app needs. Each row opens the matching
 * system dialog or settings screen.
 */
@Composable
fun PermissionsScreen(
    status: SetupStatus,
    onRefresh: () -> Unit,
    onContinue: () -> Unit,
) {
    val context = LocalContext.current

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { onRefresh() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp),
    ) {
        Text(
            text = "Before the potion can glow",
            style = MaterialTheme.typography.headlineMedium,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "The app only reads each notification's category. " +
                "Its text never leaves your phone.",
            style = MaterialTheme.typography.bodyMedium,
            color = Faded,
        )
        Spacer(Modifier.height(24.dp))

        SetupRow(
            title = "Bluetooth",
            description = "Find and stay connected to the potion.",
            granted = status.bluetoothGranted,
            actionLabel = "Allow",
            onClick = {
                permissionLauncher.launch(
                    if (Build.VERSION.SDK_INT >= 31) {
                        arrayOf(
                            Manifest.permission.BLUETOOTH_SCAN,
                            Manifest.permission.BLUETOOTH_CONNECT,
                        )
                    } else {
                        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
                    }
                )
            },
        )
        SetupRow(
            title = "App notifications",
            description = "Show the small notice that keeps the link alive.",
            granted = status.notificationsGranted,
            actionLabel = "Allow",
            onClick = {
                if (Build.VERSION.SDK_INT >= 33) {
                    permissionLauncher.launch(
                        arrayOf(Manifest.permission.POST_NOTIFICATIONS)
                    )
                }
            },
        )
        SetupRow(
            title = "Notification access",
            description = "Let the app see when a notification arrives. " +
                "Turn on Light Potion in the list.",
            granted = status.listenerEnabled,
            actionLabel = "Open settings",
            onClick = {
                context.startActivity(
                    Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                )
            },
        )
        SetupRow(
            title = "Ignore battery optimisation",
            description = "Keeps the connection alive in the background. Recommended.",
            granted = status.batteryExempt,
            optional = true,
            actionLabel = "Allow",
            onClick = {
                runCatching {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                            Uri.parse("package:${context.packageName}"),
                        )
                    )
                }.onFailure {
                    context.startActivity(
                        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                    )
                }
            },
        )

        Spacer(Modifier.height(24.dp))
        Button(
            onClick = onContinue,
            enabled = status.requiredGranted,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Continue")
        }
    }
}

@Composable
private fun SetupRow(
    title: String,
    description: String,
    granted: Boolean,
    actionLabel: String,
    onClick: () -> Unit,
    optional: Boolean = false,
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    if (optional) {
                        Spacer(Modifier.size(8.dp))
                        Text(
                            "OPTIONAL",
                            style = MaterialTheme.typography.labelSmall,
                            color = Faded,
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Faded,
                )
            }
            Spacer(Modifier.size(12.dp))
            if (granted) {
                Icon(
                    Icons.Default.CheckCircle,
                    contentDescription = "Granted",
                    tint = Lavender,
                    modifier = Modifier.size(28.dp),
                )
            } else {
                TextButton(onClick = onClick) { Text(actionLabel) }
            }
        }
    }
}
