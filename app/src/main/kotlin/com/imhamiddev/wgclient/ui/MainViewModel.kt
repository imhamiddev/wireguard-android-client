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
import com.imhamiddev.wgclient.update.UpdateUi
import com.imhamiddev.wgclient.update.Updater
import com.imhamiddev.wgclient.vpn.Latency
import com.imhamiddev.wgclient.vpn.LatencyResult
import com.imhamiddev.wgclient.vpn.Status
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.File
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

    // ---- latency ------------------------------------------------------------------------

    private val _latencies = MutableStateFlow<Map<String, LatencyResult>>(emptyMap())
    val latencies: StateFlow<Map<String, LatencyResult>> = _latencies.asStateFlow()
    private val _tunnelLatency = MutableStateFlow<LatencyResult?>(null)
    val tunnelLatency: StateFlow<LatencyResult?> = _tunnelLatency.asStateFlow()
    private val _testing = MutableStateFlow(false)
    val testing: StateFlow<Boolean> = _testing.asStateFlow()

    /** Connected: measures through the tunnel. Disconnected: measures every config's endpoint. */
    fun testLatency() {
        if (_testing.value) return
        viewModelScope.launch {
            _testing.value = true
            try {
                if (vpn.value.status == Status.CONNECTED) {
                    _tunnelLatency.value = Latency.throughTunnel()
                } else {
                    val results = tunnels.value.map { t ->
                        async { t.id to t.endpointHost?.let { Latency.endpoint(it) } }
                    }.awaitAll()
                    _latencies.value = results.mapNotNull { (id, r) -> r?.let { id to it } }.toMap()
                }
            } finally {
                _testing.value = false
            }
        }
    }

    // ---- updates ------------------------------------------------------------------------

    private val _update = MutableStateFlow<UpdateUi>(UpdateUi.Idle)
    val update: StateFlow<UpdateUi> = _update.asStateFlow()
    val autoUpdate: Boolean get() = store.autoUpdate
    fun setAutoUpdate(v: Boolean) { store.autoUpdate = v }

    val versionName: String by lazy {
        val app = getApplication<Application>()
        runCatching { app.packageManager.getPackageInfo(app.packageName, 0).versionName }.getOrNull() ?: "?"
    }

    fun checkUpdate(manual: Boolean) {
        val cur = _update.value
        if (cur is UpdateUi.Checking || cur is UpdateUi.Downloading) return
        viewModelScope.launch {
            if (manual) _update.value = UpdateUi.Checking
            runCatching { Updater.check(versionName) }
                .onSuccess { info ->
                    store.lastUpdateCheck = System.currentTimeMillis()
                    _update.value = when {
                        info != null -> UpdateUi.Available(info)
                        manual -> UpdateUi.UpToDate
                        else -> UpdateUi.Idle
                    }
                }
                .onFailure { _update.value = if (manual) UpdateUi.Failed(it.message ?: it.javaClass.simpleName) else UpdateUi.Idle }
        }
    }

    fun downloadUpdate() {
        val info = (_update.value as? UpdateUi.Available)?.info ?: return
        viewModelScope.launch {
            _update.value = UpdateUi.Downloading(info, 0f)
            runCatching { Updater.download(getApplication(), info) { p -> _update.value = UpdateUi.Downloading(info, p) } }
                .onSuccess { _update.value = UpdateUi.Ready(info, it) }
                .onFailure { _update.value = UpdateUi.Failed(it.message ?: it.javaClass.simpleName) }
        }
    }

    fun installUpdate() {
        val ready = _update.value as? UpdateUi.Ready ?: return
        Updater.install(getApplication(), ready.file)
    }

    init {
        viewModelScope.launch {
            wg.vpn.errors.collect { _messages.tryEmit(UiMessage(R.string.connect_failed, listOf(it))) }
        }
        // Measure once shortly after connecting; cancelled if the state changes meanwhile.
        viewModelScope.launch {
            vpn.map { it.status }.distinctUntilChanged().collectLatest { s ->
                if (s == Status.CONNECTED) {
                    delay(2500)
                    _tunnelLatency.value = Latency.throughTunnel(3)
                } else if (s == Status.DISCONNECTED) {
                    _tunnelLatency.value = null
                }
            }
        }
        if (store.autoUpdate && System.currentTimeMillis() - store.lastUpdateCheck > 24L * 3600 * 1000) {
            checkUpdate(manual = false)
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

    fun connectSelected() = wg.connectSelected()

    fun disconnect() = wg.vpn.disconnect()

    // ---- settings -----------------------------------------------------------------------

    val themeMode: String get() = store.themeMode

    fun setTheme(mode: String) {
        store.themeMode = mode
        WgApp.applyTheme(mode)
    }
}
