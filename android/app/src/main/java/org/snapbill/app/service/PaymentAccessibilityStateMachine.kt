package org.snapbill.app.service

import org.snapbill.app.data.PaymentApps
import org.snapbill.app.data.PaymentSignalDraft
import org.snapbill.app.data.PaymentSourceKind
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

data class AccessibilityPaymentDetection(
    val signal: PaymentSignalDraft,
    val sanitizedSnippet: String
)

/**
 * Pure page-state parser used by the accessibility service and unit tests. It only reacts when
 * a visible success message and a payment amount appear; checkout pages merely provide an
 * optional amount to guard against unrelated pages that contain the word “成功”.
 */
class PaymentAccessibilityStateMachine {

    private var activePackage = ""
    private var activeWindowId = -1
    private var successLatched = false
    private var successfulWindowId = -1
    private var successMissingSince = 0L
    private var preparedAmount: Double? = null
    private var preparedAtMs = 0L
    private var preparedPackage = ""

    fun reset() {
        activePackage = ""
        activeWindowId = -1
        successLatched = false
        successfulWindowId = -1
        successMissingSince = 0L
        preparedAmount = null
        preparedAtMs = 0L
        preparedPackage = ""
    }

    fun observe(
        packageName: String,
        windowId: Int,
        rawTexts: List<String>,
        nowMs: Long
    ): AccessibilityPaymentDetection? {
        val texts = normalizeTexts(rawTexts)
        if (texts.isEmpty()) return null

        if (packageName != activePackage) {
            reset()
            activePackage = packageName
        }
        if (windowId != activeWindowId) {
            if (activeWindowId >= 0 && windowId != successfulWindowId) {
                successLatched = false
                successMissingSince = 0L
            }
            activeWindowId = windowId
        }

        val joined = texts.joinToString("\n")
        val compact = joined.replace(Regex("\\s+"), "")
        val hasSuccess = SUCCESS_PATTERN.containsMatchIn(compact) &&
            !FAILURE_PATTERN.containsMatchIn(compact)
        val hasExcludedOutcome = EXCLUDED_OUTCOME.containsMatchIn(compact)
        val gatewayChatPage = PaymentApps.isGateway(packageName) &&
            CHAT_UI_MARKERS.all { compact.contains(it) }

        if (hasExcludedOutcome || gatewayChatPage) {
            clearPrepared()
            return null
        }
        if (!hasSuccess) {
            if (successLatched) {
                if (successMissingSince == 0L) {
                    successMissingSince = nowMs
                } else if (nowMs - successMissingSince >= SUCCESS_RESET_MS) {
                    successLatched = false
                    successMissingSince = 0L
                }
            }
            if (PASSWORD_PROMPT.containsMatchIn(compact)) {
                return null
            }
            if (FAILURE_PATTERN.containsMatchIn(compact)) {
                clearPrepared()
                return null
            }
            if (PREPARE_PATTERN.containsMatchIn(compact)) {
                preparedPackage = packageName
                preparedAtMs = nowMs
                preparedAmount = extractAmount(texts, preferActual = false)
            }
            return null
        }

        successMissingSince = 0L
        if (successLatched && windowId == successfulWindowId) {
            return null
        }
        if (PaymentApps.isGateway(packageName) && !hasGatewayResultContext(texts)) {
            return null
        }

        val amount = extractAmount(texts, preferActual = true) ?: return null
        if (preparedPackage == packageName &&
            nowMs - preparedAtMs in 0L..PREPARE_TTL_MS &&
            preparedAmount != null &&
            abs(preparedAmount!! - amount) > 0.01
        ) {
            return null
        }

        val gateway = detectGateway(packageName, texts)
        val transactionId = extractTransactionId(texts)
        val merchant = extractMerchant(texts)
        val sceneApp = PaymentApps.label(packageName)
        val snippet = buildSnippet(texts, packageName, gateway.second, merchant, amount)
            .let(PaymentPrivacySanitizer::sanitize)
        val classification = BillClassifier.classify(
            listOf(sceneApp, snippet).joinToString("\n"),
            "expense",
            "其他",
            ""
        )
        val billTime = SimpleDateFormat(BILL_TIME_PATTERN, Locale.US).format(Date(nowMs))
        val eventKey = listOf(
            "a",
            packageName,
            windowId.toString(),
            nowMs.toString(),
            abs(snippet.hashCode()).toString()
        ).joinToString(":")
        val paymentMethod = when {
            gateway.second.isNotBlank() -> "${gateway.second}支付"
            else -> "$sceneApp 页面识别"
        }
        val signal = PaymentSignalDraft(
            amount = amount,
            type = "expense",
            category = classification.category,
            subcategory = classification.subcategory,
            merchant = merchant,
            note = "",
            paymentMethod = paymentMethod,
            rawText = snippet,
            billTime = billTime,
            sourceKind = PaymentSourceKind.ACCESSIBILITY,
            eventKey = eventKey,
            transactionId = transactionId,
            scenePackage = packageName,
            sceneApp = sceneApp,
            gatewayPackage = gateway.first,
            gatewayName = gateway.second,
            occurredAtMs = nowMs
        )

        successLatched = true
        successfulWindowId = windowId
        clearPrepared()
        return AccessibilityPaymentDetection(signal, snippet)
    }

