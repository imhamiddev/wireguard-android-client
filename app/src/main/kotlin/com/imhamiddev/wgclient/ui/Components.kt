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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.imhamiddev.wgclient.R
import com.imhamiddev.wgclient.data.DataUnit
import com.imhamiddev.wgclient.vpn.Status
import kotlinx.coroutines.delay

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

// ───────────────────────────── building blocks ─────────────────────────────

/** Round, dark "well" holding an icon — the icon button of the whole app. */
@Composable
fun IconWell(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentDescription: String? = null,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    container: Color = MaterialTheme.colorScheme.surfaceContainer,
    size: Dp = 44.dp,
    iconSize: Dp = 22.dp,
) {
    val base = modifier
        .size(size)
        .clip(CircleShape)
        .background(container)
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
    Box(
        if (onClick != null) base.clickable(onClick = onClick) else base,
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription, Modifier.size(iconSize), tint = tint)
    }
}

/** Centered title with an optional back button and trailing actions. */
@Composable
fun ScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    leading: @Composable () -> Unit = {},
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Box(modifier.fillMaxWidth().height(68.dp).padding(horizontal = 20.dp)) {
        Box(Modifier.align(Alignment.CenterStart)) {
            if (onBack != null) {
                IconWell(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    onClick = onBack,
                    contentDescription = stringResource(R.string.back),
                )
            } else {
                leading()
            }
        }
        Text(
            title,
            Modifier.align(Alignment.Center).padding(horizontal = 64.dp),
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            textAlign = TextAlign.Center,
        )
        Row(
            Modifier.align(Alignment.CenterEnd),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = trailing,
        )
    }
}

/** Rounded surface used for every grouped block. */
@Composable
fun WgCard(
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.large,
    container: Color = MaterialTheme.colorScheme.surfaceContainer,
    padding: Dp = 18.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(container)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(padding),
        content = content,
    )
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier.padding(start = 4.dp),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Pill-shaped segmented control: the selected segment is filled violet. */
@Composable
fun <T> Segmented(
    items: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val outer = RoundedCornerShape(20.dp)
    Row(
        modifier
            .fillMaxWidth()
            .clip(outer)
            .background(MaterialTheme.colorScheme.background)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, outer)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items.forEach { (value, label) ->
            val on = value == selected
            val bg by animateColorAsState(
                if (on) MaterialTheme.colorScheme.primary else Color.Transparent, tween(220), label = "seg-bg",
            )
            val fg by animateColorAsState(
                if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                tween(220), label = "seg-fg",
            )
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(bg)
                    .clickable(enabled = enabled) { onSelect(value) }
                    .padding(vertical = 11.dp, horizontal = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (enabled) fg else fg.copy(alpha = 0.4f),
                    maxLines = 2,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
fun WgField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    singleLine: Boolean = false,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    enabled: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    val labelSlot: (@Composable () -> Unit)? = if (label != null) ({ Text(label) }) else null
    val placeholderSlot: (@Composable () -> Unit)? = if (placeholder != null) ({ Text(placeholder) }) else null
    val fill = MaterialTheme.colorScheme.background
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        label = labelSlot,
        placeholder = placeholderSlot,
        leadingIcon = leadingIcon,
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        keyboardOptions = keyboardOptions,
        shape = RoundedCornerShape(18.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = fill,
            unfocusedContainerColor = fill,
            disabledContainerColor = fill,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            disabledBorderColor = MaterialTheme.colorScheme.outlineVariant,
            cursorColor = MaterialTheme.colorScheme.primary,
        ),
    )
}

@Composable
fun WgSwitch(checked: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    Switch(
        checked = checked,
        onCheckedChange = onChange,
        modifier = modifier,
        colors = SwitchDefaults.colors(
            checkedThumbColor = WgColors.Ink,
            checkedTrackColor = WgColors.Lime,
            checkedBorderColor = WgColors.Lime,
            uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
            uncheckedTrackColor = MaterialTheme.colorScheme.background,
            uncheckedBorderColor = MaterialTheme.colorScheme.outline,
        ),
    )
}

/** Four-bar signal indicator; level is 0..4. */
@Composable
fun SignalBars(level: Int, color: Color, modifier: Modifier = Modifier) {
    val off = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f)
    Canvas(modifier.size(18.dp, 14.dp)) {
        val bw = 3.dp.toPx()
        val gap = (size.width - bw * 4) / 3
        for (i in 0 until 4) {
            val h = size.height * (0.38f + 0.2f * i)
            drawRoundRect(
                color = if (i < level) color else off,
                topLeft = Offset(i * (bw + gap), size.height - h),
                size = Size(bw, h),
                cornerRadius = CornerRadius(bw / 2, bw / 2),
            )
        }
    }
}

// ───────────────────────────── connect button ─────────────────────────────

