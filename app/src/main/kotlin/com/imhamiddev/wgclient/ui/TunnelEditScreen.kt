package com.imhamiddev.wgclient.ui

import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.imhamiddev.wgclient.R
import com.imhamiddev.wgclient.data.DataUnit
import com.imhamiddev.wgclient.data.QuotaDetector
import com.imhamiddev.wgclient.data.ResetPeriod
import com.imhamiddev.wgclient.data.ResetPolicy
import com.imhamiddev.wgclient.data.RouteMode
import com.imhamiddev.wgclient.vpn.RouteSplit
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import java.time.LocalDate
import com.imhamiddev.wgclient.data.SplitMode
import com.imhamiddev.wgclient.data.TunnelEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

private fun fmtAmount(bytes: Long, unit: DataUnit): String =
    if (bytes <= 0) "" else DecimalFormat("0.##", DecimalFormatSymbols(Locale.US)).format(bytes.toDouble() / unit.bytes)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TunnelEditScreen(vm: MainViewModel, id: String, snackbar: SnackbarHostState, onClose: () -> Unit) {
    val tunnels by vm.tunnels.collectAsStateWithLifecycle()
    val entry = tunnels.firstOrNull { it.id == id }
    if (entry == null) { onClose(); return }

    var name by remember(id) { mutableStateOf(entry.name) }
    var unlimited by remember(id) { mutableStateOf(entry.quotaBytes <= 0) }
    var quotaUnit by remember(id) { mutableStateOf(DataUnit.best(entry.quotaBytes)) }
    var quotaAmount by remember(id) { mutableStateOf(fmtAmount(entry.quotaBytes, DataUnit.best(entry.quotaBytes))) }
    var usedUnit by remember(id) { mutableStateOf(DataUnit.best(entry.usedBytes)) }
    var usedAmount by remember(id) { mutableStateOf(fmtAmount(entry.usedBytes, DataUnit.best(entry.usedBytes))) }
    var mode by remember(id) { mutableStateOf(entry.splitMode) }
    var apps by remember(id) { mutableStateOf(entry.splitApps) }
    var resetPeriod by remember(id) { mutableStateOf(entry.resetPeriod) }
    var resetValue by remember(id) { mutableStateOf(entry.resetValue.toString()) }
    var autoDisconnect by remember(id) { mutableStateOf(entry.autoDisconnect) }
    var routeMode by remember(id) { mutableStateOf(entry.routeMode) }
    var routeText by remember(id) { mutableStateOf(entry.routeRules.joinToString("\n")) }
    val scope = rememberCoroutineScope()
    val invalidFmt = stringResource(R.string.route_invalid)
    var picking by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    BackHandler { if (picking) picking = false else onClose() }

    fun save() {
        val q = QuotaDetector.parseDecimal(quotaAmount)
        val u = QuotaDetector.parseDecimal(usedAmount)
        val quotaBytes = if (unlimited || q == null || q <= 0) 0L else (q * quotaUnit.bytes).toLong()
        val usedBytes = if (u == null || u < 0) 0L else (u * usedUnit.bytes).toLong()
        val rawRules = routeText.split('\n', ',', ' ', ';').map { it.trim() }.filter { it.isNotEmpty() }
        val rules = rawRules.map { RouteSplit.normalize(it) ?: run {
            scope.launch { snackbar.showSnackbar(invalidFmt.replace("%1\$s", it)) }
            return
        } }.distinct()
        val rv = (resetValue.trim().toIntOrNull() ?: 1).coerceIn(1, if (resetPeriod == ResetPeriod.MONTHLY) 31 else 3650)
        val scheduleChanged = resetPeriod != entry.resetPeriod || rv != entry.resetValue
        val lastReset = when {
            resetPeriod == ResetPeriod.NONE -> null
            scheduleChanged || entry.lastReset == null -> ResetPolicy.initial(resetPeriod, rv, LocalDate.now())?.toString()
            else -> entry.lastReset
        }
        val updated = entry.copy(
            name = name.trim().ifBlank { entry.name },
            quotaBytes = quotaBytes,
            usedBytes = usedBytes,
            quotaAuto = false,
            splitMode = mode,
            splitApps = apps,
            routeMode = routeMode,
            routeRules = rules,
            resetPeriod = resetPeriod,
            resetValue = rv,
            lastReset = lastReset,
            autoDisconnect = autoDisconnect,
        )
        vm.update(updated.copy(alertLevel = updated.quotaLevel()))
        onClose()
    }

    AnimatedContent(
        targetState = picking,
        transitionSpec = {
            if (targetState) (slideInVertically { it / 6 } + fadeIn()) togetherWith fadeOut()
            else fadeIn() togetherWith (slideOutVertically { it / 6 } + fadeOut())
        },
        label = "picker",
    ) { showPicker ->
        if (showPicker) {
            AppPicker(selected = apps, onChange = { apps = it }, onDone = { picking = false })
        } else {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbar) },
                topBar = {
                    TopAppBar(
                        title = { Text(stringResource(R.string.edit_title)) },
                        navigationIcon = {
                            IconButton(onClick = onClose) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back))
                            }
                        },
                        actions = { TextButton(onClick = ::save) { Text(stringResource(R.string.save)) } },
                    )
                },
            ) { inner ->
                Column(
                    Modifier.fillMaxSize().padding(inner).verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    OutlinedTextField(
                        value = name, onValueChange = { name = it }, singleLine = true,
                        label = { Text(stringResource(R.string.name)) }, modifier = Modifier.fillMaxWidth(),
                    )

                    SectionTitle(stringResource(R.string.volume))
                    QuotaEditor(quotaAmount, { quotaAmount = it }, quotaUnit, { quotaUnit = it }, enabled = !unlimited)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.no_limit), Modifier.weight(1f))
                        Switch(unlimited, { unlimited = it })
                    }

                    SectionTitle(stringResource(R.string.used_so_far))
                    QuotaEditor(usedAmount, { usedAmount = it }, usedUnit, { usedUnit = it })
                    OutlinedButton(onClick = { usedAmount = "0" }) { Text(stringResource(R.string.reset_usage)) }

                    HorizontalDivider(Modifier.padding(vertical = 4.dp))
                    SectionTitle(stringResource(R.string.split_tunnel))
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        val items = listOf(
                            SplitMode.OFF to R.string.split_off,
                            SplitMode.INCLUDE to R.string.split_include,
                            SplitMode.EXCLUDE to R.string.split_exclude,
                        )
                        items.forEachIndexed { i, (m, label) ->
                            SegmentedButton(
                                selected = mode == m,
                                onClick = { mode = m },
                                shape = SegmentedButtonDefaults.itemShape(i, items.size),
                                label = { Text(stringResource(label), maxLines = 2) },
                            )
                        }
                    }
                    Column(Modifier.animateContentSize()) {
                        AnimatedVisibility(mode != SplitMode.OFF, enter = fadeIn() + slideInVertically { -it / 4 }, exit = fadeOut()) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    stringResource(if (mode == SplitMode.INCLUDE) R.string.split_include_hint else R.string.split_exclude_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Button(onClick = { picking = true }) {
                                    Text(stringResource(R.string.choose_apps, apps.size))
                                }
                            }
                        }
                    }

                    HorizontalDivider(Modifier.padding(vertical = 4.dp))
                    SectionTitle(stringResource(R.string.route_title))
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        val items = listOf(
                            RouteMode.OFF to R.string.route_off,
                            RouteMode.INCLUDE to R.string.route_include,
                            RouteMode.EXCLUDE to R.string.route_exclude,
                        )
                        items.forEachIndexed { i, (m, label) ->
                            SegmentedButton(
                                selected = routeMode == m,
                                onClick = { routeMode = m },
                                shape = SegmentedButtonDefaults.itemShape(i, items.size),
                                label = { Text(stringResource(label), maxLines = 2) },
                            )
                        }
                    }
                    Column(Modifier.animateContentSize()) {
                        AnimatedVisibility(routeMode != RouteMode.OFF, enter = fadeIn() + slideInVertically { -it / 4 }, exit = fadeOut()) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    stringResource(if (routeMode == RouteMode.INCLUDE) R.string.route_hint_include else R.string.route_hint_exclude),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                OutlinedTextField(
                                    value = routeText, onValueChange = { routeText = it },
                                    label = { Text(stringResource(R.string.route_rules_label)) },
                                    minLines = 4, maxLines = 10, modifier = Modifier.fillMaxWidth(),
                                )
                                Text(
                                    stringResource(R.string.route_resolve_note),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    HorizontalDivider(Modifier.padding(vertical = 4.dp))
                    SectionTitle(stringResource(R.string.reset_title))
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        val items = listOf(
                            ResetPeriod.NONE to R.string.reset_off,
                            ResetPeriod.MONTHLY to R.string.reset_monthly,
                            ResetPeriod.DAYS to R.string.reset_days,
                        )
                        items.forEachIndexed { i, (m, label) ->
                            SegmentedButton(
                                selected = resetPeriod == m,
                                onClick = { resetPeriod = m },
                                shape = SegmentedButtonDefaults.itemShape(i, items.size),
                                label = { Text(stringResource(label), maxLines = 2) },
                            )
                        }
                    }
                    Column(Modifier.animateContentSize()) {
                        AnimatedVisibility(resetPeriod != ResetPeriod.NONE, enter = fadeIn() + slideInVertically { -it / 4 }, exit = fadeOut()) {
                            OutlinedTextField(
                                value = resetValue, onValueChange = { resetValue = it.filter(Char::isDigit).take(4) },
                                label = { Text(stringResource(if (resetPeriod == ResetPeriod.MONTHLY) R.string.reset_day_of_month else R.string.reset_every_days)) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.auto_disconnect), Modifier.weight(1f))
                        Switch(autoDisconnect, { autoDisconnect = it })
                    }

                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = { confirmDelete = true },
                        colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) {
                        Icon(Icons.Rounded.Delete, null)
                        Spacer(Modifier.size(8.dp))
                        Text(stringResource(R.string.delete))
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.delete_confirm)) },
            text = { Text(entry.name) },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; vm.delete(id); onClose() }) {
                    Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun SectionTitle(text: String) =
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)