    private fun normalizeTexts(raw: List<String>): List<String> =
        raw.asSequence()
            .map { it.replace(Regex("\\s+"), " ").trim().take(180) }
            .filter { it.isNotBlank() }
            .distinct()
            .take(MAX_TEXT_NODES)
            .toList()

    private fun extractAmount(texts: List<String>, preferActual: Boolean): Double? {
        val joined = texts.joinToString("\n")
        val labeledPatterns = if (preferActual) ACTUAL_AMOUNT_PATTERNS else PREPARE_AMOUNT_PATTERNS
        for (pattern in labeledPatterns) {
            pattern.find(joined)?.groupValues?.getOrNull(1)?.toAmount()?.let { return it }
        }
        if (!preferActual) return null

        SUCCESS_AMOUNT_PATTERN.find(joined)?.groupValues?.getOrNull(1)?.toAmount()?.let {
            return it
        }
        for (line in texts) {
            if (AMOUNT_EXCLUSION.containsMatchIn(line)) continue
            CURRENCY_AMOUNT.find(line)?.groupValues?.getOrNull(1)?.toAmount()?.let {
                return it
            }
        }
        YUAN_AMOUNT.find(joined)?.groupValues?.getOrNull(1)?.toAmount()?.let { return it }
        return null
    }

    private fun hasGatewayResultContext(texts: List<String>): Boolean {
        val joined = texts.joinToString("\n")
        if (ACTUAL_AMOUNT_PATTERNS.any { it.containsMatchIn(joined) } ||
            SUCCESS_AMOUNT_PATTERN.containsMatchIn(joined)
        ) {
            return true
        }
        val compact = joined.replace(Regex("\\s+"), "")
        return SUCCESS_PATTERN.containsMatchIn(compact) &&
            CURRENCY_AMOUNT.containsMatchIn(joined) &&
            RESULT_ACTION_MARKERS.any { compact.contains(it) }
    }

