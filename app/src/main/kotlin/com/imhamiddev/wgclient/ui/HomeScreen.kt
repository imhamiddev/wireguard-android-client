package com.imhamiddev.wgclient.ui

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.net.VpnService
import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.imhamiddev.wgclient.R
import com.imhamiddev.wgclient.data.ResetPolicy
import com.imhamiddev.wgclient.data.TunnelEntry
import com.imhamiddev.wgclient.data.Usage
import com.imhamiddev.wgclient.data.forDay
import com.imhamiddev.wgclient.util.Fmt
import com.imhamiddev.wgclient.vpn.LatencyResult
import com.imhamiddev.wgclient.vpn.Status
import com.imhamiddev.wgclient.data.RouteMode
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material3.TextButton
import androidx.compose.material3.CircularProgressIndicator
import com.imhamiddev.wgclient.vpn.VpnState
import kotlinx.coroutines.delay
import java.time.LocalDate

@Composable
fun HomeScreen(
    vm: MainViewModel,
    wide: Boolean,
    onEdit: (String) -> Unit,
    onAdd: () -> Unit,
    padding: PaddingValues,
) {
    val ctx = LocalContext.current
    val tunnels by vm.tunnels.collectAsStateWithLifecycle()
    val selectedId by vm.selectedId.collectAsStateWithLifecycle()
    val vpn by vm.vpn.collectAsStateWithLifecycle()
    val usage by vm.usage.collectAsStateWithLifecycle()
    val latencies by vm.latencies.collectAsStateWithLifecycle()
    val tunnelLatency by vm.tunnelLatency.collectAsStateWithLifecycle()
    val testing by vm.testing.collectAsStateWithLifecycle()
    val selected = tunnels.firstOrNull { it.id == selectedId } ?: tunnels.firstOrNull()

    var askedNotif by rememberSaveable { mutableStateOf(false) }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val vpnLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == Activity.RESULT_OK) vm.connectSelected()
    }
    val onToggle: () -> Unit = {
        if (vpn.status == Status.CONNECTED) {
            vm.disconnect()
        } else {
            if (Build.VERSION.SDK_INT >= 33 && !askedNotif &&
                ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                askedNotif = true
                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            val prepare = VpnService.prepare(ctx)
            if (prepare != null) vpnLauncher.launch(prepare) else vm.connectSelected()
        }
    }

    val panel: @Composable (Modifier) -> Unit = { m ->
        ConnectPanel(selected, vpn, usage, tunnelLatency, testing, vm::testLatency, onToggle, m)
    }
    val list: @Composable () -> Unit = {
        ConfigList(tunnels, selected?.id, vpn, latencies, testing, vm::testLatency, vm::select, onEdit, onAdd, if (wide) PaddingValues(16.dp, 8.dp, 16.dp, 96.dp) else PaddingValues(0.dp, 8.dp, 0.dp, 96.dp))
    }

    if (wide) {
        Row(Modifier.fillMaxSize().padding(padding)) {
            Column(Modifier.weight(1f).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                UpdateBanner(vm)
                panel(Modifier)
            }
            Box(Modifier.weight(1f)) { list() }
        }
    } else {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 96.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { UpdateBanner(vm) }
            item { panel(Modifier) }
            item { ConfigsHeader(testing, vm::testLatency, Modifier.padding(top = 8.dp)) }
            if (tunnels.isEmpty()) item { EmptyState(onAdd) }
            itemsIndexed(tunnels, key = { _, t -> t.id }) { i, t ->
                ConfigCard(
                    t, t.id == selected?.id, vpn.activeId == t.id && vpn.status == Status.CONNECTED,
                    latencies[t.id], { vm.select(t.id) }, { onEdit(t.id) },
                    Modifier.staggeredEnter(i).animateItem(),
                )
            }
        }
    }
}

