package com.imhamiddev.wgclient.ui

import android.content.Intent
import android.provider.Settings
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.imhamiddev.wgclient.R
import com.imhamiddev.wgclient.update.UpdateUi

@Composable
fun SettingsScreen(vm: MainViewModel, padding: PaddingValues, onBack: () -> Unit) {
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
        Modifier.fillMaxSize().padding(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding()),
    ) {
        ScreenHeader(title = stringResource(R.string.settings_title), onBack = onBack)
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(start = 20.dp, top = 4.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            WgCard(Modifier.staggeredEnter(0)) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CardTitle(stringResource(R.string.settings_theme))
                    Segmented(
                        items = listOf(
                            "system" to stringResource(R.string.theme_system),
                            "light" to stringResource(R.string.theme_light),
                            "dark" to stringResource(R.string.theme_dark),
                        ),
                        selected = theme,
                        onSelect = { theme = it; vm.setTheme(it) },
                    )
                }
            }
            WgCard(Modifier.staggeredEnter(1)) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CardTitle(stringResource(R.string.settings_language))
                    Segmented(
                        items = listOf(
                            "system" to stringResource(R.string.lang_system),
                            "en" to stringResource(R.string.lang_en),
                            "fa" to stringResource(R.string.lang_fa),
                        ),
                        selected = currentLang,
                        onSelect = { key ->
                            currentLang = key
                            AppCompatDelegate.setApplicationLocales(
                                if (key == "system") LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(key),
                            )
                        },
                    )
                }
            }
            WgCard(Modifier.staggeredEnter(2)) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CardTitle(stringResource(R.string.kill_title))
                    Text(stringResource(R.string.kill_body), style = MaterialTheme.typography.bodyMedium)
                    Text(
                        stringResource(R.string.kill_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(
                        onClick = { ctx.startActivity(Intent(Settings.ACTION_VPN_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) },
                    ) { Text(stringResource(R.string.kill_button)) }
                }
            }
            WgCard(Modifier.staggeredEnter(3).animateContentSize()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CardTitle(stringResource(R.string.update_title))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.update_auto), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                        WgSwitch(autoUpdate, { autoUpdate = it; vm.setAutoUpdate(it) })
                    }
                    val msg = when (val u = update) {
                        is UpdateUi.UpToDate -> stringResource(R.string.update_uptodate)
                        is UpdateUi.Checking -> stringResource(R.string.update_checking)
                        is UpdateUi.Available -> stringResource(R.string.update_available, u.info.version)
                        is UpdateUi.Ready -> stringResource(R.string.update_ready)
                        is UpdateUi.Failed -> stringResource(R.string.update_failed, u.message)
                        else -> null
                    }
                    if (msg != null) {
                        Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(
                            onClick = { vm.checkUpdate(manual = true) },
                            enabled = update !is UpdateUi.Checking && update !is UpdateUi.Downloading,
                        ) {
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
            WgCard(Modifier.staggeredEnter(4)) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    CardTitle(stringResource(R.string.about))
                    Text(stringResource(R.string.about_body), style = MaterialTheme.typography.bodyMedium)
                    Text(
                        stringResource(R.string.version_label, vm.versionName) + " · github.com/imhamiddev/wireguard-android-client",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun CardTitle(text: String) =
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.tertiary)
