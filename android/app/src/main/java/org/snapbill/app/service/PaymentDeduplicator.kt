package org.snapbill.app.service

import org.snapbill.app.data.PaymentApps
import org.snapbill.app.data.PaymentEventRecord
import org.snapbill.app.data.PaymentSignalDraft
import org.snapbill.app.data.PaymentSourceKind
import org.snapbill.app.data.PendingBill
import org.snapbill.app.data.SubCategories
import java.util.Locale
import kotlin.math.abs

internal object PaymentDeduplicator {
    const val CROSS_SOURCE_WINDOW_MS = 90_000L

    fun normalizeTransactionId(value: String): String =
        value.trim().uppercase(Locale.ROOT)
            .filter { it.isLetterOrDigit() }
            .take(64)
            .takeIf { it.length >= 6 }
            .orEmpty()

    fun isCrossSourceCompatible(
        existing: PaymentEventRecord,
        incoming: PaymentSignalDraft
    ): Boolean {
        val incomingIsNotification = incoming.sourceKind == PaymentSourceKind.NOTIFICATION
        val otherSourceSeen = if (incomingIsNotification) {
            existing.accessibilitySeen
        } else {
            existing.notificationSeen
        }
        if (!otherSourceSeen) return false
        if (abs(existing.occurredAtMs - incoming.occurredAtMs) > CROSS_SOURCE_WINDOW_MS) return false
        if (abs(existing.amount - incoming.amount) >= 0.005) return false
        if (existing.type != incoming.type) return false

        val existingTx = normalizeTransactionId(existing.transactionId)
        val incomingTx = normalizeTransactionId(incoming.transactionId)
        if (existingTx.isNotBlank() && incomingTx.isNotBlank() && existingTx != incomingTx) {
            return false
        }
        return channelsCompatible(existing.gatewayPackage, incoming.gatewayPackage)
    }

    private fun channelsCompatible(existing: String, incoming: String): Boolean {
        val left = existing.trim()
        val right = incoming.trim()
        if (left.isNotBlank() && right.isNotBlank()) return left == right
        val known = left.ifBlank { right }
        return PaymentApps.isGateway(known)
    }

    fun mergePending(existing: PendingBill, incoming: PendingBill): PendingBill {
        if (existing.userEdited) {
            return existing.copy(
                rawText = mergeRawText(existing.rawText, incoming.rawText),
                scenePackage = existing.scenePackage.ifBlank { incoming.scenePackage },
                sceneApp = existing.sceneApp.ifBlank { incoming.sceneApp },
                gatewayPackage = existing.gatewayPackage.ifBlank { incoming.gatewayPackage },
                gatewayName = existing.gatewayName.ifBlank { incoming.gatewayName },
                transactionId = existing.transactionId.ifBlank { incoming.transactionId },
                eventKey = existing.eventKey.ifBlank { incoming.eventKey },
                bannerDismissed = existing.bannerDismissed || incoming.bannerDismissed
            )
        }

        val category = if (isWeak(existing.category) && !isWeak(incoming.category)) {
            incoming.category
        } else {
            existing.category
        }
        val subcategory = when {
            existing.subcategory.isBlank() && category == incoming.category ->
                incoming.subcategory
            !SubCategories.isValid(category, existing.subcategory) &&
                SubCategories.isValid(category, incoming.subcategory) ->
                incoming.subcategory
            else -> existing.subcategory
        }
        val useNotificationTime = incoming.sourceKind == PaymentSourceKind.NOTIFICATION &&
            existing.sourceKind != PaymentSourceKind.NOTIFICATION

        return existing.copy(
            amount = existing.amount,
            type = existing.type,
            category = category,
            subcategory = subcategory,
            merchant = if (isWeak(existing.merchant)) incoming.merchant.ifBlank { existing.merchant }
            else existing.merchant,
            note = existing.note.ifBlank { incoming.note },
            paymentMethod = if (isWeak(existing.paymentMethod)) {
                incoming.paymentMethod.ifBlank { existing.paymentMethod }
            } else {
                existing.paymentMethod
            },
            rawText = mergeRawText(existing.rawText, incoming.rawText),
            billTime = if (useNotificationTime) incoming.billTime else existing.billTime,
            sourcePackage = existing.sourcePackage.ifBlank { incoming.sourcePackage },
            sourceApp = existing.sourceApp.ifBlank { incoming.sourceApp },
            scenePackage = existing.scenePackage.ifBlank { incoming.scenePackage },
            sceneApp = existing.sceneApp.ifBlank { incoming.sceneApp },
            gatewayPackage = existing.gatewayPackage.ifBlank { incoming.gatewayPackage },
            gatewayName = existing.gatewayName.ifBlank { incoming.gatewayName },
            transactionId = existing.transactionId.ifBlank { incoming.transactionId },
            eventKey = existing.eventKey.ifBlank { incoming.eventKey },
            userEdited = existing.userEdited,
            bannerDismissed = existing.bannerDismissed || incoming.bannerDismissed
        )
    }

    private fun isWeak(value: String): Boolean {
        val clean = value.trim()
        return clean.isEmpty() || clean == "其他" || clean == "未识别" || clean == "未知"
    }

    private fun mergeRawText(existing: String, incoming: String): String {
        val first = existing.trim()
        val second = incoming.trim()
        return when {
            second.isBlank() || first.contains(second) -> first.take(2_000)
            first.isBlank() -> second.take(2_000)
            else -> "$first\n$second".take(2_000)
        }
    }
}
