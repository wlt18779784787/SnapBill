package org.snapbill.app.data

import org.snapbill.app.util.TimeUtils
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

enum class PeriodMode { TODAY, WEEK, MONTH, YEAR, CUSTOM }

data class Period(
    val mode: PeriodMode,
    val year: Int,
    val month: Int,
    val startDate: String = "",
    val endDate: String = ""
) {
    fun previous(): Period = when (mode) {
        PeriodMode.TODAY -> dayOffset(-1)
        PeriodMode.WEEK -> dayOffset(-7)
        PeriodMode.MONTH -> if (month <= 1) {
            Period(PeriodMode.MONTH, year - 1, 12)
        } else {
            Period(PeriodMode.MONTH, year, month - 1)
        }
        PeriodMode.YEAR -> Period(PeriodMode.YEAR, year - 1, month)
        PeriodMode.CUSTOM -> {
            val days = daysBetween(startDate, endDate).coerceAtLeast(1)
            dayOffset(-days)
        }
    }

    fun next(): Period = when (mode) {
        PeriodMode.TODAY -> dayOffset(1)
        PeriodMode.WEEK -> dayOffset(7)
        PeriodMode.MONTH -> if (month >= 12) {
            Period(PeriodMode.MONTH, year + 1, 1)
        } else {
            Period(PeriodMode.MONTH, year, month + 1)
        }
        PeriodMode.YEAR -> Period(PeriodMode.YEAR, year + 1, month)
        PeriodMode.CUSTOM -> {
            val days = daysBetween(startDate, endDate).coerceAtLeast(1)
            dayOffset(days)
        }
    }

    fun withMode(newMode: PeriodMode): Period = when (newMode) {
        PeriodMode.YEAR -> Period(PeriodMode.YEAR, year, month)
        PeriodMode.MONTH -> Period(PeriodMode.MONTH, year, month)
        PeriodMode.TODAY, PeriodMode.WEEK -> Period.current(newMode)
        PeriodMode.CUSTOM -> this
    }

    fun label(): String = when (mode) {
        PeriodMode.TODAY -> "今天"
        PeriodMode.WEEK -> "本周"
        PeriodMode.MONTH -> "${year}年${month}月"
        PeriodMode.YEAR -> "${year}年"
        PeriodMode.CUSTOM -> "$startDate 至 $endDate"
    }

    fun range(): Pair<String, String> = when (mode) {
        PeriodMode.TODAY -> if (startDate.isNotBlank()) {
            "${startDate.take(10)} 00:00" to "${startDate.take(10)} 23:59"
        } else {
            TimeUtils.billTimeRange("today")
        }
        PeriodMode.WEEK -> if (startDate.isNotBlank() && endDate.isNotBlank()) {
            "${startDate.take(10)} 00:00" to "${endDate.take(10)} 23:59"
        } else {
            val (nowStart, nowEnd) = TimeUtils.billTimeRange("today")
            val endCal = Calendar.getInstance().apply {
                time = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).parse(nowEnd) ?: return@apply
                add(Calendar.DAY_OF_YEAR, 6)
            }
            nowStart to SimpleDateFormat("yyyy-MM-dd 23:59", Locale.US).format(endCal.time)
        }
        PeriodMode.MONTH -> TimeUtils.monthRange(year, month)
        PeriodMode.YEAR -> TimeUtils.yearRange(year)
        PeriodMode.CUSTOM -> "${startDate.takeIf { it.isNotBlank() } ?: "${year}-01-01"} 00:00" to
            "${endDate.takeIf { it.isNotBlank() } ?: "${year}-12-31"} 23:59"
    }

    private fun dayOffset(days: Int): Period {
        val (start, end) = range()
        val format = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val parser = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        val startCal = Calendar.getInstance().apply {
            time = parser.parse(start) ?: return Period.current(PeriodMode.TODAY)
            add(Calendar.DAY_OF_YEAR, days)
        }
        val endCal = startCal.clone() as Calendar
        endCal.add(Calendar.DAY_OF_YEAR, if (mode == PeriodMode.WEEK) 6 else 0)
        return Period(
            mode = mode,
            year = startCal.get(Calendar.YEAR),
            month = startCal.get(Calendar.MONTH) + 1,
            startDate = format.format(startCal.time),
            endDate = format.format(endCal.time)
        )
    }

    private fun daysBetween(start: String, end: String): Int {
        val format = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val first = runCatching { format.parse(start) }.getOrNull() ?: return 1
        val last = runCatching { format.parse(end) }.getOrNull() ?: return 1
        return ((last.time - first.time) / 86_400_000L).toInt() + 1
    }

    companion object {
        fun current(mode: PeriodMode = PeriodMode.MONTH): Period {
            val now = Calendar.getInstance()
            val year = now.get(Calendar.YEAR)
            val month = now.get(Calendar.MONTH) + 1
            return when (mode) {
                PeriodMode.TODAY -> {
                    val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(now.time)
                    Period(mode, year, month, startDate = today, endDate = today)
                }
                PeriodMode.WEEK -> {
                    val monday = now.clone() as Calendar
                    val daysSinceMonday = (now.get(Calendar.DAY_OF_WEEK) + 5) % 7
                    monday.add(Calendar.DAY_OF_YEAR, -daysSinceMonday)
                    val mondayText = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(monday.time)
                    monday.add(Calendar.DAY_OF_YEAR, 6)
                    val sundayText = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(monday.time)
                    Period(mode, year, month, startDate = mondayText, endDate = sundayText)
                }
                else -> Period(mode, year, month)
            }
        }

        fun custom(startDate: String, endDate: String): Period {
            val start = if (startDate <= endDate) startDate else endDate
            val end = if (startDate <= endDate) endDate else startDate
            val year = start.take(4).toIntOrNull() ?: Calendar.getInstance().get(Calendar.YEAR)
            val month = start.drop(5).take(2).toIntOrNull() ?: 1
            return Period(PeriodMode.CUSTOM, year, month, start, end)
        }
    }
}
