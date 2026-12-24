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
    val sourceApp: String,
    val transactionId: String = ""
)

object PaymentNotificationParser {
    private val amountWithCurrency = Regex("[¥￥]\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)")
    private val amountAfterKeyword = Regex(
        "(?:金额|支付|付款|收款|到账|扣款|支出|入账|一笔)[^0-9]{0,24}([0-9][0-9,]*(?:\\.[0-9]{1,2})?)"
    )
    private val amountWithYuan = Regex(
        "([0-9][0-9,]*(?:\\.[0-9]{1,2})?)\\s*元"
    )
    private val exclusionWords = Regex("退款|退回|撤销|转账|红包|充值|提现")
    private val transactionOutcomeWords = Regex(
        "成功|支出|收入|收款|付款|支付|扣款|消费|到账|入账|一笔"
    )
    private val marketingStripper = Regex(
        "(?:>>|点击|点此|领取|发起|立即前往|参与).*"
    )
    private val triggerPattern = Regex(
        "支付成功|成功支付|付款成功|成功付款|已成功付款|已成功支付|已支付|已付款|消费成功|扣款成功|" +
            "付款完成|支付完成|收款到账|收款成功|成功收款|已收款|到账|一笔[^\\n。，,]{0,24}元的支出"
    )
    private val incomePattern = Regex(
        "收款到账|收款成功|成功收款|已收款|收到一笔|收款金额|收钱码|向你付款|向你支付|入账"
    )
    private val expensePattern = Regex(
        "付款成功|成功付款|已成功付款|已成功支付|支付成功|成功支付|已支付|已付款|消费成功|扣款成功|" +
            "付款完成|支付完成|一笔[^\\n。，,]{0,24}元的支出|支出"
    )
    private val genericMerchantText = Regex(
        "微信|支付宝|支付成功|付款成功|成功支付|成功付款|已成功|成功收款|收款到账|收款成功|" +
            "已支付|已付款|金额|¥|￥|" +
            "交易提醒|支付助手|服务提醒|付款通知|收款通知|交易通知|你有一笔|元的支出|" +
            "来自.*的收款|已转入余额|点击|点此|领取|发起|充值|红包|余额|积分|优惠券|详情|>>"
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
        postTime: Long,
        extraText: String? = null
    ): PaymentNotificationDraft? {
        val raw = rawText(title, text, bigText, subText, extraText)
        if (!isCandidate(raw)) return null

        val amount = extractAmount(raw) ?: return null
        if (!amount.isFinite() || amount <= 0.0) return null
        val income = isIncome(raw)
        val baseType = if (income) "income" else "expense"
        val merchant = extractMerchant(raw, title).ifBlank { "其他" }
        val remembered = context?.let { MerchantRuleStore.find(it, merchant) }
        val summary = stripMarketing(raw)
        val classification = if (remembered != null) {
            BillClassification(baseType, remembered.category, remembered.subcategory)
        } else {
            BillClassifier.classify(summary, baseType, "其他", "")
        }
        val safeClassification = classification.copy(type = baseType)
        val billTime = extractBillTime(summary, postTime)
        return PaymentNotificationDraft(
            amount = amount,
            type = safeClassification.type,
            category = safeClassification.category,
            subcategory = safeClassification.subcategory,
            merchant = merchant,
            note = "",
            paymentMethod = SmartBookkeepingSettings.appLabel(packageName) + "支付",
            rawText = raw,
            billTime = billTime,
            sourcePackage = packageName,
            sourceApp = SmartBookkeepingSettings.appLabel(packageName),
            transactionId = PaymentDeduplicator.normalizeTransactionId(
                extractTransactionId(raw)
            )
        )
    }

    fun rawText(
        title: String?,
        text: String?,
        bigText: String?,
        subText: String?,
        extraText: String? = null
    ): String =
        listOf(title, text, bigText, subText, extraText)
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
            BillClassifier.classify(
                stripMarketing(raw),
                baseType,
                parsed.category,
                parsed.subcategory
            )
        }
        val safeClassification = classification.copy(type = baseType)
        val billTime = TimeUtils.parseBillTime(parsed.billTime)
            ?.let { TimeUtils.normalizeBillTime(parsed.billTime) }
            ?: SimpleDateFormat(TimeUtils.BILL_TIME_PATTERN, Locale.US).format(Date(postTime))
        return PaymentNotificationDraft(
            amount = parsed.amount,
            type = safeClassification.type,
            category = Categories.normalize(safeClassification.category),
            subcategory = SubCategories.normalize(
                safeClassification.category,
                safeClassification.subcategory
            ),
            merchant = merchant,
            note = parsed.note.trim(),
            paymentMethod = SmartBookkeepingSettings.appLabel(packageName) + "支付",
            rawText = raw,
            billTime = billTime,
            sourcePackage = packageName,
            sourceApp = SmartBookkeepingSettings.appLabel(packageName),
            transactionId = PaymentDeduplicator.normalizeTransactionId(
                extractTransactionId(raw)
            )
        )
    }

    private fun isSupportedTrigger(raw: String): Boolean {
        if (raw.isBlank() || isExcluded(raw)) return false
        return triggerPattern.containsMatchIn(stripMarketing(raw))
    }

    private fun isExcluded(raw: String): Boolean =
        stripMarketing(raw).lines().any { line ->
            line.isNotBlank() &&
                transactionOutcomeWords.containsMatchIn(line) &&
                exclusionWords.containsMatchIn(line)
        }

    private fun stripMarketing(raw: String): String =
        raw.lines().joinToString("\n") { line ->
            line.replace(marketingStripper, "").trim()
        }

    private fun isIncome(raw: String): Boolean {
        val summary = stripMarketing(raw)
        if (incomePattern.containsMatchIn(summary)) return true
        if (expensePattern.containsMatchIn(summary)) return false
        return Regex("入账|到账").containsMatchIn(summary)
    }

    private fun extractAmount(raw: String): Double? {
        val match = amountWithCurrency.find(raw)
            ?: amountAfterKeyword.find(raw)
            ?: amountWithYuan.find(raw)
            ?: return null
        val value = match.groupValues[1].replace(",", "")
        return value.toDoubleOrNull()
    }

    private fun extractMerchant(raw: String, title: String?): String {
        for (pattern in merchantPatterns) {
            val merchant = pattern.find(raw)?.groupValues?.getOrNull(1)?.let(::cleanMerchant)
            if (!merchant.isNullOrBlank() && !genericMerchantText.containsMatchIn(merchant)) {
                return merchant
            }
        }
        val candidates = listOfNotNull(title) + raw.split('\n')
        return candidates.map(::cleanMerchant).firstOrNull { candidate ->
            candidate.length >= 2 &&
                !genericMerchantText.containsMatchIn(candidate)
        }.orEmpty()
    }

    private fun cleanMerchant(value: String): String = value
        .replace(Regex("[¥￥][0-9,.]+"), "")
        .trim()
        .replace(Regex("(付款|支付|消费)$"), "")
        .replace(Regex("[：:，,。.!！]+$"), "")
        .trim()
        .take(40)

    private fun extractTransactionId(raw: String): String =
        Regex("(?:交易号|交易单号|订单号|商户单号|流水号)[：:\\s]*([0-9A-Za-z_-]{8,48})")
            .find(raw)
            ?.groupValues
            ?.getOrNull(1)
            .orEmpty()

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
