package org.snapbill.app.service

import org.snapbill.app.util.TimeUtils
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

/**
 * Splits one sentence containing several events ("午餐 25、打车 30") into independent bills.
 * Used as a deterministic fallback when the model merges multiple events into one bill.
 */
internal object LocalBillParser {

    private val SEGMENT_SPLIT = Regex("[、,，;；\\n]+")
    private val AMOUNT_REGEX = Regex(
        "(?<![\\d.])(?:[¥￥]\\s*)?(\\d+(?:\\.\\d{1,2})?)(?!\\d)" +
            "(?!\\s*(?:月|日|号|点|[:：]|年|小时|分钟|公里|km|kg|斤|个|杯|件|次|张|瓶|盒))",
        RegexOption.IGNORE_CASE
    )

    fun splitLocalBills(text: String): List<ParsedBill> {
        val segments = SEGMENT_SPLIT.split(text).map { it.trim() }.filter { it.isNotEmpty() }
        if (segments.size < 2) return emptyList()

        val noteText = segments.mapNotNull { segment ->
            val match = AMOUNT_REGEX.find(segment) ?: return@mapNotNull null
            val amount = match.groupValues[1].toDoubleOrNull()?.let { abs(it) }
                ?: return@mapNotNull null
            if (!amount.isFinite() || amount <= 0.0) return@mapNotNull null
            val note = segment.removeRange(match.range)
                .trim()
                .trim(':', '：', '-', '—', ' ', '¥', '￥', '元', '块')
                .trim()
            segment to (note.ifBlank { segment })
        }
        if (noteText.size < 2) return emptyList()

        val billTime = resolveLocalTime(text)
        return noteText.map { (segment, note) ->
            val classification = BillClassifier.classify(
                segment, "expense", "其他", ""
            )
            val amount = AMOUNT_REGEX.find(segment)!!.groupValues[1].toDouble()
            ParsedBill(
                amount = abs(amount),
                type = classification.type,
                category = classification.category,
                subcategory = classification.subcategory,
                merchant = "",
                note = note,
                billTime = billTime
            )
        }
    }

    private fun resolveLocalTime(text: String): String {
        val cal = Calendar.getInstance()
        when {
            text.contains("前天") -> cal.add(Calendar.DAY_OF_YEAR, -2)
            text.contains("昨天") || text.contains("昨日") || text.contains("昨晚") ->
                cal.add(Calendar.DAY_OF_YEAR, -1)
        }
        return SimpleDateFormat(TimeUtils.BILL_TIME_PATTERN, Locale.US).format(cal.time)
    }
}
