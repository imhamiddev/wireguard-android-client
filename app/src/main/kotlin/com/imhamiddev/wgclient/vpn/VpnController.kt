package com.imhamiddev.wgclient.vpn

import android.app.Application
import android.content.Intent
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.imhamiddev.wgclient.data.Store
import com.imhamiddev.wgclient.data.TunnelEntry
import com.wireguard.android.backend.GoBackend
import com.wireguard.android.backend.Tunnel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private class WgTunnel(private val tunnelName: String, private val cb: (Tunnel.State) -> Unit) : Tunnel {
    override fun getName(): String = tunnelName
    override fun onStateChange(newState: Tunnel.State) = cb(newState)
}

class VpnController(
    private val app: Application,
    private val store: Store,
    private val scope: CoroutineScope,
) {
    private val backend = GoBackend(app)
    private val mutex = Mutex()
    private var tunnel: WgTunnel? = null
    private var pollJob: Job? = null

    private val _state = MutableStateFlow(VpnState())
    val state: StateFlow<VpnState> = _state.asStateFlow()

    private val _errors = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val errors: SharedFlow<String> = _errors.asSharedFlow()

    /** Connects to [entry]; if another tunnel is up it is brought down first. */
    fun connect(entry: TunnelEntry) {
        scope.launch { mutex.withLock { connectLocked(entry) } }
    }

    fun disconnect() {
        scope.launch { mutex.withLock { disconnectLocked() } }
    }

    private suspend fun connectLocked(entry: TunnelEntry) = withContext(Dispatchers.IO) {
        tunnel?.let { old ->
            pollJob?.cancel()
            runCatching { backend.setState(old, Tunnel.State.DOWN, null) }
            tunnel = null
            store.flush()
        }
        _state.value = VpnState(status = Status.CONNECTING, activeId = entry.id)
        try {
            val cfg = ConfigBuilder.build(entry, app.packageName)
            val t = WgTunnel(entry.ifaceName) { s -> onTunnelState(s) }
            backend.setState(t, Tunnel.State.UP, cfg)
            tunnel = t
            _state.value = VpnState(
                status = Status.CONNECTED,
                activeId = entry.id,
                connectedAt = SystemClock.elapsedRealtime(),
            )
            ContextCompat.startForegroundService(app, Intent(app, VpnForegroundService::class.java))
            startPolling(entry.id, t)
        } catch (e: Exception) {
            tunnel = null
            _state.value = VpnState()
            _errors.tryEmit(e.message ?: e.javaClass.simpleName)
        }
    }

    private suspend fun disconnectLocked() = withContext(Dispatchers.IO) {
        val t = tunnel ?: run { _state.value = VpnState(); return@withContext }
        _state.value = _state.value.copy(status = Status.DISCONNECTING)
        pollJob?.cancel()
        try {
            backend.setState(t, Tunnel.State.DOWN, null)
        } catch (e: Exception) {
            _errors.tryEmit(e.message ?: e.javaClass.simpleName)
        }
        tunnel = null
        store.flush()
        _state.value = VpnState()
    }

    /** Called by the backend when the tunnel changes state (e.g. the system revoked the VPN). */
    private fun onTunnelState(s: Tunnel.State) {
        if (s != Tunnel.State.DOWN) return
        if (_state.value.status != Status.CONNECTED) return
        scope.launch {
            mutex.withLock {
                if (_state.value.status == Status.CONNECTED && tunnel != null) {
                    pollJob?.cancel()
                    tunnel = null
                    store.flush()
                    _state.value = VpnState()
                }
            }
        }
    }

    private fun startPolling(tunnelId: String, t: Tunnel) {
        pollJob?.cancel()
        pollJob = scope.launch(Dispatchers.IO) {
            var lastRx = 0L
            var lastTx = 0L
            var lastAt = SystemClock.elapsedRealtime()
            var tick = 0
            var sessionRx = 0L
            var sessionTx = 0L
            val down = ArrayDeque<Long>().apply { repeat(HISTORY) { add(0L) } }
            val up = ArrayDeque<Long>().apply { repeat(HISTORY) { add(0L) } }
            while (isActive) {
                delay(1000)
                val stats = try { backend.getStatistics(t) } catch (e: Exception) { continue }
                val rx = stats.totalRx()
                val tx = stats.totalTx()
                val now = SystemClock.elapsedRealtime()
                val seconds = ((now - lastAt).coerceAtLeast(1)) / 1000.0
                lastAt = now
                val dRx = if (rx >= lastRx) rx - lastRx else rx
                val dTx = if (tx >= lastTx) tx - lastTx else tx
                lastRx = rx
                lastTx = tx
                sessionRx += dRx
                sessionTx += dTx
                store.addUsage(tunnelId, dRx, dTx)
                store.applyResets()
                checkQuota(tunnelId)

                val downBps = (dRx / seconds).toLong()
                val upBps = (dTx / seconds).toLong()
                down.removeFirst(); down.addLast(downBps)
                up.removeFirst(); up.addLast(upBps)
                _state.value = _state.value.copy(
                    downBps = downBps,
                    upBps = upBps,
                    sessionRx = sessionRx,
                    sessionTx = sessionTx,
                    downHistory = down.toList(),
                    upHistory = up.toList(),
                )
                if (++tick % 5 == 0) store.flush()
            }
        }
    }

    private fun checkQuota(id: String) {
        val t = store.tunnels.value.firstOrNull { it.id == id } ?: return
        val level = t.quotaLevel()
        if (level > t.alertLevel) {
            store.setAlertLevel(id, level)
            val stop = t.autoDisconnect && level >= 100
            Alerts.quota(app, t, level, stop)
            if (stop) disconnect()
        }
    }

    private companion object {
        const val HISTORY = 40
    }
}
