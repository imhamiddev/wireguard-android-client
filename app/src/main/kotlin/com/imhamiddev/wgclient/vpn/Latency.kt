package com.imhamiddev.wgclient.vpn

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.net.ConnectException
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

data class LatencyResult(val avgMs: Int, val jitterMs: Int, val lossPercent: Int) {
    val failed: Boolean get() = avgMs < 0
}

object Latency {
    /** Measures round-trip time through the tunnel (our app is always routed through it, see ConfigBuilder). */
    suspend fun throughTunnel(samples: Int = 5): LatencyResult = tcp("1.1.1.1", 443, samples, 2500, false)

    /** Measures the path to a config's endpoint host: ICMP ping, falling back to TCP connect timing. */
    suspend fun endpoint(host: String): LatencyResult = withContext(Dispatchers.IO) {
        val icmp = icmp(host)
        if (icmp != null && !icmp.failed) icmp else tcp(host, 443, 3, 2500, true)
    }

    suspend fun tcp(host: String, port: Int, samples: Int, timeoutMs: Int, countRefused: Boolean): LatencyResult =
        withContext(Dispatchers.IO) {
            val times = ArrayList<Long>()
            repeat(samples) {
                val t0 = System.nanoTime()
                try {
                    Socket().use { it.connect(InetSocketAddress(host, port), timeoutMs) }
                    times += (System.nanoTime() - t0) / 1_000_000
                } catch (e: ConnectException) {
                    // A refused connection still proves the host answered; its time is a valid RTT.
                    if (countRefused && e.message?.contains("refused", ignoreCase = true) == true) {
                        times += (System.nanoTime() - t0) / 1_000_000
                    }
                } catch (e: Exception) {
                    // timeout / unreachable: counted as loss
                }
                delay(100)
            }
            summarize(times, samples)
        }

    fun summarize(times: List<Long>, total: Int): LatencyResult {
        if (times.isEmpty()) return LatencyResult(-1, 0, 100)
        val loss = ((total - times.size) * 100) / total.coerceAtLeast(1)
        return LatencyResult(times.average().roundToInt(), (times.max() - times.min()).toInt(), loss)
    }

    /** Parses `ping` output ("rtt min/avg/max/mdev = a/b/c/d ms", "x% packet loss"). */
    fun parsePing(out: String): LatencyResult? {
        val rtt = Regex("""=\s*([\d.]+)/([\d.]+)/([\d.]+)""").find(out)
        val loss = Regex("""(\d+)%\s*packet loss""").find(out)?.groupValues?.get(1)?.toIntOrNull()
        if (rtt == null && loss == null) return null
        if (rtt == null) return LatencyResult(-1, 0, loss ?: 100)
        val min = rtt.groupValues[1].toDouble()
        val avg = rtt.groupValues[2].toDouble()
        val max = rtt.groupValues[3].toDouble()
        return LatencyResult(avg.roundToInt(), (max - min).roundToInt(), loss ?: 0)
    }

    private fun icmp(host: String): LatencyResult? = try {
        val p = ProcessBuilder("ping", "-c", "3", "-W", "2", host).redirectErrorStream(true).start()
        val out = p.inputStream.bufferedReader().readText()
        if (!p.waitFor(10, TimeUnit.SECONDS)) p.destroy()
        parsePing(out)
    } catch (e: Exception) {
        null
    }
}
