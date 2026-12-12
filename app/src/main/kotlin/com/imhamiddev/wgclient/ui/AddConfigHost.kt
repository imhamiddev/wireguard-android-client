package com.imhamiddev.wgclient.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.imhamiddev.wgclient.R
import com.imhamiddev.wgclient.data.DataUnit
import com.imhamiddev.wgclient.data.QuotaDetector
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions

/**
 * Always composed so the activity-result launchers outlive the bottom sheet.
 * Hosts: the chooser sheet, the paste dialog, and the "new config" dialog (name + volume).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddConfigHost(vm: MainViewModel, showSheet: Boolean, onDismissSheet: () -> Unit) {
    val draft by vm.draft.collectAsStateWithLifecycle()
    var showPaste by remember { mutableStateOf(false) }

    val scanPrompt = stringResource(R.string.scan_prompt)
    val scanLauncher = rememberLauncherForActivityResult(ScanContract()) { r ->
        r.contents?.let { vm.startImport(it, "") }
    }
    val fileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importFromUri(uri)
    }

    if (showSheet) {
        ModalBottomSheet(onDismissRequest = onDismissSheet, sheetState = rememberModalBottomSheetState()) {
            Column(Modifier.navigationBarsPadding().padding(bottom = 16.dp)) {
                SheetItem(Icons.Rounded.QrCodeScanner, stringResource(R.string.scan_qr)) {
                    onDismissSheet()
                    scanLauncher.launch(
                        ScanOptions()
                            .setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                            .setPrompt(scanPrompt)
                            .setBeepEnabled(false)
                            .setOrientationLocked(false)
                    )
                }
                SheetItem(Icons.Rounded.FileOpen, stringResource(R.string.import_file)) {
                    onDismissSheet()
                    fileLauncher.launch(arrayOf("*/*"))
                }
                SheetItem(Icons.Rounded.ContentPaste, stringResource(R.string.paste_config)) {
                    onDismissSheet()
                    showPaste = true
                }
            }
        }
    }

    if (showPaste) PasteDialog(onDismiss = { showPaste = false }) { text ->
        showPaste = false
        vm.startImport(text, "")
    }

    draft?.let { d -> ImportDialog(d, onDismiss = vm::dismissDraft, onConfirm = vm::confirmImport) }
}

@Composable
private fun SheetItem(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(label, style = MaterialTheme.typography.titleMedium) },
        leadingContent = { Icon(icon, null, tint = MaterialTheme.colorScheme.primary) },
        colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
        modifier = Modifier.clickable(onClick = onClick),
    )
}

@Composable
private fun PasteDialog(onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    val clipboard = LocalClipboardManager.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.paste_config)) },
        text = {
            Column {
                OutlinedTextField(
                    value = text, onValueChange = { text = it },
                    minLines = 6, maxLines = 10, modifier = Modifier.fillMaxWidth(),
                )
                TextButton(onClick = { clipboard.getText()?.text?.let { text = it } }) {
                    Text(stringResource(R.string.paste_from_clipboard))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(text) }, enabled = text.isNotBlank()) { Text(stringResource(R.string.add)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun ImportDialog(d: ImportDraft, onDismiss: () -> Unit, onConfirm: (String, Long) -> Unit) {
    val detected = d.detectedQuota
    var name by remember(d) { mutableStateOf(d.name) }
    var unlimited by remember(d) { mutableStateOf(false) }
    var unit by remember(d) { mutableStateOf(if (detected != null) DataUnit.best(detected) else DataUnit.GB) }
    var amount by remember(d) {
        mutableStateOf(
            if (detected != null) java.text.DecimalFormat("0.##", java.text.DecimalFormatSymbols(java.util.Locale.US))
                .format(detected.toDouble() / DataUnit.best(detected).bytes) else ""
        )
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.import_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = name, onValueChange = { name = it }, singleLine = true,
                    label = { Text(stringResource(R.string.name)) }, modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(16.dp))
                Text(stringResource(R.string.volume), style = MaterialTheme.typography.titleSmall)
                Text(
                    stringResource(if (detected != null) R.string.volume_detected else R.string.volume_manual_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 6.dp),
                )
                QuotaEditor(amount, { amount = it }, unit, { unit = it }, enabled = !unlimited)
                androidx.compose.foundation.layout.Row(
                    Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.no_limit), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Switch(unlimited, { unlimited = it })
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val v = QuotaDetector.parseDecimal(amount)
                val bytes = if (unlimited || v == null || v <= 0) 0L else (v * unit.bytes).toLong()
                onConfirm(name.trim(), bytes)
            }) { Text(stringResource(R.string.add)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
