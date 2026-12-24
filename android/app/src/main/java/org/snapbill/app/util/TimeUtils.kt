package org.snapbill.app.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object TimeUtils {

    const val BILL_TIME_PATTERN = "yyyy-MM-dd HH:mm"

    private fun billFormat(): SimpleDateFormat =
        SimpleDateFormat(BILL_TIME_PATTERN, Locale.US).apply { isLenient = false }

    fun nowBillTime(): String = SimpleDateFormat(BILL_TIME_PATTERN, Locale.US).format(Date())

    fun updateDate(date: String, original: String?): String {
        val originalCalendar = Calendar.getInstance().apply {
            time = parseBillTime(original) ?: Date()
        }
        val parts = date.split("-").mapNotNull { it.toIntOrNull() }
        if (parts.size != 3) return normalizeBillTime(original)
        return Calendar.getInstance().apply {
            set(Calendar.YEAR, parts[0])
            set(Calendar.MONTH, parts[1] - 1)
            set(Calendar.DAY_OF_MONTH, parts[2])
            set(Calendar.HOUR_OF_DAY, originalCalendar.get(Calendar.HOUR_OF_DAY))
            set(Calendar.MINUTE, originalCalendar.get(Calendar.MINUTE))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.let { SimpleDateFormat(BILL_TIME_PATTERN, Locale.US).format(it.time) }
    }

    fun parseBillTime(value: String?): Date? {
        if (value.isNullOrBlank()) return null
        return try {
            billFormat().parse(value.trim())
        } catch (_: Exception) {
            null
        }
    }

    /** Keeps a valid YYYY-MM-DD HH:mm value, otherwise falls back to now. */
    fun normalizeBillTime(value: String?): String {
        val parsed = parseBillTime(value) ?: return nowBillTime()
        return SimpleDateFormat(BILL_TIME_PATTERN, Locale.US).format(parsed)
    }

    fun formatForDisplay(billTime: String): String {
        val date = parseBillTime(billTime) ?: return billTime
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply { time = date }
        val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }

        val sameDay = target.get(Calendar.YEAR) == now.get(Calendar.YEAR) &&
            target.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR)
        val isYesterday = target.get(Calendar.YEAR) == yesterday.get(Calendar.YEAR) &&
            target.get(Calendar.DAY_OF_YEAR) == yesterday.get(Calendar.DAY_OF_YEAR)
        val sameYear = target.get(Calendar.YEAR) == now.get(Calendar.YEAR)
        val hm = SimpleDateFormat("HH:mm", Locale.US).format(date)

        return when {
            sameDay -> "今天 $hm"
            isYesterday -> "昨天 $hm"
            sameYear -> SimpleDateFormat("MM-dd HH:mm", Locale.US).format(date)
            else -> SimpleDateFormat(BILL_TIME_PATTERN, Locale.US).format(date)
        }
    }

    fun currentYearMonthLabel(): String {
        val now = Calendar.getInstance()
        return "${now.get(Calendar.YEAR)}年${now.get(Calendar.MONTH) + 1}月"
    }

    /** Returns an inclusive [start, end] bill_time string range for today/week/month/year. */
    fun billTimeRange(rangeType: String): Pair<String, String> {
        val now = Calendar.getInstance()
        val start = Calendar.getInstance().apply {
            time = now.time
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        when (rangeType) {
            "week" -> {
                // Monday is the first day of the week.
                val daysSinceMonday = (now.get(Calendar.DAY_OF_WEEK) + 5) % 7
                start.add(Calendar.DAY_OF_YEAR, -daysSinceMonday)
            }
            "month" -> start.set(Calendar.DAY_OF_MONTH, 1)
            "year" -> {
                start.set(Calendar.MONTH, Calendar.JANUARY)
                start.set(Calendar.DAY_OF_MONTH, 1)
            }
            else -> { /* today */ }
        }
        val fmt = SimpleDateFormat(BILL_TIME_PATTERN, Locale.US)
        return fmt.format(start.time) to fmt.format(now.time)
    }

    /** Inclusive [start, end] bill_time range for a given month (1..12). */
    fun monthRange(year: Int, month: Int): Pair<String, String> {
        val fmt = SimpleDateFormat(BILL_TIME_PATTERN, Locale.US)
        val start = Calendar.getInstance().apply {
            clear()
            set(year, month - 1, 1, 0, 0, 0)
        }
        val lastDay = start.getActualMaximum(Calendar.DAY_OF_MONTH)
        val end = Calendar.getInstance().apply {
            clear()
            set(year, month - 1, lastDay, 23, 59, 0)
        }
        return fmt.format(start.time) to fmt.format(end.time)
    }

    /** Inclusive [start, end] bill_time range for a whole year. */
    fun yearRange(year: Int): Pair<String, String> =
        String.format(Locale.US, "%04d-01-01 00:00", year) to
            String.format(Locale.US, "%04d-12-31 23:59", year)

    /** "今天" / "昨天" / "12月17日 周三" style label for bill list day sections. */
    fun daySectionLabel(billTime: String): String {
        val date = parseBillTime(billTime) ?: return billTime
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply { time = date }
        val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }

        val sameDay = isSameDay(target, now)
        val isYesterday = isSameDay(target, yesterday)
        val sameYear = target.get(Calendar.YEAR) == now.get(Calendar.YEAR)
        val weekdays = arrayOf("周日", "周一", "周二", "周三", "周四", "周五", "周六")
        val monthDay = "${target.get(Calendar.MONTH) + 1}月${target.get(Calendar.DAY_OF_MONTH)}日"
        val weekday = weekdays[target.get(Calendar.DAY_OF_WEEK) - 1]

        return when {
            sameDay -> "今天"
            isYesterday -> "昨天"
            sameYear -> "$monthDay $weekday"
            else -> "${target.get(Calendar.YEAR)}年$monthDay $weekday"
        }
    }

    fun formatHm(billTime: String): String {
        val date = parseBillTime(billTime) ?: return billTime
        return SimpleDateFormat("HH:mm", Locale.US).format(date)
    }

    fun formatMonthDayHm(billTime: String): String {
        val date = parseBillTime(billTime) ?: return billTime
        return SimpleDateFormat("MM-dd HH:mm", Locale.US).format(date)
    }

    private fun isSameDay(a: Calendar, b: Calendar): Boolean =
        a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)

    fun toDateParts(billTime: String): Triple<Int, Int, Int>? {
        val date = parseBillTime(billTime) ?: return null
        val cal = Calendar.getInstance().apply { time = date }
        return Triple(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH))
    }
}
