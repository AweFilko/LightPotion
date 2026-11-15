package com.lightpotion.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.lightpotion.app.service.ConnectionService
import com.lightpotion.app.ui.HomeScreen
import com.lightpotion.app.ui.PermissionsScreen
import com.lightpotion.app.ui.readSetupStatus
import com.lightpotion.app.ui.theme.LightPotionTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LightPotionTheme {
                Surface(Modifier.fillMaxSize()) {
                    AppRoot()
                }
            }
        }
    }
}

@Composable
private fun AppRoot() {
    val context = LocalContext.current
    var status by remember { mutableStateOf(readSetupStatus(context)) }
    var showSetup by rememberSaveable {
        mutableStateOf(!readSetupStatus(context).requiredGranted)
    }

    // Re-check after returning from system dialogs and settings screens.
    LifecycleResumeEffect(Unit) {
        status = readSetupStatus(context)
        onPauseOrDispose { }
    }

    // Keep the connection service running once Bluetooth is allowed.
    LaunchedEffect(status.bluetoothGranted) {
        if (status.bluetoothGranted) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, ConnectionService::class.java),
            )
        }
    }

    BackHandler(enabled = showSetup && status.requiredGranted) {
        showSetup = false
    }

    val content = Modifier
        .fillMaxSize()
        .safeDrawingPadding()
    if (showSetup) {
        androidx.compose.foundation.layout.Box(content) {
            PermissionsScreen(
                status = status,
                onRefresh = { status = readSetupStatus(context) },
                onContinue = { showSetup = false },
            )
        }
    } else {
        androidx.compose.foundation.layout.Box(content) {
            HomeScreen(onOpenSetup = { showSetup = true })
        }
    }
}
