package org.snapbill.app.service

import android.content.Context
import org.snapbill.app.data.Categories
import org.snapbill.app.data.SubCategories
import org.snapbill.app.data.SmartBookkeepingSettings
import org.snapbill.app.util.TimeUtils
import java.text.SimpleDateFormat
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
        val merchant = extractMerchant(raw, title)
        val remembered = context?.let { MerchantRuleStore.find(it, merchant) }
        val classification = if (remembered != null) {
            BillClassification(baseType, remembered.category, remembered.subcategory)
        } else {
            BillClassifier.classify(raw, baseType, "其他", "")
        }
        val billTime = SimpleDateFormat(TimeUtils.BILL_TIME_PATTERN, Locale.US)
            .format(Date(postTime))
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

    fun fromLlm(
        context: Context?,
        packageName: String,
        raw: String,
        parsed: ParsedBill,
        postTime: Long
    ): PaymentNotificationDraft? {
        if (!isCandidate(raw) || !parsed.amount.isFinite() || parsed.amount <= 0.0) return null
        val baseType = if (parsed.type == "income") "income" else "expense"
        val merchant = parsed.merchant.trim().take(40)
        val remembered = context?.let { MerchantRuleStore.find(it, merchant) }
        val classification = if (remembered != null) {
            BillClassification(baseType, remembered.category, remembered.subcategory)
        } else {
            BillClassifier.classify(raw, baseType, parsed.category, parsed.subcategory)
        }
        val billTime = TimeUtils.parseBillTime(parsed.billTime)?.let(TimeUtils::normalizeBillTime)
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
}
