package org.snapbill.app.service

import android.content.Context
import org.snapbill.app.data.Categories
import org.snapbill.app.data.SubCategories
import org.snapbill.app.data.SmartBookkeepingSettings
import org.snapbill.app.util.TimeUtils
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class PaymentNotificationDraft(
    val amount: Double,
    val type: String,
    val category: String,
    val subcategory: String,
    val merchant: String,
    val note: String,
    val paymentMethod: String,
    val rawText: String,
    val billTime: String,
    val sourcePackage: String,
    val sourceApp: String
)

object PaymentNotificationParser {
    private val amountWithCurrency = Regex("[¥￥]\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)")
    private val amountAfterKeyword = Regex(
        "(?:金额|支付|付款|收款|到账|扣款)[^0-9]{0,16}([0-9][0-9,]*(?:\\.[0-9]{1,2})?)"
    )
    private val merchantPatterns = listOf(
        Regex("(?:向|付款给|支付给|收款方[：: ]?)([^¥￥0-9\\n,，]{2,40})"),
        Regex("(?:商户|商家|店铺)[：: ]?([^¥￥0-9\\n,，]{2,40})"),
        Regex("在([^¥￥0-9\\n,，]{2,40})(?:消费|付款|支付)")
    )
    private val fullDateTimePattern = Regex(
        "(?<!\\d)(\\d{4})[年./-](\\d{1,2})[月./-](\\d{1,2})日?\\s*(\\d{1,2})[:：](\\d{2})"
    )
    private val monthDayTimePattern = Regex(
        "(?<!\\d)(\\d{1,2})月(\\d{1,2})日\\s*(\\d{1,2})[:：](\\d{2})"
    )
    private val relativeDayTimePattern = Regex(
        "(今天|昨天)\\s*(\\d{1,2})[:：](\\d{2})"
    )
    private val timeOnlyPattern = Regex(
        "(?<!\\d)([01]?\\d|2[0-3])[:：]([0-5]\\d)(?!\\d)"
    )

    fun parse(
        context: Context?,
        packageName: String,
        title: String?,
        text: String?,
        bigText: String?,
        subText: String?,
        postTime: Long
    ): PaymentNotificationDraft? {
        val raw = rawText(title, text, bigText, subText)
        if (!isCandidate(raw)) return null

        val amount = extractAmount(raw) ?: return null
        if (!amount.isFinite() || amount <= 0.0) return null
        val income = isIncome(raw)
        val baseType = if (income) "income" else "expense"
        val merchant = extractMerchant(raw, title).ifBlank { "其他" }
        val remembered = context?.let { MerchantRuleStore.find(it, merchant) }
        val classification = if (remembered != null) {
            BillClassification(baseType, remembered.category, remembered.subcategory)
        } else {
            BillClassifier.classify(raw, baseType, "其他", "")
        }
        val billTime = extractBillTime(raw, postTime)
        return PaymentNotificationDraft(
            amount = amount,
            type = classification.type,
            category = classification.category,
            subcategory = classification.subcategory,
            merchant = merchant,
            note = "",
            paymentMethod = SmartBookkeepingSettings.appLabel(packageName) + "支付",
            rawText = raw,
            billTime = billTime,
            sourcePackage = packageName,
            sourceApp = SmartBookkeepingSettings.appLabel(packageName)
        )
    }

    fun rawText(title: String?, text: String?, bigText: String?, subText: String?): String =
        listOf(title, text, bigText, subText)
            .mapNotNull { it?.trim()?.takeIf(String::isNotBlank) }
            .distinct()
            .joinToString("\n")

    fun isCandidate(raw: String): Boolean = raw.isNotBlank() && isSupportedTrigger(raw)

    internal fun hasAmount(raw: String): Boolean =
        extractAmount(raw)?.let { it.isFinite() && it > 0.0 } == true

    fun fromLlm(
        context: Context?,
        packageName: String,
        raw: String,
        parsed: ParsedBill,
        postTime: Long
    ): PaymentNotificationDraft? {
        if (!isCandidate(raw) || !parsed.amount.isFinite() || parsed.amount <= 0.0) return null
        val baseType = if (parsed.type == "income") "income" else "expense"
        val merchant = parsed.merchant.trim().take(40).ifBlank { "其他" }
        val remembered = context?.let { MerchantRuleStore.find(it, merchant) }
        val classification = if (remembered != null) {
            BillClassification(baseType, remembered.category, remembered.subcategory)
        } else {
            BillClassifier.classify(raw, baseType, parsed.category, parsed.subcategory)
        }
        val billTime = TimeUtils.parseBillTime(parsed.billTime)
            ?.let { TimeUtils.normalizeBillTime(parsed.billTime) }
            ?: SimpleDateFormat(TimeUtils.BILL_TIME_PATTERN, Locale.US).format(Date(postTime))
        return PaymentNotificationDraft(
            amount = parsed.amount,
            type = classification.type,
            category = Categories.normalize(classification.category),
            subcategory = SubCategories.normalize(classification.category, classification.subcategory),
            merchant = merchant,
            note = parsed.note.trim(),
            paymentMethod = SmartBookkeepingSettings.appLabel(packageName) + "支付",
            rawText = raw,
            billTime = billTime,
            sourcePackage = packageName,
            sourceApp = SmartBookkeepingSettings.appLabel(packageName)
        )
    }

