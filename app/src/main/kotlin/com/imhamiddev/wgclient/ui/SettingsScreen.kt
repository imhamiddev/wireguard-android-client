package com.imhamiddev.wgclient.ui

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import com.imhamiddev.wgclient.R
import com.imhamiddev.wgclient.update.UpdateUi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import android.content.Intent
import android.provider.Settings
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: MainViewModel, padding: PaddingValues) {
    var theme by remember { mutableStateOf(vm.themeMode) }
    val lang = remember {
        val tags = AppCompatDelegate.getApplicationLocales().toLanguageTags()
        when {
            tags.startsWith("fa") -> "fa"
            tags.startsWith("en") -> "en"
            else -> "system"
        }
    }
    var currentLang by remember { mutableStateOf(lang) }
    val ctx = LocalContext.current
    val update by vm.update.collectAsStateWithLifecycle()
    var autoUpdate by remember { mutableStateOf(vm.autoUpdate) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(
            16.dp, padding.calculateTopPadding() + 8.dp, 16.dp, padding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

        SettingsCard(stringResource(R.string.settings_theme), Modifier.staggeredEnter(0)) {
            listOf(
                "system" to R.string.theme_system,
                "light" to R.string.theme_light,
                "dark" to R.string.theme_dark,
            ).forEach { (key, label) ->
                Choice(stringResource(label), theme == key) { theme = key; vm.setTheme(key) }
            }
        }
        SettingsCard(stringResource(R.string.settings_language), Modifier.staggeredEnter(1)) {
            listOf(
                "system" to R.string.lang_system,
                "en" to R.string.lang_en,
                "fa" to R.string.lang_fa,
            ).forEach { (key, label) ->
                Choice(stringResource(label), currentLang == key) {
                    currentLang = key
                    AppCompatDelegate.setApplicationLocales(
                        if (key == "system") LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(key)
                    )
                }
            }
        }
        Card(
            Modifier.fillMaxWidth().staggeredEnter(2),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.kill_title), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                Text(stringResource(R.string.kill_body), style = MaterialTheme.typography.bodyMedium)
                Text(stringResource(R.string.kill_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(onClick = { ctx.startActivity(Intent(Settings.ACTION_VPN_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }) {
                    Text(stringResource(R.string.kill_button))
                }
            }
        }
        Card(
            Modifier.fillMaxWidth().staggeredEnter(3),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        ) {
            Column(Modifier.padding(16.dp).animateContentSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.update_title), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.update_auto), Modifier.weight(1f))
                    Switch(autoUpdate, { autoUpdate = it; vm.setAutoUpdate(it) })
                }
                val msg = when (val u = update) {
                    is UpdateUi.UpToDate -> stringResource(R.string.update_uptodate)
                    is UpdateUi.Checking -> stringResource(R.string.update_checking)
                    is UpdateUi.Available -> stringResource(R.string.update_available, u.info.version)
                    is UpdateUi.Ready -> stringResource(R.string.update_ready)
                    is UpdateUi.Failed -> stringResource(R.string.update_failed, u.message)
                    else -> null
                }
                if (msg != null) Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { vm.checkUpdate(manual = true) }, enabled = update !is UpdateUi.Checking && update !is UpdateUi.Downloading) {
                        if (update is UpdateUi.Checking) {
                            CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.size(8.dp))
                        }
                        Text(stringResource(R.string.update_check))
                    }
                    if (update is UpdateUi.Available) Button(onClick = vm::downloadUpdate) { Text(stringResource(R.string.update_download)) }
                    if (update is UpdateUi.Ready) Button(onClick = vm::installUpdate) { Text(stringResource(R.string.update_install)) }
                }
            }
        }
        Card(
            Modifier.fillMaxWidth().staggeredEnter(4),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.about), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                Text(stringResource(R.string.about_body), style = MaterialTheme.typography.bodyMedium)
                Text(stringResource(R.string.version_label, vm.versionName) + " · github.com/imhamiddev/wireguard-android-client", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsCard(title: String, modifier: Modifier, content: @Composable () -> Unit) {
    Card(
        modifier.fillMaxWidth().animateContentSize(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                content()
            }
        }
    }
}

@Composable
private fun Choice(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = if (selected) ({ Icon(Icons.Rounded.Check, null) }) else null,
    )
}