@Composable
private fun ConfigList(
    tunnels: List<TunnelEntry>,
    selectedId: String?,
    vpn: VpnState,
    latencies: Map<String, LatencyResult>,
    testing: Boolean,
    onTest: () -> Unit,
    onSelect: (String) -> Unit,
    onEdit: (String) -> Unit,
    onAdd: () -> Unit,
    padding: PaddingValues,
) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = padding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { ConfigsHeader(testing, onTest) }
        if (tunnels.isEmpty()) item { EmptyState(onAdd) }
        itemsIndexed(tunnels, key = { _, t -> t.id }) { i, t ->
            ConfigCard(
                t, t.id == selectedId, vpn.activeId == t.id && vpn.status == Status.CONNECTED,
                latencies[t.id], { onSelect(t.id) }, { onEdit(t.id) },
                Modifier.staggeredEnter(i).animateItem(),
            )
        }
    }
}

@Composable
private fun EmptyState(onAdd: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 32.dp, horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(Icons.Rounded.Shield, null, Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
        Text(stringResource(R.string.no_config_title), style = MaterialTheme.typography.titleMedium)
        Text(
            stringResource(R.string.no_config_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Button(onClick = onAdd) {
            Icon(Icons.Rounded.Add, null)
            Spacer(Modifier.size(8.dp))
            Text(stringResource(R.string.add_config))
        }
    }
}

@Composable
private fun ConnectPanel(
    selected: TunnelEntry?,
    vpn: VpnState,
    usage: Map<String, Usage>,
    latency: LatencyResult?,
    testing: Boolean,
    onTest: () -> Unit,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    val connected = vpn.status == Status.CONNECTED
    val downColor = MaterialTheme.colorScheme.primary
    val upColor = MaterialTheme.colorScheme.tertiary
    val seconds by produceState(0L, vpn.connectedAt, vpn.status) {
        while (true) {
            value = if (vpn.status == Status.CONNECTED) (SystemClock.elapsedRealtime() - vpn.connectedAt) / 1000 else 0L
            delay(1000)
        }
    }
    val today = usage.forDay(LocalDate.now().toString())
    val smoothDown by animateFloatAsState(vpn.downBps.toFloat(), tween(900), label = "down")
    val smoothUp by animateFloatAsState(vpn.upBps.toFloat(), tween(900), label = "up")

    Card(
        modifier.fillMaxWidth().animateContentSize(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (selected != null) {
                ConnectButton(vpn.status, onToggle)
            } else {
                ConnectButton(Status.DISCONNECTED, {})
            }
            AnimatedContent(
                targetState = vpn.status,
                transitionSpec = { (fadeIn(tween(250)) + slideInVertically { it / 3 }) togetherWith (fadeOut(tween(150)) + slideOutVertically { -it / 3 }) },
                label = "status",
            ) { s ->
                Text(
                    stringResource(
                        when (s) {
                            Status.DISCONNECTED -> R.string.status_disconnected
                            Status.CONNECTING -> R.string.status_connecting
                            Status.CONNECTED -> R.string.status_connected
                            Status.DISCONNECTING -> R.string.status_disconnecting
                        }
                    ),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (s == Status.CONNECTED) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                )
            }
            Text(
                text = when {
                    connected -> Fmt.duration(ctx, seconds)
                    selected != null -> selected.name
                    else -> ""
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                SpeedTile(stringResource(R.string.download), Fmt.speed(ctx, smoothDown.toDouble()), downColor)
                SpeedTile(stringResource(R.string.upload), Fmt.speed(ctx, smoothUp.toDouble()), upColor)
            }
            AnimatedVisibility(connected, enter = fadeIn() + slideInVertically { it / 2 }, exit = fadeOut()) {
                Sparkline(vpn.downHistory, vpn.upHistory, downColor, upColor, Modifier.fillMaxWidth().height(64.dp))
            }

            AnimatedVisibility(connected, enter = fadeIn() + slideInVertically { it / 2 }, exit = fadeOut()) {
                LatencyChip(latency, testing, onTest)
            }

            if (selected != null) {
                QuotaSummary(selected, today)
            }
        }
    }
}

@Composable
private fun SpeedTile(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        SpeedLabel(label, color)
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun QuotaSummary(t: TunnelEntry, today: Usage) {
    val ctx = LocalContext.current
    Column(Modifier.fillMaxWidth().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (t.quotaBytes > 0) {
            val frac = (t.usedBytes.toFloat() / t.quotaBytes).coerceIn(0f, 1f)
            val progress by animateFloatAsState(frac, tween(800), label = "quota")
            val barColor by animateColorAsState(
                when {
                    frac >= 1f -> MaterialTheme.colorScheme.error
                    frac >= 0.8f -> Color(0xFFF59E0B)
                    else -> MaterialTheme.colorScheme.primary
                },
                label = "quotaColor",
            )
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                color = barColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                strokeCap = androidx.compose.ui.graphics.StrokeCap.Round,
                gapSize = 0.dp,
                drawStopIndicator = {},
            )
            val left = (t.quotaBytes - t.usedBytes).coerceAtLeast(0)
            Text(
                if (t.usedBytes >= t.quotaBytes) stringResource(R.string.quota_exceeded)
                else stringResource(R.string.remaining_of, Fmt.bytes(ctx, left), Fmt.bytes(ctx, t.quotaBytes)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Text(
                stringResource(R.string.used_tracked, Fmt.bytes(ctx, t.usedBytes)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        ResetPolicy.nextFor(t, LocalDate.now())?.let { d ->
            Text(
                stringResource(R.string.reset_next, Fmt.day(ctx, d.toString(), "MMMd")),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            stringResource(R.string.today) + ": " + Fmt.bytes(ctx, today.total),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ConfigCard(
    t: TunnelEntry,
    selected: Boolean,
    active: Boolean,
    latency: LatencyResult?,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    val border by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary else Color.Transparent, tween(300), label = "border",
    )
    val container by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surfaceContainer,
        tween(300), label = "container",
    )
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = container,
        border = BorderStroke(1.5.dp, border),
    ) {
        Row(Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(42.dp).clip(CircleShape).background(
                    if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.Shield, null,
                    tint = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(Modifier.weight(1f).padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(t.name, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                val sub = buildString {
                    t.endpoint?.let { append(it) }
                    if (t.quotaBytes > 0) {
                        if (isNotEmpty()) append(" · ")
                        append(Fmt.bytes(ctx, (t.quotaBytes - t.usedBytes).coerceAtLeast(0)))
                    }
                }
                if (sub.isNotEmpty()) {
                    Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
            }
            if (latency != null) LatencyBadge(latency)
            IconButton(onClick = onEdit) { Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.edit_title)) }
        }
    }
}


@Composable
private fun ConfigsHeader(testing: Boolean, onTest: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.configs), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        TextButton(onClick = onTest, enabled = !testing) {
            if (testing) {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
            } else {
                Icon(Icons.Rounded.NetworkCheck, null, Modifier.size(18.dp))
            }
            Spacer(Modifier.size(6.dp))
            Text(stringResource(if (testing) R.string.latency_testing else R.string.latency_test))
        }
    }
}

@Composable
private fun latencyColor(r: LatencyResult): Color = when {
    r.failed -> MaterialTheme.colorScheme.error
    r.avgMs < 120 -> MaterialTheme.colorScheme.primary
    r.avgMs < 300 -> Color(0xFFF59E0B)
    else -> MaterialTheme.colorScheme.error
}

@Composable
private fun LatencyBadge(r: LatencyResult) {
    val c = latencyColor(r)
    Text(
        if (r.failed) stringResource(R.string.latency_timeout) else stringResource(R.string.latency_ms, r.avgMs),
        style = MaterialTheme.typography.labelMedium,
        color = c,
        modifier = Modifier.clip(CircleShape).background(c.copy(alpha = 0.12f)).padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@Composable
private fun LatencyChip(r: LatencyResult?, testing: Boolean, onTest: () -> Unit) {
    val c = if (r != null) latencyColor(r) else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier.clip(CircleShape).background(c.copy(alpha = 0.12f)).clickable(enabled = !testing, onClick = onTest)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (testing) CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp, color = c)
        else Icon(Icons.Rounded.NetworkCheck, null, Modifier.size(16.dp), tint = c)
        Text(
            when {
                testing -> stringResource(R.string.latency_testing)
                r == null -> stringResource(R.string.latency_tap)
                r.failed -> stringResource(R.string.latency_failed)
                else -> stringResource(R.string.latency_detail, r.avgMs, r.jitterMs, r.lossPercent)
            },
            style = MaterialTheme.typography.labelMedium,
            color = c,
        )
    }
}
