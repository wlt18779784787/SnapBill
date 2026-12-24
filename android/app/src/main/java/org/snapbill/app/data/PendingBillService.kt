package org.snapbill.app.data

import android.content.ContentValues
import android.database.Cursor
import org.snapbill.app.service.PaymentEventStore
import org.snapbill.app.util.TimeUtils

object PendingBillService {

    private fun db(): BillDatabaseHelper =
        runCatching { BillService.databaseHelper() }.getOrElse {
            error("BillService is not initialized")
        }

    fun add(pending: PendingBill): Long {
        require(pending.amount.isFinite() && pending.amount > 0.0) { "金额必须大于 0" }
        val category = Categories.normalize(pending.category)
        val values = ContentValues().apply {
            put("amount", pending.amount)
            put("type", if (pending.type == "income") "income" else "expense")
            put("category", category)
            put("subcategory", SubCategories.normalize(category, pending.subcategory))
            put("merchant", pending.merchant)
            put("note", pending.note)
            put("payment_method", pending.paymentMethod)
            put("raw_text", pending.rawText)
            put("bill_time", TimeUtils.normalizeBillTime(pending.billTime))
            put("source_package", pending.sourcePackage)
            put("source_app", pending.sourceApp)
            put("notification_key", pending.notificationKey)
            put("source_kind", pending.sourceKind)
            put("scene_package", pending.scenePackage)
            put("scene_app", pending.sceneApp)
            put("gateway_package", pending.gatewayPackage)
            put("gateway_name", pending.gatewayName)
            put("transaction_id", pending.transactionId)
            put("event_key", pending.eventKey)
            put("user_edited", if (pending.userEdited) 1 else 0)
            put("banner_dismissed", if (pending.bannerDismissed) 1 else 0)
        }
        return db().writableDatabase.insertOrThrow("pending_bills", null, values)
    }

    fun get(id: Long): PendingBill? {
        deleteExpired()
        return getWithoutCleanup(id)
    }

    internal fun getWithoutCleanup(id: Long): PendingBill? =
        db().readableDatabase.query(
            "pending_bills", null, "id = ?", arrayOf(id.toString()),
            null, null, null, "1"
        ).use { cursor -> if (cursor.moveToFirst()) cursor.toPendingBill() else null }

