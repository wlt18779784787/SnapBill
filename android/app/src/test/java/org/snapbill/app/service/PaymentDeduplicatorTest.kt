package org.snapbill.app.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.snapbill.app.data.PaymentApps
import org.snapbill.app.data.PaymentEventRecord
import org.snapbill.app.data.PaymentSignalDraft
import org.snapbill.app.data.PaymentSourceKind
import org.snapbill.app.data.PendingBill

class PaymentDeduplicatorTest {
    private val baseTime = 1_800_000_000_000L

    @Test
    fun normalizesTransactionNumbersForExactMatching() {
        assertEquals(
            "20261221AB1234",
            PaymentDeduplicator.normalizeTransactionId(" 2026-1221 ab-1234 ")
        )
        assertEquals("", PaymentDeduplicator.normalizeTransactionId("123"))
    }

    @Test
    fun mergesNotificationAndAccessibilityWithinNinetySeconds() {
        val existing = event(
            accessibilitySeen = true,
            notificationSeen = false,
            gatewayPackage = PaymentApps.ALIPAY,
            occurredAt = baseTime
        )
        val incoming = signal(
            sourceKind = PaymentSourceKind.NOTIFICATION,
            gatewayPackage = PaymentApps.ALIPAY,
            occurredAt = baseTime + 90_000L
        )

        assertTrue(PaymentDeduplicator.isCrossSourceCompatible(existing, incoming))
        assertFalse(
            PaymentDeduplicator.isCrossSourceCompatible(
                existing,
                incoming.copy(occurredAtMs = baseTime + 90_001L)
            )
        )
    }

    @Test
    fun neverMergesTwoEventsFromSameSourceEvenWithSameAmount() {
        val firstAccessibility = event(
            accessibilitySeen = true,
            notificationSeen = false,
            gatewayPackage = PaymentApps.ALIPAY,
            occurredAt = baseTime,
            type = "expense"
        )
        val secondAccessibility = signal(
            sourceKind = PaymentSourceKind.ACCESSIBILITY,
            gatewayPackage = PaymentApps.ALIPAY,
            occurredAt = baseTime + 2_000L
        )
        assertFalse(
            PaymentDeduplicator.isCrossSourceCompatible(firstAccessibility, secondAccessibility)
        )

        val firstNotification = event(
            accessibilitySeen = false,
            notificationSeen = true,
            gatewayPackage = PaymentApps.WECHAT,
            occurredAt = baseTime,
            type = "expense"
        )
        val secondNotification = signal(
            sourceKind = PaymentSourceKind.NOTIFICATION,
            gatewayPackage = PaymentApps.WECHAT,
            occurredAt = baseTime + 2_000L
        )
        assertFalse(
            PaymentDeduplicator.isCrossSourceCompatible(firstNotification, secondNotification)
        )
    }

    @Test
    fun rejectsDifferentChannelsAndConflictingTransactionIds() {
        val existing = event(
            accessibilitySeen = true,
            gatewayPackage = PaymentApps.ALIPAY,
            occurredAt = baseTime
        )
        assertFalse(
            PaymentDeduplicator.isCrossSourceCompatible(
                existing,
                signal(
                    sourceKind = PaymentSourceKind.NOTIFICATION,
                    gatewayPackage = PaymentApps.WECHAT,
                    occurredAt = baseTime + 1_000L
                )
            )
        )
        assertFalse(
            PaymentDeduplicator.isCrossSourceCompatible(
                existing.copy(transactionId = "ORDER00000001"),
                signal(
                    sourceKind = PaymentSourceKind.NOTIFICATION,
                    gatewayPackage = PaymentApps.ALIPAY,
                    occurredAt = baseTime + 1_000L,
                    transactionId = "ORDER00000002"
                )
            )
        )
    }

    @Test
    fun preservesUserEditedFieldsDuringMerge() {
        val existing = pending(
            userEdited = true,
            category = "餐饮",
            subcategory = "咖啡",
            merchant = "用户改过的商户",
            note = "用户备注"
        )
        val incoming = pending(
            userEdited = false,
            category = "购物",
            subcategory = "其他",
            merchant = "模型商户",
            note = "模型备注"
        )

        val merged = PaymentDeduplicator.mergePending(existing, incoming)

        assertEquals("餐饮", merged.category)
        assertEquals("咖啡", merged.subcategory)
        assertEquals("用户改过的商户", merged.merchant)
        assertEquals("用户备注", merged.note)
    }

    @Test
    fun fillsPlaceholderFieldsAndKeepsUserDismissal() {
        val existing = pending(
            category = "其他",
            subcategory = "",
            merchant = "其他",
            note = "",
            bannerDismissed = true
        )
        val incoming = pending(
            category = "餐饮",
            subcategory = "咖啡",
            merchant = "瑞幸咖啡",
            note = "工作日咖啡",
            bannerDismissed = false
        )

        val merged = PaymentDeduplicator.mergePending(existing, incoming)

        assertEquals("餐饮", merged.category)
        assertEquals("咖啡", merged.subcategory)
        assertEquals("瑞幸咖啡", merged.merchant)
        assertEquals("工作日咖啡", merged.note)
        assertTrue(merged.bannerDismissed)
    }

    private fun event(
        accessibilitySeen: Boolean = false,
        notificationSeen: Boolean = true,
        gatewayPackage: String = PaymentApps.ALIPAY,
        occurredAt: Long,
        type: String = "expense",
        transactionId: String = ""
    ) = PaymentEventRecord(
        id = 1L,
        eventKey = "event-1",
        transactionId = transactionId,
        amount = 18.50,
        type = type,
        occurredAtMs = occurredAt,
        notificationSeen = notificationSeen,
        accessibilitySeen = accessibilitySeen,
        gatewayPackage = gatewayPackage
    )

    private fun signal(
        sourceKind: String,
        gatewayPackage: String,
        occurredAt: Long,
        transactionId: String = ""
    ) = PaymentSignalDraft(
        amount = 18.50,
        type = "expense",
        category = "其他",
        billTime = "2026-12-21 10:00",
        sourceKind = sourceKind,
        eventKey = "event-2",
        transactionId = transactionId,
        scenePackage = PaymentApps.TAOBAO,
        sceneApp = "淘宝",
        gatewayPackage = gatewayPackage,
        gatewayName = if (gatewayPackage == PaymentApps.ALIPAY) "支付宝" else "微信",
        occurredAtMs = occurredAt
    )

    private fun pending(
        userEdited: Boolean = false,
        category: String = "其他",
        subcategory: String = "",
        merchant: String = "其他",
        note: String = "",
        bannerDismissed: Boolean = false
    ) = PendingBill(
        id = 10L,
        amount = 18.50,
        type = "expense",
        category = category,
        subcategory = subcategory,
        merchant = merchant,
        note = note,
        paymentMethod = "支付宝支付",
        billTime = "2026-12-21 10:00",
        sourcePackage = PaymentApps.TAOBAO,
        sourceApp = "淘宝 · 支付宝",
        sourceKind = PaymentSourceKind.ACCESSIBILITY,
        scenePackage = PaymentApps.TAOBAO,
        sceneApp = "淘宝",
        gatewayPackage = PaymentApps.ALIPAY,
        gatewayName = "支付宝",
        userEdited = userEdited,
        bannerDismissed = bannerDismissed
    )
}
