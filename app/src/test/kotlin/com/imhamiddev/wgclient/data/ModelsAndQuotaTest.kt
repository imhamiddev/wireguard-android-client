package com.imhamiddev.wgclient.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ModelsAndQuotaTest {
    private val GB = 1L shl 30
    private val MB = 1L shl 20

    @Test fun detectsVolumeInComments() {
        assertEquals(50 * GB, QuotaDetector.detect("# Data: 50 GB\n[Interface]"))
        assertEquals(500 * MB, QuotaDetector.detect("; Traffic limit 500MB"))
        assertEquals((1.5 * GB).toLong(), QuotaDetector.detect("# Quota 1.5 GB"))
    }

    @Test fun ignoresNonCommentsAndUnrelatedComments() {
        assertNull(QuotaDetector.detect("Data = 50 GB"))
        assertNull(QuotaDetector.detect("# note: 5 GB free"))
        assertNull(QuotaDetector.detect("[Interface]\nPrivateKey = x"))
    }

    @Test fun detectsPersianUnitsAndDigits() {
        // "# <hajm>: ۱۰۰ <gig>"
        val text = "# \u062D\u062C\u0645: \u06F1\u06F0\u06F0 \u06AF\u06CC\u06AF"
        assertEquals(100 * GB, QuotaDetector.detect(text))
    }

    @Test fun parsesUserTypedDecimals() {
        assertEquals(12.5, QuotaDetector.parseDecimal("\u06F1\u06F2\u066B\u06F5")!!, 0.0)
        assertEquals(12.5, QuotaDetector.parseDecimal("12,5")!!, 0.0)
        assertNull(QuotaDetector.parseDecimal("abc"))
    }

    @Test fun bestUnitPicksReadableUnit() {
        assertEquals(DataUnit.MB, DataUnit.best(10 * MB))
        assertEquals(DataUnit.GB, DataUnit.best(3 * GB))
        assertEquals(DataUnit.TB, DataUnit.best(2L shl 40))
    }

    @Test fun quotaLevelThresholds() {
        fun lvl(used: Long, quota: Long) = TunnelEntry("i", "n", "", quotaBytes = quota, usedBytes = used).quotaLevel()
        assertEquals(0, lvl(10, 0))
        assertEquals(0, lvl(79, 100))
        assertEquals(80, lvl(80, 100))
        assertEquals(80, lvl(99, 100))
        assertEquals(100, lvl(100, 100))
        assertEquals(100, lvl(150, 100))
    }

    @Test fun endpointHostHandlesDomainsAndIpv6() {
        fun host(ep: String) = TunnelEntry("i", "n", "[Peer]\nEndpoint = $ep\n").endpointHost
        assertEquals("vpn.example.com", host("vpn.example.com:51820"))
        assertEquals("1.2.3.4", host("1.2.3.4:51820"))
        assertEquals("2001:db8::1", host("[2001:db8::1]:51820"))
        assertNull(TunnelEntry("i", "n", "[Interface]\n").endpointHost)
    }

    @Test fun jsonRoundTripKeepsNewFields() {
        val e = TunnelEntry(
            id = "abc", name = "n", config = "c", quotaBytes = 5, usedBytes = 2,
            routeMode = RouteMode.EXCLUDE, routeRules = listOf("example.com", "10.0.0.0/8"),
            resetPeriod = ResetPeriod.MONTHLY, resetValue = 15, lastReset = "2026-12-15",
            alertLevel = 80, autoDisconnect = true,
            splitMode = SplitMode.INCLUDE, splitApps = setOf("a.b", "c.d"),
        )
        assertEquals(e, e.toJson().toTunnel())
    }

    @Test fun oldJsonWithoutNewFieldsStillLoads() {
        val json = org.json.JSONObject("""{"id":"x","name":"n","config":"c","quota":1,"used":0}""")
        val t = json.toTunnel()
        assertEquals(RouteMode.OFF, t.routeMode)
        assertEquals(ResetPeriod.NONE, t.resetPeriod)
        assertNull(t.lastReset)
    }
}
