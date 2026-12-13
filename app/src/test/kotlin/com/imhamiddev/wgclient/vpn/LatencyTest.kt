package com.imhamiddev.wgclient.vpn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LatencyTest {
    @Test fun parsesSuccessfulPing() {
        val out = """
            3 packets transmitted, 3 received, 0% packet loss, time 2003ms
            rtt min/avg/max/mdev = 10.1/12.4/15.0/2.0 ms
        """.trimIndent()
        val r = Latency.parsePing(out)!!
        assertEquals(12, r.avgMs)
        assertEquals(5, r.jitterMs)
        assertEquals(0, r.lossPercent)
        assertFalse(r.failed)
    }

    @Test fun parsesTotalLossAsFailure() {
        val r = Latency.parsePing("3 packets transmitted, 0 received, 100% packet loss, time 2050ms")!!
        assertTrue(r.failed)
        assertEquals(100, r.lossPercent)
    }

    @Test fun unknownOutputIsNull() {
        assertNull(Latency.parsePing("ping: unknown host nope.invalid"))
    }

    @Test fun summarizeComputesAverageJitterAndLoss() {
        val r = Latency.summarize(listOf(10, 20, 30), 4)
        assertEquals(20, r.avgMs)
        assertEquals(20, r.jitterMs)
        assertEquals(25, r.lossPercent)
        assertNotNull(r)
        assertTrue(Latency.summarize(emptyList(), 3).failed)
    }
}
