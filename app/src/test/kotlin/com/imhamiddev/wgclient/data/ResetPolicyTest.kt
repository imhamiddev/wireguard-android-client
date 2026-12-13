package com.imhamiddev.wgclient.data

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ResetPolicyTest {
    private fun d(s: String) = LocalDate.parse(s)
    private fun entry(period: ResetPeriod, value: Int, last: String?) =
        TunnelEntry(id = "abc", name = "t", config = "", resetPeriod = period, resetValue = value, lastReset = last)

    @Test fun monthlyDay31ClampsToShortMonths() {
        assertEquals(d("2027-01-31"), ResetPolicy.latest(ResetPeriod.MONTHLY, 31, null, d("2027-02-15")))
        assertEquals(d("2027-02-28"), ResetPolicy.next(ResetPeriod.MONTHLY, 31, null, d("2027-02-15")))
        assertEquals(d("2028-02-29"), ResetPolicy.next(ResetPeriod.MONTHLY, 31, null, d("2028-02-15"))) // leap year
    }

    @Test fun monthlyOnTheBoundaryDay() {
        assertEquals(d("2026-12-15"), ResetPolicy.latest(ResetPeriod.MONTHLY, 15, null, d("2026-12-15")))
        assertEquals(d("2027-01-15"), ResetPolicy.next(ResetPeriod.MONTHLY, 15, null, d("2026-12-15")))
    }

    @Test fun monthlyAcrossYearEnd() {
        assertEquals(d("2026-12-20"), ResetPolicy.latest(ResetPeriod.MONTHLY, 20, null, d("2027-01-05")))
    }

    @Test fun everyNDaysCountsFromTheAnchor() {
        assertEquals(d("2026-12-08"), ResetPolicy.latest(ResetPeriod.DAYS, 7, d("2026-12-01"), d("2026-12-13")))
        assertEquals(d("2026-12-15"), ResetPolicy.next(ResetPeriod.DAYS, 7, d("2026-12-01"), d("2026-12-13")))
        assertEquals(d("2026-12-13"), ResetPolicy.latest(ResetPeriod.DAYS, 7, d("2026-12-13"), d("2026-12-13")))
    }

    @Test fun offHasNoBoundaries() {
        assertNull(ResetPolicy.latest(ResetPeriod.NONE, 1, null, d("2026-12-13")))
        assertNull(ResetPolicy.next(ResetPeriod.NONE, 1, null, d("2026-12-13")))
        assertNull(ResetPolicy.dueBoundary(entry(ResetPeriod.NONE, 1, null), d("2026-12-13")))
    }

    @Test fun dueOnlyWhenABoundaryPassedSinceLastReset() {
        val today = d("2026-12-13")
        assertEquals(d("2026-12-01"), ResetPolicy.dueBoundary(entry(ResetPeriod.MONTHLY, 1, "2026-11-01"), today))
        assertNull(ResetPolicy.dueBoundary(entry(ResetPeriod.MONTHLY, 1, "2026-12-01"), today))
        assertEquals(d("2026-12-08"), ResetPolicy.dueBoundary(entry(ResetPeriod.DAYS, 7, "2026-12-01"), today))
    }

    @Test fun enablingTheScheduleDoesNotResetImmediately() {
        val today = d("2026-12-13")
        assertEquals(d("2026-11-15"), ResetPolicy.initial(ResetPeriod.MONTHLY, 15, today))
        assertEquals(today, ResetPolicy.initial(ResetPeriod.DAYS, 30, today))
        val e = entry(ResetPeriod.MONTHLY, 15, ResetPolicy.initial(ResetPeriod.MONTHLY, 15, today)!!.toString())
        assertNull(ResetPolicy.dueBoundary(e, today))
    }
}
