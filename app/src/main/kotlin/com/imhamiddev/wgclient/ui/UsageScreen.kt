package com.imhamiddev.wgclient.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.imhamiddev.wgclient.R
import com.imhamiddev.wgclient.data.forDay
import com.imhamiddev.wgclient.util.Fmt
import java.time.LocalDate

@Composable
fun UsageScreen(vm: MainViewModel, padding: PaddingValues, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val usage by vm.usage.collectAsStateWithLifecycle()
    val tunnels by vm.tunnels.collectAsStateWithLifecycle()
    val today = LocalDate.now()
    val days = (6 downTo 0).map { today.minusDays(it.toLong()).toString() }
    val totals = days.map { usage.forDay(it) }
    val maxTotal = (totals.maxOfOrNull { it.total } ?: 0L).coerceAtLeast(1L)
    val todayUsage = totals.last()
    var appeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appeared = true }

    Column(
        Modifier.fillMaxSize().padding(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding()),
    ) {
        ScreenHeader(title = stringResource(R.string.usage_title), onBack = onBack)
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = 20.dp, top = 4.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                WgCard(Modifier.staggeredEnter(0), shape = MaterialTheme.shapes.extraLarge, padding = 22.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            stringResource(R.string.today),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            Fmt.bytes(ctx, todayUsage.total),
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                            SpeedLabel(
                                stringResource(R.string.download) + " " + Fmt.bytes(ctx, todayUsage.rx),
                                WgColors.PurpleSoft,
                            )
                            SpeedLabel(
                                stringResource(R.string.upload) + " " + Fmt.bytes(ctx, todayUsage.tx),
                                MaterialTheme.colorScheme.tertiary,
                            )
                        }
                    }
                }
            }
            item {
                WgCard(Modifier.staggeredEnter(1), shape = MaterialTheme.shapes.extraLarge, padding = 22.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text(stringResource(R.string.last_7_days), style = MaterialTheme.typography.titleMedium)
                        Row(
                            Modifier.fillMaxWidth().height(168.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            days.forEachIndexed { i, d ->
                                val frac = totals[i].total.toFloat() / maxTotal
                                val h by animateFloatAsState(
                                    if (appeared) frac else 0f,
                                    tween(700, delayMillis = i * 70), label = "bar$i",
                                )
                                val isToday = i == days.lastIndex
                                Column(
                                    Modifier.weight(1f).fillMaxHeight(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                                        Box(
                                            Modifier.fillMaxWidth().fillMaxHeight(h.coerceAtLeast(0.03f))
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(
                                                    if (isToday) MaterialTheme.colorScheme.tertiary
                                                    else MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                                                ),
                                        )
                                    }
                                    Text(
                                        Fmt.day(ctx, d, "EEE"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isToday) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        modifier = Modifier.padding(top = 8.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
            item {
                WgCard(Modifier.staggeredEnter(2), shape = MaterialTheme.shapes.extraLarge, padding = 22.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        days.indices.reversed().forEach { i ->
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    Fmt.day(ctx, days[i]), Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    Fmt.bytes(ctx, totals[i].total),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }
                }
            }
            if (tunnels.isNotEmpty()) {
                item { SectionLabel(stringResource(R.string.per_config), Modifier.padding(top = 4.dp)) }
                items(tunnels.size) { i ->
                    val t = tunnels[i]
                    WgCard(Modifier.staggeredEnter(3 + i), shape = MaterialTheme.shapes.large, padding = 16.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(t.name, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                                Text(
                                    stringResource(R.string.today) + ": " + Fmt.bytes(ctx, usage.forDay(today.toString(), t.id).total),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                if (t.quotaBytes > 0) stringResource(R.string.used_of, Fmt.bytes(ctx, t.usedBytes), Fmt.bytes(ctx, t.quotaBytes))
                                else Fmt.bytes(ctx, t.usedBytes),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }
        }
    }
}
