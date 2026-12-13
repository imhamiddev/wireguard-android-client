package com.imhamiddev.wgclient.vpn

import com.imhamiddev.wgclient.data.RouteMode
import java.math.BigInteger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RouteSplitTest {
    private fun c(s: String) = Cidr.parse(s)!!

    private val config = """
        [Interface]
        PrivateKey = x
        Address = 10.0.0.2/32

        [Peer]
        PublicKey = y
        AllowedIPs = 0.0.0.0/0, ::/0
        Endpoint = 1.2.3.4:51820
    """.trimIndent()

    private fun allowedLines(text: String) = text.lines().filter { it.trim().startsWith("AllowedIPs") }

    @Test fun parseAcceptsIpsAndCidrs() {
        assertEquals(24, c("192.168.1.77/24").prefix)
        assertEquals("192.168.1.0/24", c("192.168.1.77/24").toString())
        assertEquals(32, c("8.8.8.8").prefix)
        assertEquals(128, c("2001:db8::1").prefix)
    }

    @Test fun parseRejectsGarbageWithoutDns() {
        assertNull(Cidr.parse("999.1.1.1"))
        assertNull(Cidr.parse("example.com"))
        assertNull(Cidr.parse("1.2.3.4/33"))
        assertNull(Cidr.parse("1.2.3.4/x"))
        assertNull(Cidr.parse(""))
    }

    @Test fun containsAndOverlap() {
        assertTrue(c("10.0.0.0/8").contains(c("10.1.2.3")))
        assertFalse(c("10.0.0.0/8").contains(c("11.0.0.0/8")))
        assertFalse(c("10.0.0.0/8").overlaps(c("2001:db8::/32")))
    }

    @Test fun subtractIpv4RemovesExactlyTheExcludedRange() {
        val ex = c("10.0.0.0/8")
        val parts = RouteSplit.subtract(c("0.0.0.0/0"), ex)
        assertEquals(8, parts.size)
        assertTrue(parts.none { it.overlaps(ex) })
        val total = parts.fold(BigInteger.ZERO) { a, p -> a + p.size() }
        assertEquals(BigInteger.ONE.shiftLeft(32) - BigInteger.ONE.shiftLeft(24), total)
    }

    @Test fun subtractIpv6() {
        val parts = RouteSplit.subtract(c("::/0"), c("2001:db8::/32"))
        val total = parts.fold(BigInteger.ZERO) { a, p -> a + p.size() }
        assertEquals(BigInteger.ONE.shiftLeft(128) - BigInteger.ONE.shiftLeft(96), total)
    }

    @Test fun subtractDisjointOrContained() {
        assertEquals(listOf(c("10.0.0.0/8")), RouteSplit.subtract(c("10.0.0.0/8"), c("11.0.0.0/8")))
        assertTrue(RouteSplit.subtract(c("10.1.0.0/16"), c("10.0.0.0/8")).isEmpty())
    }

    @Test fun normalizeRules() {
        assertEquals("example.com", RouteSplit.normalize("HTTPS://www.Example.com/some/path"))
        assertEquals("sub.example.co.uk", RouteSplit.normalize("*.sub.example.co.uk"))
        assertEquals("192.168.1.5/32", RouteSplit.normalize("192.168.1.5"))
        assertEquals("10.0.0.0/8", RouteSplit.normalize("10.0.0.1/8"))
        assertNull(RouteSplit.normalize("not a domain"))
        assertNull(RouteSplit.normalize("localhost"))
        assertNull(RouteSplit.normalize(""))
    }

    @Test fun excludeRewritesAllowedIps() {
        val out = RouteSplit.applyToConfig(config, RouteMode.EXCLUDE, listOf(c("10.0.0.0/8")))
        val line = allowedLines(out).single()
        assertTrue(line.contains("11.0.0.0/8"))
        assertFalse(line.contains("10.0.0.0/8"))
        assertTrue(line.contains("0:0:0:0:0:0:0:0/0")) // IPv6 default route untouched
        val v4 = line.substringAfter('=').split(',').mapNotNull { Cidr.parse(it.trim()) }.filter { it.bits == 32 }
        assertEquals(BigInteger.ONE.shiftLeft(32) - BigInteger.ONE.shiftLeft(24), v4.fold(BigInteger.ZERO) { a, p -> a + p.size() })
        assertTrue(out.contains("Endpoint = 1.2.3.4:51820"))
    }

    @Test fun includeKeepsOnlyTargets() {
        val out = RouteSplit.applyToConfig(config, RouteMode.INCLUDE, listOf(c("8.8.8.0/24"), c("1.1.1.1")))
        assertEquals(listOf("AllowedIPs = 8.8.8.0/24, 1.1.1.1/32"), allowedLines(out))
    }

    @Test fun multipleAllowedIpsLinesAreMerged() {
        val multi = config.replace("AllowedIPs = 0.0.0.0/0, ::/0", "AllowedIPs = 0.0.0.0/0\nAllowedIPs = ::/0")
        val out = RouteSplit.applyToConfig(multi, RouteMode.EXCLUDE, listOf(c("192.168.0.0/16")))
        assertEquals(1, allowedLines(out).size)
    }

    @Test fun eachPeerIsRewrittenIndependently() {
        val two = config + "\n\n[Peer]\nPublicKey = z\nAllowedIPs = 10.9.0.0/16\n"
        val out = RouteSplit.applyToConfig(two, RouteMode.EXCLUDE, listOf(c("10.9.1.0/24")))
        val lines = allowedLines(out)
        assertEquals(2, lines.size)
        assertFalse(lines[1].contains("10.9.0.0/16"))
        assertTrue(lines[1].contains("10.9.0.0/24"))
    }

    @Test fun unparsableAllowedIpsLeavesTextUntouched() {
        val bad = config.replace("0.0.0.0/0, ::/0", "garbage")
        assertEquals(bad, RouteSplit.applyToConfig(bad, RouteMode.EXCLUDE, listOf(c("10.0.0.0/8"))))
    }

    @Test fun offModeIsNoOp() {
        assertEquals(config, RouteSplit.applyToConfig(config, RouteMode.OFF, listOf(c("10.0.0.0/8"))))
        assertNotNull(Cidr.parse("0.0.0.0/0"))
    }
}
