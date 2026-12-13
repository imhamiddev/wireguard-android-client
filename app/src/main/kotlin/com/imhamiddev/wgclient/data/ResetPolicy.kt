package com.imhamiddev.wgclient.data

import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/** Pure date logic for periodic data-volume resets (unit-tested). */
object ResetPolicy {
    private fun boundaryIn(ym: YearMonth, day: Int): LocalDate = ym.atDay(day.coerceIn(1, ym.lengthOfMonth()))

    /** Most recent reset boundary on or before [today]; null when resets are off. */
    fun latest(period: ResetPeriod, value: Int, lastReset: LocalDate?, today: LocalDate): LocalDate? = when (period) {
        ResetPeriod.NONE -> null
        ResetPeriod.MONTHLY -> {
            val d = value.coerceIn(1, 31)
            val thisMonth = boundaryIn(YearMonth.from(today), d)
            if (!thisMonth.isAfter(today)) thisMonth else boundaryIn(YearMonth.from(today).minusMonths(1), d)
        }
        ResetPeriod.DAYS -> {
            val n = value.coerceAtLeast(1).toLong()
            val anchor = lastReset ?: today
            if (today.isBefore(anchor)) anchor else anchor.plusDays(n * (ChronoUnit.DAYS.between(anchor, today) / n))
        }
    }

    /** Next reset date after [today]; null when resets are off. */
    fun next(period: ResetPeriod, value: Int, lastReset: LocalDate?, today: LocalDate): LocalDate? = when (period) {
        ResetPeriod.NONE -> null
        ResetPeriod.MONTHLY -> {
            val d = value.coerceIn(1, 31)
            val thisMonth = boundaryIn(YearMonth.from(today), d)
            if (thisMonth.isAfter(today)) thisMonth else boundaryIn(YearMonth.from(today).plusMonths(1), d)
        }
        ResetPeriod.DAYS -> latest(period, value, lastReset, today)!!.plusDays(value.coerceAtLeast(1).toLong())
    }

    /** Boundary to record when the schedule is first enabled, so no reset fires immediately. */
    fun initial(period: ResetPeriod, value: Int, today: LocalDate): LocalDate? = when (period) {
        ResetPeriod.NONE -> null
        ResetPeriod.MONTHLY -> latest(period, value, null, today)
        ResetPeriod.DAYS -> today
    }

    /** If a reset is due for [e], returns the boundary date to store as its new lastReset. */
    fun dueBoundary(e: TunnelEntry, today: LocalDate): LocalDate? {
        val last = e.lastReset?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val l = latest(e.resetPeriod, e.resetValue, last, today) ?: return null
        return if (last == null || last.isBefore(l)) l else null
    }

    fun nextFor(e: TunnelEntry, today: LocalDate): LocalDate? {
        val last = e.lastReset?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        return next(e.resetPeriod, e.resetValue, last, today)
    }
}
