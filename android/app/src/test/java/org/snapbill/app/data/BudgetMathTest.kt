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
}
