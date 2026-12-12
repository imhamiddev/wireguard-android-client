package com.imhamiddev.wgclient.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import com.imhamiddev.wgclient.data.DataUnit
import com.imhamiddev.wgclient.vpn.Status
import kotlinx.coroutines.delay
import kotlin.math.max

/** Fade + rise entrance, staggered by list index. */
fun Modifier.staggeredEnter(index: Int): Modifier = composed {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(index * 45L)
        a.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
    }
    graphicsLayer {
        alpha = a.value
        translationY = (1f - a.value) * 36.dp.toPx()
    }
}

@Composable
fun ConnectButton(status: Status, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val haptic = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.9f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "press",
    )
    val connected = status == Status.CONNECTED
    val busy = status == Status.CONNECTING || status == Status.DISCONNECTING
    val primary = MaterialTheme.colorScheme.primary
    val container by animateColorAsState(
        if (connected) primary else MaterialTheme.colorScheme.surfaceVariant, tween(500), label = "bg",
    )
    val content by animateColorAsState(
        if (connected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        tween(500), label = "fg",
    )
    val inf = rememberInfiniteTransition(label = "inf")
    val pulse by inf.animateFloat(
        0f, 1f, infiniteRepeatable(tween(2000, easing = LinearOutSlowInEasing)), label = "pulse",
    )
    val spin by inf.animateFloat(
        0f, 360f, infiniteRepeatable(tween(1100, easing = LinearEasing)), label = "spin",
    )

    Box(modifier.size(210.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val outer = size.minDimension / 2
            val base = outer * 0.6f
            if (connected || busy) {
                val r = base + (outer - base) * pulse
                drawCircle(primary.copy(alpha = (1f - pulse) * 0.32f), radius = r)
            }
            if (busy) {
                val ringR = base + 12.dp.toPx()
                drawArc(
                    color = primary,
                    startAngle = spin,
                    sweepAngle = 100f,
                    useCenter = false,
                    topLeft = Offset(center.x - ringR, center.y - ringR),
                    size = Size(ringR * 2, ringR * 2),
                    style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round),
                )
            }
        }
        Box(
            Modifier
                .size(126.dp)
                .scale(scale)
                .clip(CircleShape)
                .background(container)
                .clickable(interactionSource = interaction, indication = null, enabled = !busy) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onClick()
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null, tint = content, modifier = Modifier.size(54.dp))
        }
    }
}

@Composable
fun Sparkline(down: List<Long>, up: List<Long>, downColor: Color, upColor: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val n = down.size
        if (n < 2) return@Canvas
        val maxV = max(1L, max(down.max(), up.max())).toFloat()
        val stepX = size.width / (n - 1)
        fun yOf(v: Long) = size.height - (v / maxV) * size.height * 0.88f - 2.dp.toPx()
        fun line(data: List<Long>): Path = Path().apply {
            moveTo(0f, yOf(data[0]))
            for (i in 1 until n) {
                val x0 = (i - 1) * stepX
                val x1 = i * stepX
                val mx = (x0 + x1) / 2
                cubicTo(mx, yOf(data[i - 1]), mx, yOf(data[i]), x1, yOf(data[i]))
            }
        }
        val dp = line(down)
        val fill = Path().apply {
            addPath(dp)
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
        drawPath(fill, Brush.verticalGradient(listOf(downColor.copy(alpha = 0.28f), Color.Transparent)))
        drawPath(dp, downColor, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
        drawPath(line(up), upColor, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
    }
}

@Composable
fun QuotaEditor(
    amount: String,
    onAmount: (String) -> Unit,
    unit: DataUnit,
    onUnit: (DataUnit) -> Unit,
    enabled: Boolean = true,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = amount,
            onValueChange = onAmount,
            label = { Text(stringResource(com.imhamiddev.wgclient.R.string.amount)) },
            singleLine = true,
            enabled = enabled,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
        )
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            DataUnit.entries.forEachIndexed { i, u ->
                SegmentedButton(
                    selected = unit == u,
                    onClick = { onUnit(u) },
                    enabled = enabled,
                    shape = SegmentedButtonDefaults.itemShape(i, DataUnit.entries.size),
                ) { Text(stringResource(u.labelRes)) }
            }
        }
    }
}

@Composable
fun SpeedLabel(text: String, color: Color, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}
