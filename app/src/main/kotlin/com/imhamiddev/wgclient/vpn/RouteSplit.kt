package com.imhamiddev.wgclient.vpn

import com.imhamiddev.wgclient.data.RouteMode
import java.math.BigInteger
import java.net.InetAddress

/** An IPv4 or IPv6 network. [base] is the address as an unsigned integer, [bits] is 32 or 128. */
data class Cidr(val base: BigInteger, val bits: Int, val prefix: Int) {
    private fun mask(): BigInteger =
        if (prefix == 0) BigInteger.ZERO
        else BigInteger.ONE.shiftLeft(prefix).subtract(BigInteger.ONE).shiftLeft(bits - prefix)

    fun network(): Cidr = copy(base = base.and(mask()))

    fun contains(o: Cidr): Boolean =
        bits == o.bits && prefix <= o.prefix && o.base.and(mask()) == base.and(mask())

    fun overlaps(o: Cidr): Boolean = contains(o) || o.contains(this)

    fun halves(): List<Cidr> {
        require(prefix < bits)
        val n = network()
        val p = prefix + 1
        return listOf(Cidr(n.base, bits, p), Cidr(n.base.setBit(bits - p), bits, p))
    }

    /** Number of addresses covered. */
    fun size(): BigInteger = BigInteger.ONE.shiftLeft(bits - prefix)

    override fun toString(): String {
        val len = bits / 8
        val out = ByteArray(len)
        val src = base.toByteArray()
        val n = minOf(src.size, len)
        System.arraycopy(src, src.size - n, out, len - n, n)
        return InetAddress.getByAddress(out).hostAddress + "/" + prefix
    }

    companion object {
        private val v4 = Regex("""^\d{1,3}(\.\d{1,3}){3}$""")
        private val v6 = Regex("""^[0-9a-fA-F:.]+$""")

        /** Parses an IP literal or CIDR. Never performs DNS lookups. Returns null if invalid. */
        fun parse(text: String): Cidr? {
            val t = text.trim()
            val slash = t.indexOf('/')
            val host = if (slash >= 0) t.substring(0, slash) else t
            val isV4 = v4.matches(host) && host.split('.').all { it.toInt() in 0..255 }
            val isV6 = !v4.matches(host) && host.contains(':') && v6.matches(host)
            if (!isV4 && !isV6) return null
            val addr = try { InetAddress.getByName(host) } catch (e: Exception) { return null }
            val bytes = addr.address
            val bits = bytes.size * 8
            val prefix = if (slash >= 0) (t.substring(slash + 1).toIntOrNull() ?: return null) else bits
            if (prefix !in 0..bits) return null
            return Cidr(BigInteger(1, bytes), bits, prefix).network()
        }
    }
}

object RouteSplit {
    private val domainRe = Regex("""^(?=.{1,253}$)([a-z0-9_]([a-z0-9_-]{0,61}[a-z0-9_])?\.)+[a-z0-9-]{2,63}$""")

    /** Returns a normalized rule (IP/CIDR canonical form, or lowercase domain), or null when invalid. */
    fun normalize(raw: String): String? {
        var t = raw.trim().lowercase()
        if (t.isEmpty()) return null
        Cidr.parse(t)?.let { return if (t.contains('/')) it.toString() else it.toString().substringBefore('/') + "/" + it.prefix }
        t = t.removePrefix("https://").removePrefix("http://").substringBefore('/').substringBefore(':').removePrefix("*.").removePrefix("www.").trim('.')
        return if (domainRe.matches(t)) t else null
    }

    fun isIpRule(rule: String): Boolean = Cidr.parse(rule) != null

    /** Removes [ex] from [a]; the result is a list of networks covering a \ ex. */
    fun subtract(a: Cidr, ex: Cidr): List<Cidr> = when {
        a.bits != ex.bits || !a.overlaps(ex) -> listOf(a)
        ex.contains(a) -> emptyList()
        else -> a.halves().flatMap { subtract(it, ex) }
    }

    fun transform(allowed: List<Cidr>, mode: RouteMode, targets: List<Cidr>): List<Cidr> = when (mode) {
        RouteMode.OFF -> allowed
        RouteMode.EXCLUDE -> targets.fold(allowed) { acc, ex -> acc.flatMap { subtract(it, ex) } }
        RouteMode.INCLUDE -> buildList {
            for (t in targets) for (a in allowed) {
                if (a.contains(t)) add(t) else if (t.contains(a)) add(a)
            }
        }.distinct()
    }

    /**
     * Rewrites every peer's AllowedIPs according to [mode]/[targets].
     * Returns the text unchanged when it contains no parsable AllowedIPs.
     */
    fun applyToConfig(text: String, mode: RouteMode, targets: List<Cidr>): String {
        if (mode == RouteMode.OFF) return text
        val lines = text.replace("\r\n", "\n").lines()
        data class PeerInfo(var firstLine: Int = -1, val lineIdx: MutableList<Int> = mutableListOf(), val allowed: MutableList<Cidr> = mutableListOf())
        val peers = mutableListOf<PeerInfo>()
        var inPeer = false
        for ((i, raw) in lines.withIndex()) {
            val t = raw.trim()
            if (t.startsWith("[")) {
                inPeer = t.equals("[Peer]", ignoreCase = true)
                if (inPeer) peers.add(PeerInfo())
                continue
            }
            if (!inPeer) continue
            val key = t.substringBefore('=').trim()
            if (!key.equals("AllowedIPs", ignoreCase = true) || !t.contains('=')) continue
            val value = t.substringAfter('=').substringBefore('#')
            val cur = peers.last()
            for (part in value.split(',')) {
                val p = part.trim()
                if (p.isEmpty()) continue
                cur.allowed.add(Cidr.parse(p) ?: return text)
            }
            if (cur.firstLine < 0) cur.firstLine = i
            cur.lineIdx.add(i)
        }
        val drop = HashSet<Int>()
        val replace = HashMap<Int, String>()
        for (p in peers) {
            if (p.firstLine < 0) continue
            val result = transform(p.allowed, mode, targets)
            val value = if (result.isEmpty()) "127.0.0.1/32" else result.joinToString(", ")
            replace[p.firstLine] = "AllowedIPs = $value"
            p.lineIdx.drop(1).forEach { drop.add(it) }
        }
        return lines.withIndex().filter { it.index !in drop }.joinToString("\n") { (i, l) -> replace[i] ?: l }
    }
}