    fun getAll(): List<PendingBill> {
        deleteExpired()
        return db().readableDatabase.query(
            "pending_bills", null, null, null, null, null, "created_at DESC, id DESC"
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) add(cursor.toPendingBill())
            }
        }
    }

    fun count(): Int {
        deleteExpired()
        return db().readableDatabase.rawQuery(
            "SELECT COUNT(*) FROM pending_bills", null
        ).use { cursor -> if (cursor.moveToFirst()) cursor.getInt(0) else 0 }
    }

    fun update(pending: PendingBill): Boolean {
        val category = Categories.normalize(pending.category)
        val values = ContentValues().apply {
            put("amount", pending.amount)
            put("type", if (pending.type == "income") "income" else "expense")
            put("category", category)
            put("subcategory", SubCategories.normalize(category, pending.subcategory))
            put("merchant", pending.merchant)
            put("note", pending.note)
            put("bill_time", TimeUtils.normalizeBillTime(pending.billTime))
            put("user_edited", if (pending.userEdited) 1 else 0)
            put("updated_at", TimeUtils.nowBillTime())
        }
        return db().writableDatabase.update(
            "pending_bills", values, "id = ?", arrayOf(pending.id.toString())
        ) > 0
    }

    internal fun updateMerged(pending: PendingBill): Boolean {
        val category = Categories.normalize(pending.category)
        val values = ContentValues().apply {
            put("amount", pending.amount)
            put("type", if (pending.type == "income") "income" else "expense")
            put("category", category)
            put("subcategory", SubCategories.normalize(category, pending.subcategory))
            put("merchant", pending.merchant)
            put("note", pending.note)
            put("payment_method", pending.paymentMethod)
            put("raw_text", pending.rawText)
            put("bill_time", TimeUtils.normalizeBillTime(pending.billTime))
            put("scene_package", pending.scenePackage)
            put("scene_app", pending.sceneApp)
            put("gateway_package", pending.gatewayPackage)
            put("gateway_name", pending.gatewayName)
            put("transaction_id", pending.transactionId)
            put("event_key", pending.eventKey)
            put("banner_dismissed", if (pending.bannerDismissed) 1 else 0)
            put("updated_at", TimeUtils.nowBillTime())
        }
        return db().writableDatabase.update(
            "pending_bills", values, "id = ?", arrayOf(pending.id.toString())
        ) > 0
    }

    fun markBannerDismissed(id: Long): Boolean {
        val values = ContentValues().apply {
            put("banner_dismissed", 1)
            put("updated_at", TimeUtils.nowBillTime())
        }
        return db().writableDatabase.update(
            "pending_bills", values, "id = ?", arrayOf(id.toString())
        ) > 0
    }

    fun delete(id: Long): Boolean {
        PaymentEventStore.markOutcomeByPending(id, "dismissed", null)
        val deleted = deletePendingRow(id)
        PaymentEventStore.cleanupTerminal()
        return deleted
    }

    fun deleteAll(): Int {
        PaymentEventStore.markAllPending("dismissed")
        val deleted = db().writableDatabase.delete("pending_bills", null, null)
        PaymentEventStore.cleanupTerminal()
        return deleted
    }

    fun confirm(id: Long): Bill? = getWithoutCleanup(id)?.let(::confirm)

    fun confirm(pending: PendingBill): Bill? {
        require(pending.id > 0L) { "待确认账单不存在" }
        val draft = Bill(
            amount = pending.amount,
            type = pending.type,
            category = pending.category,
            subcategory = pending.subcategory,
            merchant = pending.merchant,
            note = pending.note,
            paymentMethod = pending.paymentMethod,
            source = if (pending.sourceKind == PaymentSourceKind.ACCESSIBILITY) {
                "accessibility"
            } else {
                "notification"
            },
            rawText = "",
            billTime = pending.billTime
        )
        val saved = draft.copy(id = BillService.addBill(draft))
        PaymentEventStore.markOutcomeByPending(pending.id, "confirmed", saved.id)
        deletePendingRow(pending.id)
        PaymentEventStore.cleanupTerminal()
        return saved
    }

    fun deleteExpired(days: Int = 30): Int {
        val threshold = java.util.Calendar.getInstance().apply {
            add(java.util.Calendar.DAY_OF_YEAR, -days)
        }
        val cutoff = java.text.SimpleDateFormat(
            TimeUtils.BILL_TIME_PATTERN,
            java.util.Locale.US
        ).format(threshold.time)
        val expiredIds = db().readableDatabase.query(
            "pending_bills",
            arrayOf("id"),
            "created_at < ?",
            arrayOf(cutoff),
            null,
            null,
            null
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) add(cursor.getLong(0))
            }
        }
        if (expiredIds.isNotEmpty()) {
            expiredIds.forEach { id ->
                PaymentEventStore.markOutcomeByPending(id, "expired", null)
            }
            val placeholders = expiredIds.joinToString(",") { "?" }
            db().writableDatabase.delete(
                "pending_bills",
                "id IN ($placeholders)",
                expiredIds.map { it.toString() }.toTypedArray()
            )
        }
        PaymentEventStore.cleanupTerminal()
        return expiredIds.size
    }

    private fun deletePendingRow(id: Long): Boolean =
        db().writableDatabase.delete(
            "pending_bills", "id = ?", arrayOf(id.toString())
        ) > 0

    private fun Cursor.toPendingBill(): PendingBill = PendingBill(
        id = getLong(getColumnIndexOrThrow("id")),
        amount = getDouble(getColumnIndexOrThrow("amount")),
        type = getString(getColumnIndexOrThrow("type")),
        category = getString(getColumnIndexOrThrow("category")) ?: "其他",
        subcategory = getString(getColumnIndexOrThrow("subcategory")) ?: "",
        merchant = getString(getColumnIndexOrThrow("merchant")) ?: "",
        note = getString(getColumnIndexOrThrow("note")) ?: "",
        paymentMethod = getString(getColumnIndexOrThrow("payment_method")) ?: "",
        rawText = getString(getColumnIndexOrThrow("raw_text")) ?: "",
        billTime = getString(getColumnIndexOrThrow("bill_time")),
        sourcePackage = getString(getColumnIndexOrThrow("source_package")),
        sourceApp = getString(getColumnIndexOrThrow("source_app")),
        notificationKey = getString(getColumnIndexOrThrow("notification_key")) ?: "",
        sourceKind = getColumnString("source_kind").ifBlank {
            PaymentSourceKind.NOTIFICATION
        },
        scenePackage = getColumnString("scene_package").ifBlank {
            getString(getColumnIndexOrThrow("source_package"))
        },
        sceneApp = getColumnString("scene_app").ifBlank {
            getString(getColumnIndexOrThrow("source_app"))
        },
        gatewayPackage = getColumnString("gateway_package"),
        gatewayName = getColumnString("gateway_name"),
        transactionId = getColumnString("transaction_id"),
        eventKey = getColumnString("event_key"),
        userEdited = getColumnInt("user_edited") != 0,
        bannerDismissed = getColumnInt("banner_dismissed") != 0,
        createdAt = getString(getColumnIndexOrThrow("created_at")) ?: "",
        updatedAt = getString(getColumnIndexOrThrow("updated_at")) ?: ""
    )

    private fun Cursor.getColumnString(name: String): String {
        val index = getColumnIndex(name)
        return if (index >= 0) getString(index) ?: "" else ""
    }

    private fun Cursor.getColumnInt(name: String): Int {
        val index = getColumnIndex(name)
        return if (index >= 0) getInt(index) else 0
    }
}
