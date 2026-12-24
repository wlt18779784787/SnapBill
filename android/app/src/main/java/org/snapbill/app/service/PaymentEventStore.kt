package org.snapbill.app.service

import android.content.ContentValues
import android.database.Cursor
import org.snapbill.app.data.BillService
import org.snapbill.app.data.PaymentEventRecord
import org.snapbill.app.data.PaymentSignalDraft
import org.snapbill.app.data.PaymentSourceKind

internal object PaymentEventStore {
    private fun writable() = BillService.databaseHelper().writableDatabase
    private fun readable() = BillService.databaseHelper().readableDatabase

    fun findById(id: Long): PaymentEventRecord? =
        readable().query(
            "payment_events",
            null,
            "id = ?",
            arrayOf(id.toString()),
            null,
            null,
            null,
            "1"
        ).use { cursor -> if (cursor.moveToFirst()) cursor.toRecord() else null }

    fun findByEventKey(eventKey: String): PaymentEventRecord? {
        if (eventKey.isBlank()) return null
        return readable().query(
            "payment_events",
            null,
            "event_key = ? OR secondary_event_key = ?",
            arrayOf(eventKey, eventKey),
            null,
            null,
            "id DESC",
            "1"
        ).use { cursor -> if (cursor.moveToFirst()) cursor.toRecord() else null }
    }

    fun findByTransactionId(transactionId: String): PaymentEventRecord? {
        val normalized = PaymentDeduplicator.normalizeTransactionId(transactionId)
        if (normalized.isBlank()) return null
        return readable().query(
            "payment_events",
            null,
            "transaction_id = ?",
            arrayOf(normalized),
            null,
            null,
            "id DESC",
            "1"
        ).use { cursor -> if (cursor.moveToFirst()) cursor.toRecord() else null }
    }

    fun findCrossSource(signal: PaymentSignalDraft): PaymentEventRecord? {
        val incomingIsNotification = signal.sourceKind == PaymentSourceKind.NOTIFICATION
        val sourceCondition = if (incomingIsNotification) {
            "accessibility_seen = 1 AND notification_seen = 0"
        } else {
            "notification_seen = 1 AND accessibility_seen = 0"
        }
        val selection = "$sourceCondition AND type = ? AND ABS(amount - ?) < 0.005 " +
            "AND occurred_at >= ? AND occurred_at <= ?"
        val args = arrayOf(
            signal.type,
            signal.amount.toString(),
            (signal.occurredAtMs - PaymentDeduplicator.CROSS_SOURCE_WINDOW_MS).toString(),
            (signal.occurredAtMs + PaymentDeduplicator.CROSS_SOURCE_WINDOW_MS).toString()
        )
        readable().query(
            "payment_events",
            null,
            selection,
            args,
            null,
            null,
            "ABS(occurred_at - ${signal.occurredAtMs}) ASC, id DESC",
            "12"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val candidate = cursor.toRecord()
                if (PaymentDeduplicator.isCrossSourceCompatible(candidate, signal)) {
                    return candidate
                }
            }
        }
        return null
    }

    fun insert(record: PaymentEventRecord): Long {
        val now = record.updatedAtSec.takeIf { it > 0L } ?: nowSeconds()
        val values = ContentValues().apply {
            put("event_key", record.eventKey)
            put("secondary_event_key", record.secondaryEventKey)
            put("transaction_id", record.transactionId)
            put("fingerprint", record.fingerprint)
            put("amount", record.amount)
            put("type", record.type)
            put("occurred_at", record.occurredAtMs)
            put("notification_seen", if (record.notificationSeen) 1 else 0)
            put("accessibility_seen", if (record.accessibilitySeen) 1 else 0)
            put("pending_id", record.pendingId)
            put("bill_id", record.billId)
            put("status", record.status)
            put("scene_package", record.scenePackage)
            put("gateway_package", record.gatewayPackage)
            put("updated_at", now)
        }
        return writable().insertOrThrow("payment_events", null, values)
    }

    fun update(record: PaymentEventRecord) {
        val values = ContentValues().apply {
            put("event_key", record.eventKey)
            put("secondary_event_key", record.secondaryEventKey)
            put("transaction_id", record.transactionId)
            put("fingerprint", record.fingerprint)
            put("notification_seen", if (record.notificationSeen) 1 else 0)
            put("accessibility_seen", if (record.accessibilitySeen) 1 else 0)
            put("pending_id", record.pendingId)
            put("bill_id", record.billId)
            put("status", record.status)
            put("scene_package", record.scenePackage)
            put("gateway_package", record.gatewayPackage)
            put("updated_at", nowSeconds())
        }
        writable().update(
            "payment_events", values, "id = ?", arrayOf(record.id.toString())
        )
    }

    fun markOutcomeByPending(pendingId: Long, status: String, billId: Long?) {
        val values = ContentValues().apply {
            put("status", status)
            if (billId != null) put("bill_id", billId)
            put("pending_id", 0L)
            put("updated_at", nowSeconds())
        }
        writable().update(
            "payment_events",
            values,
            "pending_id = ?",
            arrayOf(pendingId.toString())
        )
    }

    fun markAllPending(status: String) {
        val values = ContentValues().apply {
            put("status", status)
            put("pending_id", 0L)
            put("updated_at", nowSeconds())
        }
        writable().update("payment_events", values, "status = ?", arrayOf("pending"))
    }

    fun cleanupTerminal() {
        val cutoff = nowSeconds() - TERMINAL_RETENTION_SECONDS
        writable().delete(
            "payment_events",
            "status != ? AND updated_at < ?",
            arrayOf("pending", cutoff.toString())
        )
    }

    private fun nowSeconds(): Long = System.currentTimeMillis() / 1_000L

    private fun Cursor.toRecord(): PaymentEventRecord {
        val billIndex = getColumnIndex("bill_id")
        return PaymentEventRecord(
            id = getLong(getColumnIndexOrThrow("id")),
            eventKey = getString(getColumnIndexOrThrow("event_key")) ?: "",
            secondaryEventKey = getColumnString("secondary_event_key"),
            transactionId = getString(getColumnIndexOrThrow("transaction_id")) ?: "",
            fingerprint = getString(getColumnIndexOrThrow("fingerprint")) ?: "",
            amount = getDouble(getColumnIndexOrThrow("amount")),
            type = getString(getColumnIndexOrThrow("type")),
            occurredAtMs = getLong(getColumnIndexOrThrow("occurred_at")),
            notificationSeen = getInt(getColumnIndexOrThrow("notification_seen")) != 0,
            accessibilitySeen = getInt(getColumnIndexOrThrow("accessibility_seen")) != 0,
            pendingId = getLong(getColumnIndexOrThrow("pending_id")),
            billId = if (billIndex >= 0 && !isNull(billIndex)) getLong(billIndex) else null,
            status = getString(getColumnIndexOrThrow("status")) ?: "pending",
            scenePackage = getString(getColumnIndexOrThrow("scene_package")) ?: "",
            gatewayPackage = getString(getColumnIndexOrThrow("gateway_package")) ?: "",
            updatedAtSec = getLong(getColumnIndexOrThrow("updated_at"))
        )
    }

    private fun Cursor.getColumnString(name: String): String {
        val index = getColumnIndex(name)
        return if (index >= 0) getString(index) ?: "" else ""
    }

    private const val TERMINAL_RETENTION_SECONDS = 24L * 60 * 60
}
