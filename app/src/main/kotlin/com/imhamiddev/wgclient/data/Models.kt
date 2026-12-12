package com.imhamiddev.wgclient.data

import com.imhamiddev.wgclient.R
import org.json.JSONArray
import org.json.JSONObject

enum class SplitMode { OFF, INCLUDE, EXCLUDE }

data class TunnelEntry(
    val id: String,
    val name: String,
    val config: String,
    val quotaBytes: Long = 0L, // 0 = unlimited / unknown
    val usedBytes: Long = 0L,
    val quotaAuto: Boolean = false,
    val splitMode: SplitMode = SplitMode.OFF,
    val splitApps: Set<String> = emptySet(),
    val createdAt: Long = System.currentTimeMillis(),
) {
    /** Kernel/Go interface name: max 15 chars, [a-zA-Z0-9_=+.-] */
    val ifaceName: String get() = "wg" + id.take(8)

    val endpoint: String?
        get() = Regex("(?im)^\\s*Endpoint\\s*=\\s*(.+?)\\s*$").find(config)?.groupValues?.get(1)
}

data class Usage(val rx: Long = 0L, val tx: Long = 0L) {
    val total: Long get() = rx + tx
}

enum class DataUnit(val bytes: Long, val labelRes: Int) {
    MB(1L shl 20, R.string.unit_mb),
    GB(1L shl 30, R.string.unit_gb),
    TB(1L shl 40, R.string.unit_tb);

    companion object {
        fun best(bytes: Long): DataUnit = when {
            bytes >= TB.bytes -> TB
            bytes >= GB.bytes -> GB
            else -> MB
        }
    }
}

/** Sum of a day's usage, optionally for a single tunnel. Keys look like "2026-12-12|<tunnelId>". */
fun Map<String, Usage>.forDay(day: String, tunnelId: String? = null): Usage {
    var rx = 0L
    var tx = 0L
    for ((k, v) in this) {
        if (!k.startsWith("$day|")) continue
        if (tunnelId != null && !k.endsWith("|$tunnelId")) continue
        rx += v.rx
        tx += v.tx
    }
    return Usage(rx, tx)
}

fun TunnelEntry.toJson(): JSONObject = JSONObject().apply {
    put("id", id)
    put("name", name)
    put("config", config)
    put("quota", quotaBytes)
    put("used", usedBytes)
    put("auto", quotaAuto)
    put("split", splitMode.name)
    put("apps", JSONArray(splitApps.toList()))
    put("created", createdAt)
}

fun JSONObject.toTunnel(): TunnelEntry = TunnelEntry(
    id = getString("id"),
    name = getString("name"),
    config = getString("config"),
    quotaBytes = optLong("quota"),
    usedBytes = optLong("used"),
    quotaAuto = optBoolean("auto"),
    splitMode = runCatching { SplitMode.valueOf(optString("split", "OFF")) }.getOrDefault(SplitMode.OFF),
    splitApps = optJSONArray("apps")?.let { a -> (0 until a.length()).map { a.getString(it) }.toSet() }
        ?: emptySet(),
    createdAt = optLong("created"),
)
