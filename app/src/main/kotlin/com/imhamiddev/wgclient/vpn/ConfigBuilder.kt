package com.imhamiddev.wgclient.vpn

import com.imhamiddev.wgclient.data.SplitMode
import com.imhamiddev.wgclient.data.TunnelEntry
import com.wireguard.config.Config
import java.io.ByteArrayInputStream

object ConfigBuilder {
    /** Parses the stored wg-quick text and applies this entry's split-tunnel settings. */
    fun build(entry: TunnelEntry): Config {
        val lines = entry.config.replace("\r\n", "\n").lines().filterNot { l ->
            val key = l.trim().substringBefore('=').trim().lowercase()
            key == "includedapplications" || key == "excludedapplications"
        }.toMutableList()

        val apps = entry.splitApps.joinToString(", ")
        val extra = when {
            entry.splitApps.isEmpty() -> null
            entry.splitMode == SplitMode.INCLUDE -> "IncludedApplications = $apps"
            entry.splitMode == SplitMode.EXCLUDE -> "ExcludedApplications = $apps"
            else -> null
        }
        if (extra != null) {
            val idx = lines.indexOfFirst { it.trim().equals("[Interface]", ignoreCase = true) }
            if (idx >= 0) lines.add(idx + 1, extra)
        }
        return Config.parse(ByteArrayInputStream(lines.joinToString("\n").toByteArray()))
    }
}
