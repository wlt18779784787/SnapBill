package org.snapbill.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class BudgetMathTest {
    @Test
    fun monthlyBudgetStaysTheSameInMonthMode() {
        val period = Period(PeriodMode.MONTH, 2026, 12)
        assertEquals(5000.0, BudgetMath.totalForPeriod(5000.0, period), 0.001)
    }

    @Test
    fun monthlyBudgetScalesForYearMode() {
        val period = Period(PeriodMode.YEAR, 2026, 12)
        assertEquals(60000.0, BudgetMath.totalForPeriod(5000.0, period), 0.001)
    }

    @Test
    fun remainingBudgetCanBecomeNegativeWhenOverBudget() {
        assertEquals(-320.5, BudgetMath.remaining(2000.0, 2320.5), 0.001)
    }

    @Test
    fun invalidMonthlyBudgetIsTreatedAsUnset() {
        val period = Period(PeriodMode.MONTH, 2026, 12)
        assertEquals(0.0, BudgetMath.totalForPeriod(-10.0, period), 0.001)
    }

    @Test
    fun weeklyBudgetUsesSevenDayShare() {
        val period = Period.current(PeriodMode.WEEK)
        assertEquals(5000.0 * 7 / 30.0, BudgetMath.totalForPeriod(5000.0, period), 0.001)
    }

    @Test
    fun customBudgetUsesExplicitInclusiveDateRange() {
        val period = Period.custom("2026-12-01", "2026-12-10")
        assertEquals(5000.0 * 10 / 30.0, BudgetMath.totalForPeriod(5000.0, period), 0.001)
    }

    @Test
    fun customPeriodSortsReversedDates() {
        val period = Period.custom("2026-12-20", "2026-12-01")
        assertEquals("2026-12-01", period.startDate)
        assertEquals("2026-12-20", period.endDate)
    }

    @Test
    fun todayPreviousAndNextMoveOneCalendarDay() {
        val period = Period(PeriodMode.TODAY, 2026, 12, "2026-12-23", "2026-12-23")
        assertEquals("2026-12-22", period.previous().startDate)
        assertEquals("2026-12-24", period.next().startDate)
    }

    @Test
    fun weekPreviousAndNextKeepSevenDayRanges() {
        val period = Period(PeriodMode.WEEK, 2026, 12, "2026-12-14", "2026-12-20")
        val previous = period.previous()
        val next = period.next()
        assertEquals("2026-12-07", previous.startDate)
        assertEquals("2026-12-13", previous.endDate)
        assertEquals("2026-12-21", next.startDate)
        assertEquals("2026-12-27", next.endDate)
    }
}