private data class AppInfo(val label: String, val pkg: String)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppPicker(selected: Set<String>, onChange: (Set<String>) -> Unit, onDone: () -> Unit) {
    val ctx = LocalContext.current
    var query by remember { mutableStateOf("") }
    val apps by produceState(emptyList<AppInfo>()) {
        value = withContext(Dispatchers.IO) {
            val pm = ctx.packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            pm.queryIntentActivities(intent, 0)
                .map { AppInfo(it.loadLabel(pm).toString(), it.activityInfo.packageName) }
                .filter { it.pkg != ctx.packageName }
                .distinctBy { it.pkg }
                .sortedBy { it.label.lowercase() }
        }
    }
    val filtered = remember(apps, query) {
        if (query.isBlank()) apps else apps.filter { it.label.contains(query, true) || it.pkg.contains(query, true) }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.choose_apps, selected.size)) },
                navigationIcon = {
                    IconButton(onClick = onDone) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back)) }
                },
                actions = { TextButton(onClick = onDone) { Text(stringResource(R.string.done)) } },
            )
        },
    ) { inner ->
        Column(Modifier.padding(inner)) {
            OutlinedTextField(
                value = query, onValueChange = { query = it }, singleLine = true,
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                placeholder = { Text(stringResource(R.string.search_apps)) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            )
            LazyColumn(Modifier.fillMaxSize()) {
                items(filtered, key = { it.pkg }) { a ->
                    val checked = a.pkg in selected
                    Row(
                        Modifier.fillMaxWidth()
                            .clickable { onChange(if (checked) selected - a.pkg else selected + a.pkg) }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppIcon(a.pkg)
                        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                            Text(a.label, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                            Text(a.pkg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        }
                        Checkbox(checked, onCheckedChange = { onChange(if (it) selected + a.pkg else selected - a.pkg) })
                    }
                }
            }
        }
    }
}

@Composable
private fun AppIcon(pkg: String) {
    val ctx = LocalContext.current
    val icon by produceState<ImageBitmap?>(null, pkg) {
        value = withContext(Dispatchers.IO) {
            try { ctx.packageManager.getApplicationIcon(pkg).toBitmap(96, 96).asImageBitmap() }
            catch (e: PackageManager.NameNotFoundException) { null }
        }
    }
    Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
        icon?.let { Image(it, null, Modifier.size(40.dp)) }
    }
}
