package com.lightpotion.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lightpotion.app.ble.BleConnectionManager
import com.lightpotion.app.ble.BleConnectionManager.ConnectionState
import com.lightpotion.app.notify.NotificationMapper
import com.lightpotion.app.ui.theme.Faded
import com.lightpotion.app.ui.theme.Lavender
import com.lightpotion.app.ui.theme.PotionBlue
import com.lightpotion.app.ui.theme.PotionGreen
import com.lightpotion.app.ui.theme.PotionWhite
import com.lightpotion.app.ui.theme.PotionYellow
import kotlin.math.sin

/** Colour of a category byte, mirroring the LED colours on the board. */
private fun categoryColor(category: Int): Color = when (category) {
    NotificationMapper.CATEGORY_CALL -> PotionGreen
    NotificationMapper.CATEGORY_MESSAGE -> PotionBlue
    NotificationMapper.CATEGORY_EMAIL -> PotionYellow
    else -> PotionWhite
}

@Composable
fun HomeScreen(onOpenSetup: () -> Unit) {
    val state by BleConnectionManager.connectionState.collectAsStateWithLifecycle()
    val lastSent by BleConnectionManager.lastSent.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                "Light Potion",
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onOpenSetup) {
                Icon(
                    Icons.Default.Settings,
                    contentDescription = "Setup",
                    tint = Faded,
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            PotionOrb(
                state = state,
                color = when {
                    state != ConnectionState.CONNECTED -> Lavender
                    lastSent != null -> categoryColor(lastSent!!.category)
                    else -> Lavender
                },
            )
            Spacer(Modifier.height(28.dp))
            Text(
                text = when (state) {
                    ConnectionState.DISCONNECTED -> "DISCONNECTED"
                    ConnectionState.SCANNING -> "SCANNING"
                    ConnectionState.CONNECTING -> "CONNECTING"
                    ConnectionState.CONNECTED -> "CONNECTED"
                },
                style = MaterialTheme.typography.labelSmall,
                color = Faded,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = lastSent?.let {
                    "Last sent · ${NotificationMapper.categoryName(it.category)}" +
                        if (it.urgency == NotificationMapper.URGENCY_HIGH) " (urgent)" else ""
                } ?: "Nothing sent yet",
                style = MaterialTheme.typography.bodyMedium,
            )
        }

        Text(
            "SEND A TEST",
            style = MaterialTheme.typography.labelSmall,
            color = Faded,
        )
        Spacer(Modifier.height(10.dp))
        val enabled = state == ConnectionState.CONNECTED
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TestButton("Call", PotionGreen, enabled, Modifier.weight(1f)) {
                BleConnectionManager.send(
                    NotificationMapper.CATEGORY_CALL,
                    NotificationMapper.URGENCY_HIGH,
                )
            }
            TestButton("Message", PotionBlue, enabled, Modifier.weight(1f)) {
                BleConnectionManager.send(
                    NotificationMapper.CATEGORY_MESSAGE,
                    NotificationMapper.URGENCY_NORMAL,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TestButton("Email", PotionYellow, enabled, Modifier.weight(1f)) {
                BleConnectionManager.send(
                    NotificationMapper.CATEGORY_EMAIL,
                    NotificationMapper.URGENCY_NORMAL,
                )
            }
            TestButton("Other", PotionWhite, enabled, Modifier.weight(1f)) {
                BleConnectionManager.send(
                    NotificationMapper.CATEGORY_OTHER,
                    NotificationMapper.URGENCY_NORMAL,
                )
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

/**
 * The glowing potion. Breathes while connected, glows faintly while
 * searching, and goes dark when the link is down.
 */
@Composable
private fun PotionOrb(state: ConnectionState, color: Color) {
    val glow by animateColorAsState(color, tween(600), label = "orbColor")

    val infinite = rememberInfiniteTransition(label = "orb")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(2400, easing = LinearEasing),
            RepeatMode.Restart,
        ),
        label = "phase",
    )

    val amplitude = when (state) {
        ConnectionState.CONNECTED -> 0.05f
        ConnectionState.SCANNING, ConnectionState.CONNECTING -> 0.025f
        ConnectionState.DISCONNECTED -> 0f
    }
    val haze = when (state) {
        ConnectionState.CONNECTED -> 0.45f
        ConnectionState.SCANNING, ConnectionState.CONNECTING -> 0.22f
        ConnectionState.DISCONNECTED -> 0.10f
    }

    Canvas(Modifier.size(230.dp)) {
        val radius = size.minDimension / 2f
        val breathe = 1f + amplitude *
            sin(phase * 2f * Math.PI.toFloat())
        val coreRadius = radius * 0.42f * breathe

        // outer haze
        drawCircle(
            brush = Brush.radialGradient(
                listOf(glow.copy(alpha = haze), Color.Transparent),
                center = center,
                radius = radius * breathe,
            ),
            radius = radius * breathe,
            center = center,
        )
        // liquid core
        drawCircle(
            brush = Brush.radialGradient(
                listOf(glow, glow.copy(alpha = 0.25f)),
                center = center + Offset(-coreRadius * 0.25f, -coreRadius * 0.3f),
                radius = coreRadius * 1.6f,
            ),
            radius = coreRadius,
            center = center,
        )
        // glass rim
        drawCircle(
            color = glow.copy(alpha = 0.7f),
            radius = coreRadius + 6.dp.toPx(),
            center = center,
            style = Stroke(width = 1.5.dp.toPx()),
        )
    }
}

@Composable
private fun TestButton(
    label: String,
    color: Color,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    OutlinedButton(onClick = onClick, enabled = enabled, modifier = modifier) {
        Box(
            Modifier
                .size(10.dp)
                .background(if (enabled) color else Faded, CircleShape)
        )
        Spacer(Modifier.size(8.dp))
        Text(label)
    }
}
