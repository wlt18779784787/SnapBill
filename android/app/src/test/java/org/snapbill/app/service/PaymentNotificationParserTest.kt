package org.snapbill.app.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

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
}
