package org.snapbill.app.service

import android.content.Context
import org.snapbill.app.data.BillService
import org.snapbill.app.data.Categories
import org.snapbill.app.data.PaymentApps
import org.snapbill.app.data.PaymentCollectionResult
import org.snapbill.app.data.PaymentEventRecord
import org.snapbill.app.data.PaymentSignalDraft
import org.snapbill.app.data.PaymentSourceKind
import org.snapbill.app.data.PendingBill
import org.snapbill.app.data.PendingBillService
import org.snapbill.app.data.SmartBookkeepingSettings
import org.snapbill.app.data.SubCategories
import org.snapbill.app.util.TimeUtils
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * The single write path for payment signals from notification listening and accessibility page
 * recognition. It resolves classification, merges duplicate evidence and creates pending bills.
 */
object PaymentEventCollector {

    @Synchronized
    fun collect(context: Context, raw: PaymentSignalDraft): PaymentCollectionResult? {
        if (!raw.amount.isFinite() || raw.amount <= 0.0) return null
        val normalized = normalize(context.applicationContext, raw)
        val existing = findExisting(normalized)

        if (existing != null) {
            return mergeIntoExisting(context.applicationContext, existing, normalized)
        }

        val pending = buildPending(context.applicationContext, normalized, id = 0L)
        val event = PaymentEventRecord(
            eventKey = normalized.eventKey,
            transactionId = PaymentDeduplicator.normalizeTransactionId(normalized.transactionId),
            fingerprint = normalized.fingerprint,
            amount = normalized.amount,
            type = normalized.type,
            occurredAtMs = normalized.occurredAtMs,
            notificationSeen = normalized.sourceKind == PaymentSourceKind.NOTIFICATION,
            accessibilitySeen = normalized.sourceKind == PaymentSourceKind.ACCESSIBILITY,
            status = "pending",
            scenePackage = normalized.scenePackage,
            gatewayPackage = normalized.gatewayPackage
        )

        val db = BillService.databaseHelper().writableDatabase
        var pendingId = 0L
        db.beginTransaction()
        try {
            pendingId = PendingBillService.add(pending)
            PaymentEventStore.insert(event.copy(pendingId = pendingId))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        val saved = PendingBillService.getWithoutCleanup(pendingId) ?: return null
        return PaymentCollectionResult(
            pendingId = pendingId,
            pending = saved,
            changed = true,
            shouldNotify = true
        )
    }

    private fun findExisting(signal: PaymentSignalDraft): PaymentEventRecord? =
        PaymentEventStore.findByTransactionId(signal.transactionId)
            ?: PaymentEventStore.findByEventKey(signal.eventKey)
            ?: PaymentEventStore.findCrossSource(signal)

    private fun mergeIntoExisting(
        context: Context,
        event: PaymentEventRecord,
        signal: PaymentSignalDraft
    ): PaymentCollectionResult? {
        val incomingNotification = signal.sourceKind == PaymentSourceKind.NOTIFICATION
        val updatedEvent = event.copy(
            secondaryEventKey = when {
                event.eventKey.isBlank() || event.eventKey == signal.eventKey -> ""
                event.secondaryEventKey.isBlank() ||
                    event.secondaryEventKey == event.eventKey ->
                    signal.eventKey
                else -> event.secondaryEventKey
            },
            transactionId = event.transactionId.ifBlank {
                PaymentDeduplicator.normalizeTransactionId(signal.transactionId)
            },
            fingerprint = event.fingerprint.ifBlank { signal.fingerprint },
            notificationSeen = event.notificationSeen || incomingNotification,
            accessibilitySeen = event.accessibilitySeen || !incomingNotification,
            scenePackage = event.scenePackage.ifBlank { signal.scenePackage },
            gatewayPackage = event.gatewayPackage.ifBlank { signal.gatewayPackage }
        )

        if (event.status != "pending") {
            PaymentEventStore.update(updatedEvent)
            return null
        }
        if (event.pendingId <= 0L) {
            PaymentEventStore.update(updatedEvent.copy(status = "deleted"))
            return null
        }

        val current = PendingBillService.getWithoutCleanup(event.pendingId) ?: run {
            PaymentEventStore.update(updatedEvent.copy(pendingId = 0L, status = "deleted"))
            return null
        }
        val incoming = buildPending(context, signal, current.id).copy(
            createdAt = current.createdAt,
            updatedAt = current.updatedAt
        )
        val merged = PaymentDeduplicator.mergePending(current, incoming)
        val changed = merged != current
        if (changed) {
            PendingBillService.updateMerged(merged)
        }
        PaymentEventStore.update(updatedEvent)
        return PaymentCollectionResult(
            pendingId = merged.id,
            pending = merged,
            changed = changed,
            shouldNotify = false
        )
    }

    private fun normalize(context: Context, raw: PaymentSignalDraft): PaymentSignalDraft {
        val merchant = raw.merchant.trim().take(80).ifBlank { "其他" }
        val sceneApp = raw.sceneApp.trim().ifBlank {
            SmartBookkeepingSettings.displayLabel(context, raw.scenePackage)
        }
        val baseType = if (raw.type == "income") "income" else "expense"
        val remembered = merchant.takeIf { it.isNotBlank() }?.let {
            MerchantRuleStore.find(context, it)
        }
        val textForClassifier = listOf(raw.rawText, merchant, sceneApp)
            .filter { it.isNotBlank() }
            .joinToString("\n")
        val rawClassification = when {
            remembered != null -> BillClassification(
                baseType,
                remembered.category,
                remembered.subcategory
            )
            Categories.normalize(raw.category) == "其他" -> BillClassifier.classify(
                textForClassifier,
                baseType,
                raw.category,
                raw.subcategory
            )
            else -> BillClassification(baseType, raw.category, raw.subcategory)
        }
        val classification = if (raw.sourceKind == PaymentSourceKind.ACCESSIBILITY) {
            rawClassification.copy(type = "expense")
        } else {
            rawClassification.copy(type = baseType)
        }
        val category = Categories.normalize(classification.category)
        val gatewayName = raw.gatewayName.trim().ifBlank {
            raw.gatewayPackage.takeIf { it.isNotBlank() }
                ?.let(PaymentApps::label)
                .orEmpty()
        }
        val paymentMethod = raw.paymentMethod.trim().ifBlank {
            when {
                gatewayName.isNotBlank() ->
                    gatewayName + if (baseType == "income") "收款" else "支付"
                raw.sourceKind == PaymentSourceKind.ACCESSIBILITY -> "$sceneApp 页面识别"
                else -> "$sceneApp 支付"
            }
        }
        val transactionId = PaymentDeduplicator.normalizeTransactionId(raw.transactionId)
        val fingerprint = raw.fingerprint.trim().ifBlank {
            if (transactionId.isNotBlank()) {
                "tx:$transactionId"
            } else {
                listOf(
                    raw.sourceKind,
                    sceneApp,
                    raw.gatewayPackage,
                    "%.2f".format(Locale.US, raw.amount),
                    baseType
                ).joinToString("|")
            }
        }
        val occurredAt = raw.occurredAtMs.takeIf { it > 0L } ?: System.currentTimeMillis()
        val eventKey = raw.eventKey.trim().ifBlank {
            "${if (raw.sourceKind == PaymentSourceKind.NOTIFICATION) "n" else "a"}:" +
                "$sceneApp:${transactionId.ifBlank { fingerprint }}"
        }
        val beatTime = raw.billTime.takeIf { it.isNotBlank() } ?: SimpleDateFormat(
            TimeUtils.BILL_TIME_PATTERN,
            Locale.US
        ).format(Date(occurredAt))

        return raw.copy(
            amount = raw.amount,
            type = classification.type,
            category = category,
            subcategory = SubCategories.normalize(category, classification.subcategory),
            merchant = merchant,
            note = raw.note.trim().take(500),
            paymentMethod = paymentMethod.take(60),
            rawText = raw.rawText.trim().take(2_000),
            billTime = TimeUtils.normalizeBillTime(beatTime),
            eventKey = eventKey,
            transactionId = transactionId,
            sceneApp = sceneApp.take(60),
            gatewayName = gatewayName.take(30),
            occurredAtMs = occurredAt,
            fingerprint = fingerprint
        )
    }

    private fun buildPending(
        context: Context,
        signal: PaymentSignalDraft,
        id: Long
    ): PendingBill {
        val isNotification = signal.sourceKind == PaymentSourceKind.NOTIFICATION
        val sourcePackage = if (isNotification) {
            signal.gatewayPackage.ifBlank { signal.scenePackage }
        } else {
            signal.scenePackage
        }
        val sourceApp = if (isNotification || signal.gatewayName.isBlank() ||
            signal.gatewayName == signal.sceneApp
        ) {
            signal.sceneApp
        } else {
            "${signal.sceneApp} · ${signal.gatewayName}"
        }
        return PendingBill(
            id = id,
            amount = signal.amount,
            type = signal.type,
            category = signal.category,
            subcategory = signal.subcategory,
            merchant = signal.merchant,
            note = signal.note,
            paymentMethod = signal.paymentMethod,
            rawText = signal.rawText,
            billTime = signal.billTime,
            sourcePackage = sourcePackage,
            sourceApp = sourceApp,
            notificationKey = if (isNotification) signal.eventKey else "",
            sourceKind = signal.sourceKind,
            scenePackage = signal.scenePackage,
            sceneApp = signal.sceneApp,
            gatewayPackage = signal.gatewayPackage,
            gatewayName = signal.gatewayName,
            transactionId = signal.transactionId,
            eventKey = signal.eventKey
        )
    }
}
