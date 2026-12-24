package org.snapbill.app.data

import android.content.Context

object BudgetMath {
    private const val MONTHS_PER_YEAR = 12.0

    fun totalForPeriod(monthlyBudget: Double, period: Period): Double {
        val safeMonthly = monthlyBudget.takeIf { it.isFinite() && it > 0.0 } ?: 0.0
        return when (period.mode) {
            PeriodMode.MONTH -> safeMonthly
            PeriodMode.TODAY, PeriodMode.WEEK -> {
                val range = period.range()
                val days = daysBetween(range.first, range.second).coerceIn(1, 31)
                safeMonthly * (days / 30.0)
            }
            PeriodMode.YEAR -> safeMonthly * MONTHS_PER_YEAR
            PeriodMode.CUSTOM -> {
                val days = if (period.startDate.isBlank() || period.endDate.isBlank()) {
                    30
                } else {
                    daysBetween(period.startDate, period.endDate)
                }
                safeMonthly * (days / 30.0)
            }
        }
    }

    private fun daysBetween(start: String, end: String): Int {
        val format = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
        val first = format.parse(start.take(10))?.time ?: return 30
        val last = format.parse(end.take(10))?.time ?: first
        return ((last - first) / 86_400_000L + 1).toInt().coerceAtLeast(1)
    }

    fun remaining(totalBudget: Double, expense: Double): Double =
        totalBudget - expense
}

object BudgetStore {
    private const val PREFS = "budget_settings"
    private const val KEY_MONTHLY_TOTAL = "monthly_total"

    fun getMonthlyTotal(context: Context): Double {
        val raw = prefs(context).getString(KEY_MONTHLY_TOTAL, null) ?: return 0.0
        return raw.toDoubleOrNull()
            ?.takeIf { it.isFinite() && it > 0.0 }
            ?: 0.0
    }

    fun setMonthlyTotal(context: Context, amount: Double) {
        require(amount.isFinite() && amount > 0.0) { "预算金额必须大于 0" }
        prefs(context).edit().putString(KEY_MONTHLY_TOTAL, amount.toString()).apply()
    }

    fun clear(context: Context) {
        prefs(context).edit().remove(KEY_MONTHLY_TOTAL).apply()
    }

    fun getPeriodTotal(context: Context, period: Period): Double =
        BudgetMath.totalForPeriod(getMonthlyTotal(context), period)

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