@Composable
fun ConnectButton(status: Status, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val haptic = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "press",
    )
    val connected = status == Status.CONNECTED
    val busy = status == Status.CONNECTING || status == Status.DISCONNECTING
    val lime = WgColors.Lime
    val idleFill = MaterialTheme.colorScheme.surfaceContainerHigh
    val idleIcon = MaterialTheme.colorScheme.onSurfaceVariant
    val ringTint = MaterialTheme.colorScheme.onSurfaceVariant
    val container by animateColorAsState(if (connected) lime else idleFill, tween(500), label = "bg")
    val content by animateColorAsState(if (connected) WgColors.Ink else idleIcon, tween(500), label = "fg")
    val rim by animateColorAsState(
        if (connected) Color.White else MaterialTheme.colorScheme.outline, tween(500), label = "rim",
    )
    val inf = rememberInfiniteTransition(label = "inf")
    val pulse by inf.animateFloat(
        0f, 1f, infiniteRepeatable(tween(2200, easing = LinearOutSlowInEasing)), label = "pulse",
    )
    val spin by inf.animateFloat(
        0f, 360f, infiniteRepeatable(tween(1100, easing = LinearEasing)), label = "spin",
    )

    Box(modifier.size(244.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val half = size.minDimension / 2
            val tint = if (connected || busy) lime else ringTint
            if (connected) {
                drawCircle(
                    Brush.radialGradient(
                        listOf(lime.copy(alpha = 0.20f), Color.Transparent),
                        center = center,
                        radius = half,
                    ),
                    radius = half,
                )
            }
            fun square(side: Float, fill: Color, stroke: Color?) {
                val tl = Offset(center.x - side / 2, center.y - side / 2)
                val cr = CornerRadius(side * 0.32f, side * 0.32f)
                drawRoundRect(fill, tl, Size(side, side), cr)
                if (stroke != null) drawRoundRect(stroke, tl, Size(side, side), cr, style = Stroke(1.dp.toPx()))
            }
            square(196.dp.toPx(), tint.copy(alpha = if (connected) 0.06f else 0.05f), tint.copy(alpha = 0.10f))
            square(154.dp.toPx(), tint.copy(alpha = if (connected) 0.11f else 0.07f), tint.copy(alpha = 0.16f))
            if (connected || busy) {
                val side = 118.dp.toPx() + (size.minDimension - 118.dp.toPx()) * pulse
                square(side, Color.Transparent, lime.copy(alpha = (1f - pulse) * 0.55f))
            }
            if (busy) {
                val r = 86.dp.toPx()
                drawArc(
                    color = WgColors.PurpleSoft,
                    startAngle = spin,
                    sweepAngle = 100f,
                    useCenter = false,
                    topLeft = Offset(center.x - r, center.y - r),
                    size = Size(r * 2, r * 2),
                    style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round),
                )
            }
        }
        Box(
            Modifier
                .size(112.dp)
                .scale(scale)
                .clip(RoundedCornerShape(36.dp))
                .background(container)
                .border(3.dp, rim, RoundedCornerShape(36.dp))
                .clickable(interactionSource = interaction, indication = null, enabled = !busy) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onClick()
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Bolt, contentDescription = null, tint = content, modifier = Modifier.size(52.dp))
        }
    }
}

// ───────────────────────────── charts ─────────────────────────────

@Composable
fun Sparkline(
    down: List<Long>,
    up: List<Long>,
    downColor: Color,
    upColor: Color,
    gridColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val grid = 1.dp.toPx()
        for (i in 1..4) {
            val x = w * i / 5f
            drawLine(gridColor, Offset(x, 0f), Offset(x, h), grid)
        }
        for (i in 1..3) {
            val y = h * i / 4f
            drawLine(gridColor, Offset(0f, y), Offset(w, y), grid)
        }
        val maxV = maxOf(1L, down.maxOrNull() ?: 0L, up.maxOrNull() ?: 0L).toFloat()
        fun yOf(v: Long) = h - (v / maxV) * h * 0.82f - 8.dp.toPx()
        fun line(data: List<Long>): Path? {
            if (data.size < 2) return null
            val stepX = w / (data.size - 1)
            return Path().apply {
                moveTo(0f, yOf(data[0]))
                for (i in 1 until data.size) {
                    val x0 = (i - 1) * stepX
                    val x1 = i * stepX
                    val mx = (x0 + x1) / 2
                    cubicTo(mx, yOf(data[i - 1]), mx, yOf(data[i]), x1, yOf(data[i]))
                }
            }
        }
        val upPath = line(up)
        if (upPath != null) drawPath(upPath, upColor, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
        val downPath = line(down)
        if (downPath != null) {
            val fill = Path().apply {
                addPath(downPath)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(fill, Brush.verticalGradient(listOf(downColor.copy(alpha = 0.30f), Color.Transparent)))
            drawPath(downPath, downColor, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
            val end = Offset(w, yOf(down.last()))
            drawCircle(downColor, 6.dp.toPx(), end)
            drawCircle(Color.White, 3.dp.toPx(), end)
        }
    }
}

// ───────────────────────────── inputs ─────────────────────────────

@Composable
fun QuotaEditor(
    amount: String,
    onAmount: (String) -> Unit,
    unit: DataUnit,
    onUnit: (DataUnit) -> Unit,
    enabled: Boolean = true,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        WgField(
            value = amount,
            onValueChange = onAmount,
            label = stringResource(R.string.amount),
            singleLine = true,
            enabled = enabled,
            keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
        )
        Segmented(
            items = DataUnit.entries.map { it to stringResource(it.labelRes) },
            selected = unit,
            onSelect = onUnit,
            enabled = enabled,
        )
    }
}

@Composable
fun SpeedLabel(text: String, color: Color, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}