    private fun String.toAmount(): Double? =
        replace(",", "").toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 }

    private fun detectGateway(
        packageName: String,
        texts: List<String>
    ): Pair<String, String> {
        val joined = texts.joinToString("\n")
        val explicit = PAYMENT_GATEWAY_LABEL.find(joined)?.groupValues?.getOrNull(1)
        return when {
            explicit?.contains("支付宝") == true ||
                explicit?.contains("花呗") == true ||
                explicit?.contains("余额宝") == true ||
                STRONG_ALIPAY.containsMatchIn(joined) ->
                PaymentApps.ALIPAY to "支付宝"
            explicit?.contains("微信") == true ||
                explicit?.contains("零钱") == true ||
                STRONG_WECHAT.containsMatchIn(joined) ->
                PaymentApps.WECHAT to "微信"
            packageName == PaymentApps.ALIPAY -> PaymentApps.ALIPAY to "支付宝"
            packageName == PaymentApps.WECHAT -> PaymentApps.WECHAT to "微信"
            else -> "" to ""
        }
    }

    private fun extractTransactionId(texts: List<String>): String {
        val joined = texts.joinToString("\n")
        val value = TRANSACTION_ID.find(joined)?.groupValues?.getOrNull(1).orEmpty()
        return PaymentDeduplicator.normalizeTransactionId(value)
    }

    private fun extractMerchant(texts: List<String>): String {
        val joined = texts.joinToString("\n")
        return MERCHANT_LABEL.find(joined)
            ?.groupValues
            ?.getOrNull(1)
            ?.replace(Regex("[¥￥]?\\s*[0-9][0-9,.]*.*"), "")
            ?.trim(' ', '：', ':', '，', ',', '。')
            ?.take(40)
            .orEmpty()
    }

    private fun buildSnippet(
        texts: List<String>,
        packageName: String,
        gatewayName: String,
        merchant: String,
        amount: Double
    ): String {
        val selected = texts.filter { line ->
            SUCCESS_PATTERN.containsMatchIn(line) ||
                ACTUAL_AMOUNT_PATTERNS.any { it.containsMatchIn(line) } ||
                MERCHANT_LABEL.containsMatchIn(line) ||
                PAYMENT_GATEWAY_LABEL.containsMatchIn(line)
        }.take(8)
        return buildList {
            add("支付成功")
            add("来源：${PaymentApps.label(packageName)}")
            if (gatewayName.isNotBlank()) add("支付方式：$gatewayName")
            if (merchant.isNotBlank()) add("商户：$merchant")
            add("实付：${"%.2f".format(Locale.US, amount)}")
            addAll(selected)
        }.distinct().joinToString("\n").take(500)
    }

    private fun clearPrepared() {
        preparedAmount = null
        preparedAtMs = 0L
        preparedPackage = ""
    }

    companion object {
        private const val MAX_TEXT_NODES = 120
        private const val PREPARE_TTL_MS = 5L * 60 * 1000
        private const val SUCCESS_RESET_MS = 1_500L
        private const val BILL_TIME_PATTERN = "yyyy-MM-dd HH:mm"

        private val NUMBER = "(?:[0-9][0-9,]*(?:\\.[0-9]{1,2})?|\\.[0-9]{1,2})"
        private val SUCCESS_PATTERN = Regex(
            "支付成功|付款成功|交易成功|支付完成|付款完成|已成功付款|已成功支付"
        )
        private val PREPARE_PATTERN = Regex(
            "确认付款|确认支付|立即支付|立即付款|去支付|提交订单|请输入支付密码"
        )
        private val FAILURE_PATTERN = Regex(
            "支付失败|付款失败|交易失败|取消支付|支付已取消|交易关闭|未支付|待支付"
        )
        private val EXCLUDED_OUTCOME = Regex(
            "退款成功|退款到账|退回成功|撤销成功|转账成功|红包已领取|充值成功|提现成功"
        )
        private val PASSWORD_PROMPT = Regex("请输入.{0,4}(支付)?密码|输入支付密码")
        private val CHAT_UI_MARKERS = listOf("发送", "表情", "语音")
        private val RESULT_ACTION_MARKERS = listOf("完成", "账单", "付款详情", "交易详情")
        private val ACTUAL_AMOUNT_PATTERNS = listOf(
            Regex("(?:实付款|实付|实际支付)[：:\\s]*[¥￥]?\\s*($NUMBER)"),
            Regex("(?:付款金额|支付金额)[：:\\s]*[¥￥]?\\s*($NUMBER)"),
            Regex("(?:交易金额|本次支付)[：:\\s]*[¥￥]?\\s*($NUMBER)"),
            Regex("合计[：:\\s]*[¥￥]?\\s*($NUMBER)")
        )
        private val PREPARE_AMOUNT_PATTERNS = listOf(
            Regex("(?:应付|需支付|待支付)[：:\\s]*[¥￥]?\\s*($NUMBER)"),
            Regex("合计[：:\\s]*[¥￥]?\\s*($NUMBER)"),
            Regex("订单金额[：:\\s]*[¥￥]?\\s*($NUMBER)")
        )
        private val SUCCESS_AMOUNT_PATTERN = Regex(
            "(?:支付成功|付款成功|交易成功)[^0-9¥￥]{0,10}[¥￥]?\\s*($NUMBER)"
        )
        private val CURRENCY_AMOUNT = Regex("[¥￥]\\s*($NUMBER)")
        private val YUAN_AMOUNT = Regex("($NUMBER)\\s*元")
        private val AMOUNT_EXCLUSION = Regex(
            "原价|优惠|立减|折扣|红包|优惠券|代金券|运费|余额|积分|返现|已省"
        )
        private val PAYMENT_GATEWAY_LABEL = Regex(
            "支付方式[：:\\s]*(支付宝|花呗|余额宝|微信支付|微信|零钱通?)"
        )
        private val STRONG_ALIPAY = Regex("已通过支付宝|支付宝付款|支付宝支付|花呗付款")
        private val STRONG_WECHAT = Regex("已通过微信支付|微信支付付款|零钱通付款")
        private val TRANSACTION_ID = Regex(
            "(?:交易号|交易单号|订单号|商户单号|流水号)[：:\\s]*([0-9A-Za-z_-]{8,48})"
        )
        private val MERCHANT_LABEL = Regex(
            "(?:收款方|商户|商家|店铺|付款给|商品名称)[：:\\s]+([^\\n¥￥]{2,50})"
        )
    }
}
