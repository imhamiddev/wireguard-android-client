package com.imhamiddev.wgclient.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

class Store(context: Context) {
    private val prefs = context.getSharedPreferences("wg_store", Context.MODE_PRIVATE)
    private val lock = Any()
    @Volatile private var dirty = false

    private val _tunnels = MutableStateFlow(readTunnels())
    val tunnels: StateFlow<List<TunnelEntry>> = _tunnels.asStateFlow()

    private val _selectedId = MutableStateFlow(prefs.getString(K_SELECTED, null))
    val selectedId: StateFlow<String?> = _selectedId.asStateFlow()

    private val _usage = MutableStateFlow(readUsage())
    val usage: StateFlow<Map<String, Usage>> = _usage.asStateFlow()

    var themeMode: String
        get() = prefs.getString(K_THEME, "system") ?: "system"
        set(v) = prefs.edit().putString(K_THEME, v).apply()

    var autoUpdate: Boolean
        get() = prefs.getBoolean("auto_update", true)
        set(v) = prefs.edit().putBoolean("auto_update", v).apply()

    var lastUpdateCheck: Long
        get() = prefs.getLong("last_update_check", 0L)
        set(v) = prefs.edit().putLong("last_update_check", v).apply()

    /** Resets the used volume of every tunnel whose reset boundary has passed. */
    fun applyResets(today: LocalDate = LocalDate.now()) = synchronized(lock) {
        var changed = false
        val list = _tunnels.value.map { t ->
            val b = ResetPolicy.dueBoundary(t, today)
            if (b != null) {
                changed = true
                t.copy(usedBytes = 0L, alertLevel = 0, lastReset = b.toString())
            } else t
        }
        if (changed) {
            _tunnels.value = list
            saveTunnels()
        }
    }

    fun setAlertLevel(id: String, level: Int) {
        _tunnels.update { l -> l.map { if (it.id == id) it.copy(alertLevel = level) else it } }
        dirty = true
    }

    fun upsert(t: TunnelEntry) = synchronized(lock) {
        val list = _tunnels.value.toMutableList()
        val i = list.indexOfFirst { it.id == t.id }
        if (i >= 0) list[i] = t else list.add(t)
        _tunnels.value = list
        saveTunnels()
        if (_selectedId.value == null || list.none { it.id == _selectedId.value }) select(t.id)
    }

    fun delete(id: String) = synchronized(lock) {
        val list = _tunnels.value.filterNot { it.id == id }
        _tunnels.value = list
        saveTunnels()
        if (_selectedId.value == id) select(list.firstOrNull()?.id)
    }

    fun select(id: String?) {
        _selectedId.value = id
        prefs.edit().apply { if (id == null) remove(K_SELECTED) else putString(K_SELECTED, id) }.apply()
    }

    fun addUsage(tunnelId: String, rx: Long, tx: Long) {
        if (rx <= 0 && tx <= 0) return
        val key = "${LocalDate.now()}|$tunnelId"
        _usage.update { m ->
            val cur = m[key] ?: Usage()
            m + (key to Usage(cur.rx + rx, cur.tx + tx))
        }
        _tunnels.update { list ->
            list.map { if (it.id == tunnelId) it.copy(usedBytes = it.usedBytes + rx + tx) else it }
        }
        dirty = true
    }

    /** Persist usage counters (called periodically while connected and on disconnect). */
    fun flush() {
        if (!dirty) return
        dirty = false
        synchronized(lock) {
            saveTunnels()
            saveUsage()
        }
    }

    private fun readTunnels(): List<TunnelEntry> = runCatching {
        val arr = JSONArray(prefs.getString(K_TUNNELS, "[]"))
        (0 until arr.length()).map { arr.getJSONObject(it).toTunnel() }
    }.getOrDefault(emptyList())

    private fun saveTunnels() {
        val arr = JSONArray()
        _tunnels.value.forEach { arr.put(it.toJson()) }
        prefs.edit().putString(K_TUNNELS, arr.toString()).apply()
    }

    private fun readUsage(): Map<String, Usage> = runCatching {
        val o = JSONObject(prefs.getString(K_USAGE, "{}"))
        buildMap {
            o.keys().forEach { k ->
                val a = o.getJSONArray(k)
                put(k, Usage(a.getLong(0), a.getLong(1)))
            }
        }
    }.getOrDefault(emptyMap())

    private fun saveUsage() {
        val cutoff = LocalDate.now().minusDays(90).toString()
        val o = JSONObject()
        _usage.value.forEach { (k, v) ->
            if (k.substringBefore('|') >= cutoff) o.put(k, JSONArray(listOf(v.rx, v.tx)))
        }
        prefs.edit().putString(K_USAGE, o.toString()).apply()
    }

    private companion object {
        const val K_TUNNELS = "tunnels"
        const val K_SELECTED = "selected"
        const val K_USAGE = "usage"
        const val K_THEME = "theme"
    }
}
