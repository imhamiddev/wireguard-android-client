package com.imhamiddev.wgclient.vpn

import com.imhamiddev.wgclient.data.RouteMode
import com.imhamiddev.wgclient.data.SplitMode
import com.imhamiddev.wgclient.data.TunnelEntry
import com.wireguard.config.Config
import java.io.ByteArrayInputStream
import java.net.InetAddress

object ConfigBuilder {
    /**
     * Parses the stored wg-quick text and applies this entry's split-tunnel settings.
     * Blocking (resolves domains); call from a background dispatcher.
     */
    fun build(entry: TunnelEntry, selfPackage: String): Config {
        var text = entry.config.replace("\r\n", "\n")

        // --- per-app split tunneling -------------------------------------------------------
        val lines = text.lines().filterNot { l ->
            val key = l.trim().substringBefore('=').trim().lowercase()
            key == "includedapplications" || key == "excludedapplications"
        }.toMutableList()
        val apps = when (entry.splitMode) {
            // Our own app must follow the VPN in "only selected" mode so latency tests and updates measure the tunnel.
            SplitMode.INCLUDE -> entry.splitApps + selfPackage
            SplitMode.EXCLUDE -> entry.splitApps - selfPackage
            SplitMode.OFF -> emptySet()
        }
        if (entry.splitMode != SplitMode.OFF && entry.splitApps.isNotEmpty() && apps.isNotEmpty()) {
            val key = if (entry.splitMode == SplitMode.INCLUDE) "IncludedApplications" else "ExcludedApplications"
            val idx = lines.indexOfFirst { it.trim().equals("[Interface]", ignoreCase = true) }
            if (idx >= 0) lines.add(idx + 1, "$key = ${apps.joinToString(", ")}")
        }
        text = lines.joinToString("\n")

        // --- domain / IP split tunneling (rewrites AllowedIPs) -------------------------------
        if (entry.routeMode != RouteMode.OFF && entry.routeRules.isNotEmpty()) {
            val targets = resolveRules(entry.routeRules).toMutableList()
            if (entry.routeMode == RouteMode.INCLUDE) {
                if (targets.isEmpty()) throw IllegalStateException("None of the route rules could be resolved")
                // Keep the config's DNS servers reachable through the tunnel.
                Regex("(?im)^\\s*DNS\\s*=\\s*(.+)$").find(text)?.groupValues?.get(1)
                    ?.split(',')?.mapNotNull { Cidr.parse(it.trim()) }?.let { targets.addAll(it) }
            }
            text = RouteSplit.applyToConfig(text, entry.routeMode, targets)
        }
        return Config.parse(ByteArrayInputStream(text.toByteArray()))
    }

    /** IPs/CIDRs are used as-is; domains are resolved (A + AAAA) to host routes. Unresolvable domains are skipped. */
    private fun resolveRules(rules: List<String>): List<Cidr> {
        val out = LinkedHashSet<Cidr>()
        for (rule in rules) {
            val literal = Cidr.parse(rule)
            if (literal != null) {
                out.add(literal)
                continue
            }
            try {
                for (a in InetAddress.getAllByName(rule)) {
                    val bytes = a.address
                    out.add(Cidr(java.math.BigInteger(1, bytes), bytes.size * 8, bytes.size * 8))
                }
            } catch (e: Exception) {
                // skip
            }
        }
        return out.toList()
    }
}
