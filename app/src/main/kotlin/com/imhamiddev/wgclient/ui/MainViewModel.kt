package com.imhamiddev.wgclient.ui

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.imhamiddev.wgclient.R
import com.imhamiddev.wgclient.WgApp
import com.imhamiddev.wgclient.data.QuotaDetector
import com.imhamiddev.wgclient.data.TunnelEntry
import com.imhamiddev.wgclient.vpn.Status
import com.wireguard.config.Config
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

data class ImportDraft(val text: String, val name: String, val detectedQuota: Long?)
data class UiMessage(val resId: Int, val args: List<Any> = emptyList())

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val wg = app as WgApp
    private val store = wg.store

    val tunnels = store.tunnels
    val selectedId = store.selectedId
    val usage = store.usage
    val vpn = wg.vpn.state

    private val _draft = MutableStateFlow<ImportDraft?>(null)
    val draft: StateFlow<ImportDraft?> = _draft.asStateFlow()

    private val _messages = MutableSharedFlow<UiMessage>(extraBufferCapacity = 8)
    val messages: SharedFlow<UiMessage> = _messages.asSharedFlow()

    init {
        viewModelScope.launch {
            wg.vpn.errors.collect { _messages.tryEmit(UiMessage(R.string.connect_failed, listOf(it))) }
        }
    }

    // ---- import -------------------------------------------------------------------------

    fun startImport(rawText: String, suggestedName: String) {
        viewModelScope.launch {
            val text = rawText.removePrefix("\uFEFF").replace("\r\n", "\n").trim()
            val result = withContext(Dispatchers.Default) {
                runCatching { Config.parse(text.byteInputStream()) }
            }
            result.onFailure {
                _messages.tryEmit(UiMessage(R.string.invalid_config, listOf(it.message ?: it.javaClass.simpleName)))
            }
            result.onSuccess {
                val name = suggestedName.ifBlank {
                    getApplication<Application>().getString(R.string.default_config_name, tunnels.value.size + 1)
                }
                _draft.value = ImportDraft(text, name, QuotaDetector.detect(text))
            }
        }
    }

    fun importFromUri(uri: Uri) {
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    val text = ctx.contentResolver.openInputStream(uri)!!.use { s ->
                        s.readBytes().also { require(it.size <= 512 * 1024) }.toString(Charsets.UTF_8)
                    }
                    val name = ctx.contentResolver.query(uri, null, null, null, null)?.use { c ->
                        val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (c.moveToFirst() && i >= 0) c.getString(i) else null
                    }?.substringBeforeLast('.') ?: ""
                    text to name
                }
            }
            loaded.onSuccess { (text, name) -> startImport(text, name) }
            loaded.onFailure { _messages.tryEmit(UiMessage(R.string.file_read_failed)) }
        }
    }

    fun dismissDraft() { _draft.value = null }

    fun confirmImport(name: String, quotaBytes: Long) {
        val d = _draft.value ?: return
        val entry = TunnelEntry(
            id = UUID.randomUUID().toString().replace("-", ""),
            name = name.ifBlank { "Config" },
            config = d.text,
            quotaBytes = quotaBytes,
            quotaAuto = d.detectedQuota != null && d.detectedQuota == quotaBytes,
        )
        store.upsert(entry)
        _draft.value = null
    }

    // ---- tunnels ------------------------------------------------------------------------

    fun update(entry: TunnelEntry) {
        store.upsert(entry)
        val s = vpn.value
        if (s.activeId == entry.id && s.status == Status.CONNECTED) wg.vpn.connect(entry) // re-apply settings
    }

    fun delete(id: String) {
        if (vpn.value.activeId == id) wg.vpn.disconnect()
        store.delete(id)
    }

    fun select(id: String) {
        store.select(id)
        val s = vpn.value
        if (s.status == Status.CONNECTED && s.activeId != id) {
            tunnels.value.firstOrNull { it.id == id }?.let { wg.vpn.connect(it) }
        }
    }

    fun connectSelected() {
        val id = selectedId.value ?: return
        tunnels.value.firstOrNull { it.id == id }?.let { wg.vpn.connect(it) }
    }

    fun disconnect() = wg.vpn.disconnect()

    // ---- settings -----------------------------------------------------------------------

    val themeMode: String get() = store.themeMode

    fun setTheme(mode: String) {
        store.themeMode = mode
        WgApp.applyTheme(mode)
    }
}
