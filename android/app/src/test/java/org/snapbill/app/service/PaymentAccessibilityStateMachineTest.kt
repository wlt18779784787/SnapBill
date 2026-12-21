package org.snapbill.app.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.snapbill.app.data.PaymentApps
import org.snapbill.app.data.PaymentSourceKind

class PaymentAccessibilityStateMachineTest {

    @Test
    fun parsesAlipaySuccessPage() {
        val machine = PaymentAccessibilityStateMachine()
        val result = machine.observe(
            packageName = PaymentApps.ALIPAY,
            windowId = 7,
            rawTexts = listOf(
                "支付成功",
                "实付款 ¥18.50",
                "商户：瑞幸咖啡",
                "支付方式：支付宝",
                "交易号：2026122112345678"
            ),
            nowMs = 1_800_000_000_000L
        )

        assertNotNull(result)
        val signal = result!!.signal
        assertEquals(18.50, signal.amount, 0.001)
        assertEquals("expense", signal.type)
        assertEquals("餐饮", signal.category)
        assertEquals("瑞幸咖啡", signal.merchant)
        assertEquals(PaymentApps.ALIPAY, signal.gatewayPackage)
        assertEquals(PaymentSourceKind.ACCESSIBILITY, signal.sourceKind)
        assertEquals("2026122112345678", signal.transactionId)
        assertFalse(result.sanitizedSnippet.contains("2026122112345678"))
    }

    @Test
    fun combinesCheckoutAmountWithSuccessPageFromShoppingApp() {
        val machine = PaymentAccessibilityStateMachine()
        assertNull(
            machine.observe(
                packageName = PaymentApps.TAOBAO,
                windowId = 11,
                rawTexts = listOf("确认付款", "合计 ¥39.90", "支付方式：支付宝"),
                nowMs = 1_800_000_000_000L
            )
        )

        val result = machine.observe(
            packageName = PaymentApps.TAOBAO,
            windowId = 12,
            rawTexts = listOf(
                "支付成功",
                "实付款 ¥39.90",
                "商户：日用旗舰店",
                "支付方式：支付宝"
            ),
            nowMs = 1_800_000_005_000L
        )

        assertNotNull(result)
        val signal = result!!.signal
        assertEquals(39.90, signal.amount, 0.001)
        assertEquals("淘宝", signal.sceneApp)
        assertEquals(PaymentApps.ALIPAY, signal.gatewayPackage)
        assertEquals("购物", signal.category)
    }

    @Test
    fun prefersActualAmountOverOriginalPriceAndCoupon() {
        val machine = PaymentAccessibilityStateMachine()
        val result = machine.observe(
            packageName = PaymentApps.JD,
            windowId = 3,
            rawTexts = listOf(
                "支付成功",
                "商品原价 ¥99.00",
                "优惠 ¥10.00",
                "实付款 ¥89.00",
                "支付方式：微信支付"
            ),
            nowMs = 1_800_000_000_000L
        )

        assertEquals(89.00, result!!.signal.amount, 0.001)
        assertEquals(PaymentApps.WECHAT, result.signal.gatewayPackage)
    }

    @Test
    fun ignoresFailureCancelRefundTransferRechargeAndCashWithdrawal() {
        val blockedPages = listOf(
            listOf("支付失败", "¥18.50"),
            listOf("取消支付", "¥18.50"),
            listOf("退款成功", "¥18.50"),
            listOf("转账成功", "¥18.50"),
            listOf("充值成功", "¥18.50"),
            listOf("提现成功", "¥18.50")
        )
        blockedPages.forEachIndexed { index, texts ->
            val machine = PaymentAccessibilityStateMachine()
            assertNull(
                machine.observe(
                    packageName = PaymentApps.ALIPAY,
                    windowId = index + 1,
                    rawTexts = texts,
                    nowMs = 1_800_000_000_000L
                )
            )
        }
    }

    @Test
    fun repeatedRefreshOfSameSuccessWindowEmitsOnlyOnce() {
        val machine = PaymentAccessibilityStateMachine()
        val page = listOf("支付成功", "实付款 ¥26.00", "支付方式：支付宝")

        val first = machine.observe(
            PaymentApps.ALIPAY, 9, page, 1_800_000_000_000L
        )
        val second = machine.observe(
            PaymentApps.ALIPAY, 9, page, 1_800_000_000_600L
        )
        val third = machine.observe(
            PaymentApps.ALIPAY, 9, page + "页面刷新", 1_800_000_001_200L
        )

        assertNotNull(first)
        assertNull(second)
        assertNull(third)
    }

    @Test
    fun allowsNextPaymentAfterLeavingResultPage() {
        val machine = PaymentAccessibilityStateMachine()
        val page = listOf("支付成功", "实付款 ¥26.00", "支付方式：支付宝")

        val first = machine.observe(
            PaymentApps.ALIPAY, 9, page, 1_800_000_000_000L
        )
        assertNotNull(first)
        assertNull(
            machine.observe(
                PaymentApps.ALIPAY, 10, listOf("首页", "扫一扫"), 1_800_000_008_000L
            )
        )
        val second = machine.observe(
            PaymentApps.ALIPAY, 11, page, 1_800_000_020_000L
        )

        assertNotNull(second)
        assertTrue(second!!.signal.eventKey != first!!.signal.eventKey)
    }

    @Test
    fun ignoresSuccessWhenActualAmountDoesNotMatchCheckout() {
        val machine = PaymentAccessibilityStateMachine()
        assertNull(
            machine.observe(
                PaymentApps.ALIPAY,
                4,
                listOf("确认付款", "合计 ¥50.00"),
                1_800_000_000_000L
            )
        )
        assertNull(
            machine.observe(
                PaymentApps.ALIPAY,
                5,
                listOf("支付成功", "实付款 ¥49.00"),
                1_800_000_004_000L
            )
        )
    }

    @Test
    fun ignoresPaymentWordsInsideWechatChatScreen() {
        val machine = PaymentAccessibilityStateMachine()
        val result = machine.observe(
            packageName = PaymentApps.WECHAT,
            windowId = 22,
            rawTexts = listOf(
                "张三",
                "支付成功",
                "实付款 ¥50.00",
                "发送",
                "语音",
                "表情"
            ),
            nowMs = 1_800_000_000_000L
        )

        assertNull(result)
    }

    @Test
    fun readsDirectGatewayResultWithAmountBesideSuccess() {
        val machine = PaymentAccessibilityStateMachine()
        val result = machine.observe(
            packageName = PaymentApps.ALIPAY,
            windowId = 31,
            rawTexts = listOf("支付成功 12.30元", "交易单号：20261221000001"),
            nowMs = 1_800_000_000_000L
        )

        assertNotNull(result)
        assertEquals(12.30, result!!.signal.amount, 0.001)
        assertEquals(PaymentApps.ALIPAY, result.signal.gatewayPackage)
    }
}
