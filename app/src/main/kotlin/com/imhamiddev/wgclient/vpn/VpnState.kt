package com.imhamiddev.wgclient.vpn

enum class Status { DISCONNECTED, CONNECTING, CONNECTED, DISCONNECTING }

data class VpnState(
    val status: Status = Status.DISCONNECTED,
    val activeId: String? = null,
    /** SystemClock.elapsedRealtime() at connection time. */
    val connectedAt: Long = 0L,
    val downBps: Long = 0L,
    val upBps: Long = 0L,
    val sessionRx: Long = 0L,
    val sessionTx: Long = 0L,
    val downHistory: List<Long> = emptyList(),
    val upHistory: List<Long> = emptyList(),
)
