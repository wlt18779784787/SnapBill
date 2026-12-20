package org.snapbill.app.data

import android.content.ContentValues
import android.database.Cursor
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
        }
        return db().writableDatabase.insertOrThrow("pending_bills", null, values)
    }

    fun get(id: Long): PendingBill? {
        deleteExpired()
        return db().readableDatabase.query(
        "pending_bills", null, "id = ?", arrayOf(id.toString()), null, null, null, "1"
    ).use { cursor -> if (cursor.moveToFirst()) cursor.toPendingBill() else null }
    }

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
            put("payment_method", pending.paymentMethod)
            put("bill_time", TimeUtils.normalizeBillTime(pending.billTime))
            put("updated_at", TimeUtils.nowBillTime())
        }
        return db().writableDatabase.update(
            "pending_bills", values, "id = ?", arrayOf(pending.id.toString())
        ) > 0
    }

    fun delete(id: Long): Boolean = db().writableDatabase.delete(
        "pending_bills", "id = ?", arrayOf(id.toString())
    ) > 0

    fun deleteAll(): Int = db().writableDatabase.delete("pending_bills", null, null)

    fun confirm(id: Long): Bill? {
        val pending = get(id) ?: return null
        val bill = Bill(
            amount = pending.amount,
            type = pending.type,
            category = pending.category,
            subcategory = pending.subcategory,
            merchant = pending.merchant,
            note = pending.note,
            paymentMethod = pending.paymentMethod,
            source = "notification",
            rawText = "",
            billTime = pending.billTime
        )
        val saved = bill.copy(id = BillService.addBill(bill))
        delete(id)
        return saved
    }

    fun deleteExpired(days: Int = 30): Int {
        val threshold = java.util.Calendar.getInstance().apply {
            add(java.util.Calendar.DAY_OF_YEAR, -days)
        }
        val cutoff = java.text.SimpleDateFormat(TimeUtils.BILL_TIME_PATTERN, java.util.Locale.US)
            .format(threshold.time)
        return db().writableDatabase.delete("pending_bills", "created_at < ?", arrayOf(cutoff))
    }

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
        createdAt = getString(getColumnIndexOrThrow("created_at")) ?: "",
        updatedAt = getString(getColumnIndexOrThrow("updated_at")) ?: ""
    )
}
