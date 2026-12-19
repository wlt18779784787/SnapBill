package org.snapbill.app.data

import java.util.Calendar

enum class PeriodMode { MONTH, YEAR }

/**
 * A selected accounting period. In MONTH mode [month] is 1..12; in YEAR mode [month]
 * is kept only so switching back to month mode remembers the last picked month.
 */
data class Period(
    val mode: PeriodMode,
    val year: Int,
    val month: Int
) {
    fun previous(): Period = when (mode) {
        PeriodMode.MONTH ->
            if (month <= 1) Period(PeriodMode.MONTH, year - 1, 12)
            else Period(PeriodMode.MONTH, year, month - 1)
        PeriodMode.YEAR -> Period(PeriodMode.YEAR, year - 1, month)
    }

    fun next(): Period = when (mode) {
        PeriodMode.MONTH ->
            if (month >= 12) Period(PeriodMode.MONTH, year + 1, 1)
            else Period(PeriodMode.MONTH, year, month + 1)
        PeriodMode.YEAR -> Period(PeriodMode.YEAR, year + 1, month)
    }

    fun withMode(newMode: PeriodMode): Period = copy(mode = newMode)

    fun label(): String = when (mode) {
        PeriodMode.MONTH -> "${year}年${month}月"
        PeriodMode.YEAR -> "${year}年"
    }

    fun range(): Pair<String, String> = when (mode) {
        PeriodMode.MONTH -> org.snapbill.app.util.TimeUtils.monthRange(year, month)
        PeriodMode.YEAR -> org.snapbill.app.util.TimeUtils.yearRange(year)
    }

    companion object {
        fun current(mode: PeriodMode = PeriodMode.MONTH): Period {
            val now = Calendar.getInstance()
            return Period(mode, now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1)
        }
    }
}
