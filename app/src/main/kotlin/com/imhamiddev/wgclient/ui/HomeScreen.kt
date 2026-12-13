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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.imhamiddev.wgclient.vpn.VpnState
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.util.Locale

@Composable
fun HomeScreen(
    vm: MainViewModel,
    wide: Boolean,
    onEdit: (String) -> Unit,
    onAdd: () -> Unit,
    onNavigate: (Route) -> Unit,
    padding: PaddingValues,
) {
    val ctx = LocalContext.current
    val tunnels by vm.tunnels.collectAsStateWithLifecycle()
    val selectedId by vm.selectedId.collectAsStateWithLifecycle()
    val vpn by vm.vpn.collectAsStateWithLifecycle()
    val usage by vm.usage.collectAsStateWithLifecycle()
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

    val top = padding.calculateTopPadding()
    val bottom = padding.calculateBottomPadding()
    if (wide) {
        Row(Modifier.fillMaxSize().padding(top = top, bottom = bottom)) {
            HomeMain(
                vm, selected, vpn, usage, tunnelLatency, testing, onToggle, onAdd,
                onOpenConfigs = null, onNavigate = onNavigate, modifier = Modifier.weight(1f),
            )
            ConfigsScreen(
                vm, PaddingValues(0.dp), onBack = null, onEdit = onEdit, onAdd = onAdd, onPicked = {},
                modifier = Modifier.weight(1f),
            )
        }
    } else {
        HomeMain(
            vm, selected, vpn, usage, tunnelLatency, testing, onToggle, onAdd,
            onOpenConfigs = { onNavigate(Route.CONFIGS) }, onNavigate = onNavigate,
            modifier = Modifier.fillMaxSize().padding(top = top, bottom = bottom),
        )
    }
}

private fun clock(totalSeconds: Long): String =
    String.format(Locale.US, "%02d : %02d : %02d", totalSeconds / 3600, (totalSeconds % 3600) / 60, totalSeconds % 60)