    private fun isSupportedTrigger(raw: String): Boolean {
        if (Regex("退款|退回|撤销|转账|红包|充值|提现").containsMatchIn(raw)) return false
        return Regex("支付成功|付款成功|已支付|消费成功|扣款成功|收款到账|收款成功|已收款|到账")
            .containsMatchIn(raw)
    }

    private fun isIncome(raw: String): Boolean =
        Regex("收款|入账|收到一笔|收款金额").containsMatchIn(raw) &&
            !Regex("支付|付款|扣款|消费").containsMatchIn(raw)

    private fun extractAmount(raw: String): Double? {
        val match = amountWithCurrency.find(raw) ?: amountAfterKeyword.find(raw) ?: return null
        val value = match.groupValues[1].replace(",", "")
        return value.toDoubleOrNull()
    }

    private fun extractMerchant(raw: String, title: String?): String {
        merchantPatterns.firstNotNullOfOrNull { pattern ->
            pattern.find(raw)?.groupValues?.getOrNull(1)?.let(::cleanMerchant)
        }?.takeIf { it.isNotBlank() }?.let { return it }
        val candidates = listOfNotNull(title) + raw.split('\n')
        return candidates.map(::cleanMerchant).firstOrNull { candidate ->
            candidate.length >= 2 &&
                !Regex("微信|支付宝|支付成功|付款成功|收款到账|收款成功|已支付|金额|¥|￥")
                    .containsMatchIn(candidate)
        }.orEmpty()
    }

    private fun cleanMerchant(value: String): String = value
        .replace(Regex("[¥￥][0-9,.]+"), "")
        .trim()
        .replace(Regex("(付款|支付|消费)$"), "")
        .replace(Regex("[：:，,。.!！]+$"), "")
        .trim()
        .take(40)

    internal fun extractBillTime(raw: String, postTime: Long): String {
        val postCalendar = Calendar.getInstance().apply { timeInMillis = postTime }
        val parsed = parseCalendar(
            fullDateTimePattern.find(raw)?.groupValues,
            intIndices = intArrayOf(1, 2, 3, 4, 5)
        ) ?: parseMonthDay(
            monthDayTimePattern.find(raw)?.groupValues,
            postTime
        ) ?: parseRelativeDay(
            relativeDayTimePattern.find(raw)?.groupValues,
            postCalendar
        ) ?: parseTimeOnly(
            timeOnlyPattern.find(raw)?.groupValues,
            postCalendar
        )
        return SimpleDateFormat(TimeUtils.BILL_TIME_PATTERN, Locale.US)
            .format(parsed?.time ?: Date(postTime))
    }

    private fun parseCalendar(
        values: List<String>?,
        intIndices: IntArray
    ): Calendar? {
        if (values == null || intIndices.any { it >= values.size }) return null
        val parts = intIndices.map { values[it].toIntOrNull() ?: return null }
        return buildCalendar(parts[0], parts[1], parts[2], parts[3], parts[4])
    }

    private fun parseMonthDay(values: List<String>?, postTime: Long): Calendar? {
        if (values == null || values.size < 5) return null
        val month = values[1].toIntOrNull() ?: return null
        val day = values[2].toIntOrNull() ?: return null
        val hour = values[3].toIntOrNull() ?: return null
        val minute = values[4].toIntOrNull() ?: return null
        val postCalendar = Calendar.getInstance().apply { timeInMillis = postTime }
        val parsed = buildCalendar(
            postCalendar.get(Calendar.YEAR), month, day, hour, minute
        ) ?: return null
        val futureLimit = postCalendar.clone() as Calendar
        futureLimit.add(Calendar.DAY_OF_YEAR, 2)
        if (parsed.after(futureLimit)) parsed.add(Calendar.YEAR, -1)
        return parsed
    }

    private fun parseRelativeDay(values: List<String>?, postCalendar: Calendar): Calendar? {
        if (values == null || values.size < 4) return null
        val hour = values[2].toIntOrNull() ?: return null
        val minute = values[3].toIntOrNull() ?: return null
        val result = postCalendar.clone() as Calendar
        if (values[1] == "昨天") result.add(Calendar.DAY_OF_YEAR, -1)
        return applyTime(result, hour, minute)
    }

    private fun parseTimeOnly(values: List<String>?, postCalendar: Calendar): Calendar? {
        if (values == null || values.size < 3) return null
        val hour = values[1].toIntOrNull() ?: return null
        val minute = values[2].toIntOrNull() ?: return null
        return applyTime(postCalendar.clone() as Calendar, hour, minute)
    }

    private fun buildCalendar(
        year: Int,
        month: Int,
        day: Int,
        hour: Int,
        minute: Int
    ): Calendar? = runCatching {
        Calendar.getInstance().apply {
            isLenient = false
            clear()
            set(year, month - 1, day, hour, minute, 0)
            timeInMillis
        }
    }.getOrNull()

    private fun applyTime(calendar: Calendar, hour: Int, minute: Int): Calendar? {
        if (hour !in 0..23 || minute !in 0..59) return null
        calendar.set(Calendar.HOUR_OF_DAY, hour)
        calendar.set(Calendar.MINUTE, minute)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        return calendar
    }
}
