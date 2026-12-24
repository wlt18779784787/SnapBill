package org.snapbill.app.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class PaymentNotificationParserTest {
    @Test
    fun parsesWechatExpense() {
        val result = PaymentNotificationParser.parse(
            context = null,
            packageName = "com.tencent.mm",
            title = "微信支付",
            text = "向瑞幸咖啡付款 ¥18.50，支付成功",
            bigText = null,
            subText = null,
            postTime = 1_798_000_000_000L
        )
        requireNotNull(result)
        assertEquals(18.50, result.amount, 0.001)
        assertEquals("expense", result.type)
        assertEquals("餐饮", result.category)
        assertEquals("饮品", result.subcategory)
        assertEquals("瑞幸咖啡", result.merchant)
        assertEquals("微信支付", result.paymentMethod)
    }

    @Test
    fun parsesAlipayIncome() {
        val result = PaymentNotificationParser.parse(
            context = null,
            packageName = "com.eg.android.AlipayGphone",
            title = "支付宝",
            text = "收款到账 ¥100.00",
            bigText = "来自朋友的收款",
            subText = null,
            postTime = 1_798_000_000_000L
        )
        requireNotNull(result)
        assertEquals(100.0, result.amount, 0.001)
        assertEquals("income", result.type)
        assertEquals("其他", result.category)
        assertEquals("支付宝支付", result.paymentMethod)
    }

    @Test
    fun parsesRealAlipayExpenseNotification() {
        val result = PaymentNotificationParser.parse(
            context = null,
            packageName = "com.eg.android.AlipayGphone",
            title = "交易提醒",
            text = "你有一笔0.01元的支出，点此查看详情。",
            bigText = null,
            subText = null,
            postTime = 1_798_000_000_000L
        )
        requireNotNull(result)
        assertEquals(0.01, result.amount, 0.0001)
        assertEquals("expense", result.type)
        assertEquals("其他", result.merchant)
        assertEquals("其他", result.category)
        assertEquals("支付宝支付", result.paymentMethod)
    }

    @Test
    fun ignoresMarketingWordsWhenClassifyingAlipayExpense() {
        val result = PaymentNotificationParser.parse(
            context = null,
            packageName = "com.eg.android.AlipayGphone",
            title = "交易提醒",
            text = "你有一笔0.20元的支出，点击领3元顺风车券。",
            bigText = null,
            subText = null,
            postTime = 1_798_000_000_000L
        )
        requireNotNull(result)
        assertEquals(0.20, result.amount, 0.0001)
        assertEquals("其他", result.category)
        assertEquals("", result.subcategory)
    }

    @Test
    fun parsesRealAlipayIncomeAndIgnoresMarketingCopy() {
        val result = PaymentNotificationParser.parse(
            context = null,
            packageName = "com.eg.android.AlipayGphone",
            title = "你已成功收款0.30元（新顾客消费）",
            text = "已转入余额 发起店铺充值活动>>",
            bigText = null,
            subText = null,
            postTime = 1_798_000_000_000L
        )
        requireNotNull(result)
        assertEquals(0.30, result.amount, 0.0001)
        assertEquals("income", result.type)
        assertEquals("其他", result.merchant)
        assertEquals("支付宝支付", result.paymentMethod)
    }

    @Test
    fun readsAmountFromAdditionalNotificationText() {
        val result = PaymentNotificationParser.parse(
            context = null,
            packageName = "com.eg.android.AlipayGphone",
            title = "支付宝",
            text = null,
            bigText = null,
            subText = null,
            postTime = 1_798_000_000_000L,
            extraText = "你有一笔5.30元的支出，点击领取10个支付宝积分。"
        )
        requireNotNull(result)
        assertEquals(5.30, result.amount, 0.0001)
        assertEquals("expense", result.type)
    }

    @Test
    fun parsesSuccessfulPaymentWordOrderVariants() {
        val result = PaymentNotificationParser.parse(
            context = null,
            packageName = "com.eg.android.AlipayGphone",
            title = "支付助手",
            text = "你已成功付款12.50元",
            bigText = null,
            subText = null,
            postTime = 1_798_000_000_000L
        )
        requireNotNull(result)
        assertEquals(12.50, result.amount, 0.001)
        assertEquals("expense", result.type)
        assertEquals("其他", result.merchant)
    }

    @Test
    fun ignoresRefundAndTransferNotifications() {
        assertNull(
            PaymentNotificationParser.parse(
                context = null,
                packageName = "com.tencent.mm",
                title = "微信支付",
                text = "退款成功 ¥18.50",
                bigText = null,
                subText = null,
                postTime = 1_798_000_000_000L
            )
        )
        assertNull(
            PaymentNotificationParser.parse(
                context = null,
                packageName = "com.tencent.mm",
                title = "微信",
                text = "转账成功 ¥100",
                bigText = null,
                subText = null,
                postTime = 1_798_000_000_000L
            )
        )
    }

    @Test
    fun fillsOtherWhenMerchantIsMissing() {
        val result = PaymentNotificationParser.parse(
            context = null,
            packageName = "com.tencent.mm",
            title = "微信支付",
            text = "支付成功 ¥26.00",
            bigText = null,
            subText = null,
            postTime = 1_798_000_000_000L
        )
        requireNotNull(result)
        assertEquals("其他", result.merchant)
        assertEquals("其他", result.category)
    }

    @Test
    fun prefersTransactionTimeFromNotificationText() {
        val billTime = PaymentNotificationParser.extractBillTime(
            raw = "支付成功 ¥26.00\n付款时间：2026-12-18 10:05",
            postTime = 1_798_000_000_000L
        )
        assertEquals("2026-12-18 10:05", billTime)
    }

    @Test
    fun fallsBackToNotificationArrivalTime() {
        val postTime = 1_798_000_000_000L
        val expected = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(postTime))
        assertEquals(
            expected,
            PaymentNotificationParser.extractBillTime("支付成功 ¥26.00", postTime)
        )
    }

    @Test
    fun matchesMerchantRuleContainingCommonNameVariations() {
        assertTrue(
            MerchantRuleStore.matchesMerchant(
                ruleMerchant = "瑞幸咖啡（国贸店）",
                notificationMerchant = "瑞幸咖啡"
            )
        )
        assertTrue(
            MerchantRuleStore.matchesMerchant(
                ruleMerchant = "瑞幸咖啡",
                notificationMerchant = "瑞幸咖啡国贸店"
            )
        )
    }

    @Test
    fun notificationsWithoutAmountsAreNotSentToAi() {
        assertFalse(PaymentNotificationParser.hasAmount("支付成功，金额待确认"))
    }

    @Test
    fun recipientWordingDoesNotFlipSuccessfulExpenseIntoIncome() {
        val result = PaymentNotificationParser.parse(
            context = null,
            packageName = "com.tencent.mm",
            title = "微信支付",
            text = "向收款方付款成功 ¥20.00",
            bigText = null,
            subText = null,
            postTime = 1_798_000_000_000L
        )
        requireNotNull(result)
        assertEquals("expense", result.type)
        assertEquals(20.0, result.amount, 0.001)
    }
}