@Composable
private fun HomeMain(
    vm: MainViewModel,
    selected: TunnelEntry?,
    vpn: VpnState,
    usage: Map<String, Usage>,
    latency: LatencyResult?,
    testing: Boolean,
    onToggle: () -> Unit,
    onAdd: () -> Unit,
    onOpenConfigs: (() -> Unit)?,
    onNavigate: (Route) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    val connected = vpn.status == Status.CONNECTED
    val seconds by produceState(0L, vpn.connectedAt, vpn.status) {
        while (true) {
            value = if (vpn.status == Status.CONNECTED) (SystemClock.elapsedRealtime() - vpn.connectedAt) / 1000 else 0L
            delay(1000)
        }
    }
    val smoothDown by animateFloatAsState(vpn.downBps.toFloat(), tween(900), label = "down")
    val smoothUp by animateFloatAsState(vpn.upBps.toFloat(), tween(900), label = "up")
    val today = usage.forDay(LocalDate.now().toString())

    Column(modifier) {
        ScreenHeader(
            title = stringResource(R.string.app_name),
            leading = {
                IconWell(Icons.Rounded.Add, onClick = onAdd, contentDescription = stringResource(R.string.add_config))
            },
            trailing = {
                IconWell(
                    Icons.Rounded.BarChart,
                    onClick = { onNavigate(Route.USAGE) },
                    contentDescription = stringResource(R.string.nav_usage),
                )
                IconWell(
                    Icons.Rounded.Settings,
                    onClick = { onNavigate(Route.SETTINGS) },
                    contentDescription = stringResource(R.string.nav_settings),
                )
            },
        )

        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            UpdateBanner(vm)

            Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                StatBlock(
                    stringResource(R.string.download), Fmt.speed(ctx, smoothDown.toDouble()),
                    Icons.Rounded.ArrowDownward, WgColors.PurpleSoft, Modifier.weight(1f),
                )
                Box(Modifier.width(1.dp).height(34.dp).background(MaterialTheme.colorScheme.outline))
                StatBlock(
                    stringResource(R.string.upload), Fmt.speed(ctx, smoothUp.toDouble()),
                    Icons.Rounded.ArrowUpward, MaterialTheme.colorScheme.tertiary, Modifier.weight(1f),
                )
            }

            val chartShape = RoundedCornerShape(22.dp)
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(116.dp)
                    .clip(chartShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, chartShape),
            ) {
                Sparkline(
                    vpn.downHistory, vpn.upHistory,
                    downColor = WgColors.PurpleSoft,
                    upColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                    gridColor = MaterialTheme.colorScheme.outlineVariant,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            val endpoint = selected?.endpoint
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (endpoint != null) {
                    Icon(Icons.Rounded.Public, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.tertiary)
                    Text(
                        stringResource(R.string.endpoint_label, endpoint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
                AnimatedVisibility(connected, enter = fadeIn(), exit = fadeOut()) {
                    LatencyChip(latency, testing) { vm.testLatency() }
                }
            }

            ConnectButton(
                status = vpn.status,
                onClick = if (selected != null) onToggle else ({}),
            )

            AnimatedContent(
                targetState = vpn.status,
                transitionSpec = {
                    (fadeIn(tween(250)) + slideInVertically { it / 3 }) togetherWith
                        (fadeOut(tween(150)) + slideOutVertically { -it / 3 })
                },
                label = "status",
            ) { s ->
                Text(
                    stringResource(
                        when (s) {
                            Status.DISCONNECTED -> R.string.status_disconnected
                            Status.CONNECTING -> R.string.status_connecting
                            Status.CONNECTED -> R.string.status_connected
                            Status.DISCONNECTING -> R.string.status_disconnecting
                        },
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (s == Status.CONNECTED) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                clock(seconds),
                style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum", letterSpacing = 1.sp),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (connected) 1f else 0.35f),
            )

            if (selected == null) {
                Text(
                    stringResource(R.string.no_config_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            } else {
                QuotaCard(selected, today)
            }
        }

        ConfigBar(
            selected = selected,
            active = connected && vpn.activeId == selected?.id,
            onOpen = onOpenConfigs,
            onAdd = onAdd,
            modifier = Modifier.padding(start = 20.dp, top = 10.dp, end = 20.dp, bottom = 16.dp),
        )
    }
}

@Composable
private fun StatBlock(label: String, value: String, icon: ImageVector, tint: Color, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        IconWell(icon, tint = tint, size = 38.dp, iconSize = 18.dp)
        Spacer(Modifier.width(10.dp))
        Column {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

@Composable
private fun QuotaCard(t: TunnelEntry, today: Usage) {
    val ctx = LocalContext.current
    WgCard(Modifier.fillMaxWidth(), padding = 18.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (t.quotaBytes > 0) {
                val frac = (t.usedBytes.toFloat() / t.quotaBytes).coerceIn(0f, 1f)
                val progress by animateFloatAsState(frac, tween(800), label = "quota")
                val barColor by animateColorAsState(
                    when {
                        frac >= 1f -> MaterialTheme.colorScheme.error
                        frac >= 0.8f -> WgColors.Amber
                        else -> MaterialTheme.colorScheme.tertiary
                    },
                    label = "quotaColor",
                )
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                    color = barColor,
                    trackColor = MaterialTheme.colorScheme.background,
                    strokeCap = StrokeCap.Round,
                    gapSize = 0.dp,
                    drawStopIndicator = {},
                )
                val left = (t.quotaBytes - t.usedBytes).coerceAtLeast(0)
                Text(
                    if (t.usedBytes >= t.quotaBytes) stringResource(R.string.quota_exceeded)
                    else stringResource(R.string.remaining_of, Fmt.bytes(ctx, left), Fmt.bytes(ctx, t.quotaBytes)),
                    style = MaterialTheme.typography.bodyMedium,
                )
            } else {
                Text(stringResource(R.string.used_tracked, Fmt.bytes(ctx, t.usedBytes)), style = MaterialTheme.typography.bodyMedium)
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
}

/** Violet pill at the bottom: the selected config; tap to open the list. */
@Composable
private fun ConfigBar(
    selected: TunnelEntry?,
    active: Boolean,
    onOpen: (() -> Unit)?,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(28.dp)
    val click = if (selected == null) onAdd else onOpen
    val base = modifier.fillMaxWidth().height(76.dp).clip(shape).background(MaterialTheme.colorScheme.primary)
    Row(
        if (click != null) base.clickable(onClick = click) else base,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.padding(start = 12.dp).size(54.dp)) {
            Box(
                Modifier.align(Alignment.CenterStart).size(50.dp).clip(CircleShape).background(Color.White),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Shield, null, Modifier.size(26.dp), tint = WgColors.Purple)
            }
            if (active) {
                Box(
                    Modifier.align(Alignment.BottomEnd).size(22.dp).clip(CircleShape)
                        .background(WgColors.Lime).border(2.dp, MaterialTheme.colorScheme.primary, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Check, null, Modifier.size(12.dp), tint = WgColors.Ink)
                }
            }
        }
        Text(
            selected?.name ?: stringResource(R.string.add_config),
            Modifier.weight(1f).padding(horizontal = 12.dp),
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Box(
            Modifier.padding(end = 14.dp).size(46.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center,
        ) {
            if (selected == null) {
                Icon(Icons.Rounded.Add, null, tint = Color.White)
            } else {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, Modifier.size(28.dp), tint = Color.White)
            }
        }
    }
}

@Composable
private fun LatencyChip(r: LatencyResult?, testing: Boolean, onTest: () -> Unit) {
    val c = if (r != null) latencyColor(r) else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier.clip(CircleShape).background(c.copy(alpha = 0.12f)).clickable(enabled = !testing, onClick = onTest)
            .padding(horizontal = 12.dp, vertical = 7.dp),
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
                else -> stringResource(R.string.latency_ms, r.avgMs)
            },
            style = MaterialTheme.typography.labelMedium,
            color = c,
            maxLines = 1,
        )
    }
}
