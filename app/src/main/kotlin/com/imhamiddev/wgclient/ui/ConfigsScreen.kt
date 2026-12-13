package com.imhamiddev.wgclient.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.imhamiddev.wgclient.R
import com.imhamiddev.wgclient.data.TunnelEntry
import com.imhamiddev.wgclient.util.Fmt
import com.imhamiddev.wgclient.vpn.LatencyResult
import com.imhamiddev.wgclient.vpn.Status
import androidx.compose.ui.platform.LocalContext

@Composable
internal fun latencyColor(r: LatencyResult): Color = when {
    r.failed -> MaterialTheme.colorScheme.error
    r.avgMs < 120 -> MaterialTheme.colorScheme.tertiary
    r.avgMs < 300 -> WgColors.Amber
    else -> MaterialTheme.colorScheme.error
}

private fun signalLevel(r: LatencyResult?): Int = when {
    r == null -> 0
    r.failed -> 0
    r.avgMs < 60 -> 4
    r.avgMs < 120 -> 3
    r.avgMs < 300 -> 2
    else -> 1
}

/** The "Servers"-style list of configs. [onBack] == null hides the back button (wide layout). */
@Composable
fun ConfigsScreen(
    vm: MainViewModel,
    padding: PaddingValues,
    onBack: (() -> Unit)?,
    onEdit: (String) -> Unit,
    onAdd: () -> Unit,
    onPicked: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tunnels by vm.tunnels.collectAsStateWithLifecycle()
    val selectedId by vm.selectedId.collectAsStateWithLifecycle()
    val vpn by vm.vpn.collectAsStateWithLifecycle()
    val latencies by vm.latencies.collectAsStateWithLifecycle()
    val testing by vm.testing.collectAsStateWithLifecycle()
    val selectedKey = (tunnels.firstOrNull { it.id == selectedId } ?: tunnels.firstOrNull())?.id

    Column(
        modifier.fillMaxSize().padding(
            top = padding.calculateTopPadding(),
            bottom = padding.calculateBottomPadding(),
        ),
    ) {
        ScreenHeader(
            title = stringResource(R.string.configs),
            onBack = onBack,
            trailing = {
                if (testing) {
                    Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            Modifier.size(22.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                } else {
                    IconWell(
                        Icons.Rounded.NetworkCheck,
                        onClick = { vm.testLatency() },
                        contentDescription = stringResource(R.string.latency_test),
                    )
                }
            },
        )
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = 20.dp, top = 4.dp, end = 20.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (tunnels.isEmpty()) {
                item { EmptyState(onAdd) }
            } else {
                item { SectionLabel(stringResource(R.string.configs) + " · " + tunnels.size, Modifier.padding(bottom = 2.dp)) }
            }
            itemsIndexed(tunnels, key = { _, t -> t.id }) { i, t ->
                ConfigRow(
                    t = t,
                    selected = t.id == selectedKey,
                    active = vpn.activeId == t.id && vpn.status == Status.CONNECTED,
                    latency = latencies[t.id],
                    onClick = { vm.select(t.id); onPicked() },
                    onEdit = { onEdit(t.id) },
                    modifier = Modifier.staggeredEnter(i).animateItem(),
                )
            }
        }
        ActionPill(
            onAdd = onAdd,
            onTest = { vm.testLatency() },
            testing = testing,
            modifier = Modifier.padding(start = 20.dp, top = 4.dp, end = 20.dp, bottom = 16.dp),
        )
    }
}

@Composable
private fun ActionPill(onAdd: () -> Unit, onTest: () -> Unit, testing: Boolean, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(26.dp)
    Row(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        PillAction(Icons.Rounded.Add, stringResource(R.string.add_config), true, true, onAdd, Modifier.weight(1f))
        PillAction(
            Icons.Rounded.NetworkCheck,
            stringResource(if (testing) R.string.latency_testing else R.string.latency_test),
            false, !testing, onTest, Modifier.weight(1f),
        )
    }
}

@Composable
private fun PillAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    filled: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fg = if (filled) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier
            .height(48.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(if (filled) MaterialTheme.colorScheme.primary else Color.Transparent)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, Modifier.size(18.dp), tint = if (enabled) fg else fg.copy(alpha = 0.5f))
        Spacer(Modifier.size(8.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = if (enabled) fg else fg.copy(alpha = 0.5f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun EmptyState(onAdd: () -> Unit) {
    WgCard(Modifier.padding(top = 12.dp), shape = MaterialTheme.shapes.extraLarge, padding = 28.dp) {
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                Modifier.size(72.dp).clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Shield, null, Modifier.size(36.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Text(stringResource(R.string.no_config_title), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.no_config_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Row(
                Modifier
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .clickable(onClick = onAdd)
                    .padding(horizontal = 22.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Add, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onPrimary)
                Spacer(Modifier.size(8.dp))
                Text(
                    stringResource(R.string.add_config),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
            }
        }
    }
}

@Composable
private fun ConfigRow(
    t: TunnelEntry,
    selected: Boolean,
    active: Boolean,
    latency: LatencyResult?,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    val shape = RoundedCornerShape(28.dp)
    val border by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        tween(300), label = "row-border",
    )
    val fill by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.40f) else MaterialTheme.colorScheme.surfaceContainer,
        tween(300), label = "row-fill",
    )
    Row(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(fill)
            .border(if (selected) 1.5.dp else 1.dp, border, shape)
            .clickable(onClick = onClick)
            .padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconWell(
            Icons.Rounded.Shield,
            tint = when {
                active -> WgColors.Ink
                selected -> MaterialTheme.colorScheme.onSurface
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            },
            container = if (active) WgColors.Lime else MaterialTheme.colorScheme.background,
            size = 48.dp,
        )
        Column(Modifier.weight(1f).padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(t.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val sub = buildString {
                t.endpoint?.let { append(it) }
                if (t.quotaBytes > 0) {
                    if (isNotEmpty()) append(" · ")
                    append(Fmt.bytes(ctx, (t.quotaBytes - t.usedBytes).coerceAtLeast(0)))
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (latency != null) {
                    Text(
                        if (latency.failed) stringResource(R.string.latency_timeout) else stringResource(R.string.latency_ms, latency.avgMs),
                        style = MaterialTheme.typography.labelMedium,
                        color = latencyColor(latency),
                        maxLines = 1,
                    )
                }
                if (sub.isNotEmpty()) {
                    Text(
                        sub,
                        Modifier.weight(1f, fill = false),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center,
        ) {
            SignalBars(
                signalLevel(latency),
                if (latency != null) latencyColor(latency) else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.size(8.dp))
        IconWell(
            Icons.Rounded.Edit,
            onClick = onEdit,
            contentDescription = stringResource(R.string.edit_title),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            container = MaterialTheme.colorScheme.background,
            size = 44.dp,
            iconSize = 18.dp,
        )
    }
}
