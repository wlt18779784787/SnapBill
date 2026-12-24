package org.snapbill.app.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import org.snapbill.app.util.TimeUtils

object BillService {

    private var helper: BillDatabaseHelper? = null

    fun init(context: Context) {
        if (helper == null) {
            helper = BillDatabaseHelper(context.applicationContext)
        }
    }

    internal fun databaseHelper(): BillDatabaseHelper = db()

    private fun db(): BillDatabaseHelper = helper ?: error("BillService is not initialized")

    fun addBill(bill: Bill): Long {
        require(bill.amount.isFinite() && bill.amount > 0.0) { "金额必须大于 0" }
        require(bill.type == "income" || bill.type == "expense") { "账单类型无效" }
        require(
            bill.source == "text" || bill.source == "image" ||
                bill.source == "manual" || bill.source == "notification" ||
                bill.source == "accessibility"
        ) {
            "账单来源无效"
        }

        val category = Categories.normalize(bill.category)
        val values = ContentValues().apply {
            put("amount", bill.amount)
            put("type", bill.type)
            put("category", category)
            put("subcategory", SubCategories.normalize(category, bill.subcategory))
            put("merchant", bill.merchant)
            put("note", bill.note)
            put("payment_method", bill.paymentMethod)
            put("source", bill.source)
            put("raw_text", bill.rawText)
            put("bill_time", TimeUtils.normalizeBillTime(bill.billTime))
        }
        val id = db().writableDatabase.insertOrThrow("bills", null, values)
        return id
    }

    fun updateBill(bill: Bill): Boolean {
        require(bill.amount.isFinite() && bill.amount > 0.0) { "金额必须大于 0" }
        require(bill.type == "income" || bill.type == "expense") { "账单类型无效" }

        val category = Categories.normalize(bill.category)
        val values = ContentValues().apply {
            put("amount", bill.amount)
            put("type", bill.type)
            put("category", category)
            put("subcategory", SubCategories.normalize(category, bill.subcategory))
            put("merchant", bill.merchant)
            put("note", bill.note)
            put("payment_method", bill.paymentMethod)
            put("bill_time", TimeUtils.normalizeBillTime(bill.billTime))
            put("updated_at", TimeUtils.nowBillTime())
        }
        val affected = db().writableDatabase.update("bills", values, "id = ?", arrayOf(bill.id.toString()))
        return affected > 0
    }

    fun deleteBill(billId: Long): Boolean {
        val affected = db().writableDatabase.delete("bills", "id = ?", arrayOf(billId.toString()))
        return affected > 0
    }

    fun getBillById(billId: Long): Bill? {
        db().readableDatabase.query(
            "bills", null, "id = ?", arrayOf(billId.toString()),
            null, null, null, "1"
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursor.toBill() else null
        }
    }

    fun getBillsByRange(rangeType: String): List<Bill> {
        val (start, end) = TimeUtils.billTimeRange(rangeType)
        return getBillsBetween(start, end)
    }

    fun getBillsByPeriod(period: Period): List<Bill> {
        val (start, end) = period.range()
        return getBillsBetween(start, end)
    }

    /** Bills belonging to any of the given periods, deduplicated and sorted oldest first. */
    fun getBillsForPeriods(periods: List<Period>): List<Bill> {
        if (periods.isEmpty()) return emptyList()
        val byId = LinkedHashMap<Long, Bill>()
        periods.forEach { period ->
            getBillsByPeriod(period).forEach { bill -> byId[bill.id] = bill }
        }
        return byId.values.sortedWith(compareBy<Bill>({ it.billTime }, { it.id }))
    }

    /** Distinct years that currently have at least one bill, newest first. */
    fun getBillYears(): List<Int> {
        val years = LinkedHashSet<Int>()
        db().readableDatabase.rawQuery(
            "SELECT DISTINCT substr(bill_time, 1, 4) FROM bills",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val year = cursor.getString(0)?.toIntOrNull()
                if (year != null && year in 1900..2200) years.add(year)
            }
        }
        return years.sortedDescending()
    }

    private fun getBillsBetween(start: String, end: String): List<Bill> {
        db().readableDatabase.query(
            "bills", null, "bill_time >= ? AND bill_time <= ?", arrayOf(start, end),
            null, null, "bill_time DESC, id DESC"
        ).use { cursor ->
            val list = ArrayList<Bill>(cursor.count)
            while (cursor.moveToNext()) list.add(cursor.toBill())
            return list
        }
    }

    fun getRecentBills(limit: Int): List<Bill> {
        db().readableDatabase.query(
            "bills", null, null, null, null, null,
            "bill_time DESC, id DESC", limit.toString()
        ).use { cursor ->
            val list = ArrayList<Bill>(cursor.count)
            while (cursor.moveToNext()) list.add(cursor.toBill())
            return list
        }
    }

    fun getCategoryStats(rangeType: String): List<CategoryStat> {
        val (start, end) = TimeUtils.billTimeRange(rangeType)
        return getCategoryStatsBetween(start, end)
    }

    fun getCategoryStats(period: Period): List<CategoryStat> {
        val (start, end) = period.range()
        return getCategoryStatsBetween(start, end)
    }

    private fun getCategoryStatsBetween(start: String, end: String): List<CategoryStat> {
        val map = LinkedHashMap<String, DoubleArray>() // [income, expense]
        db().readableDatabase.rawQuery(
            """
            SELECT category, type, SUM(amount) AS total
            FROM bills
            WHERE bill_time >= ? AND bill_time <= ?
            GROUP BY category, type
            """.trimIndent(),
            arrayOf(start, end)
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val category = cursor.getString(0) ?: "其他"
                val type = cursor.getString(1)
                val total = cursor.getDouble(2)
                val entry = map.getOrPut(category) { DoubleArray(2) }
                if (type == "income") entry[0] += total else entry[1] += total
            }
        }
        return map.map { (category, values) ->
            CategoryStat(category, values[0], values[1])
        }.sortedByDescending { it.total }
    }

    private fun Cursor.toBill(): Bill {
        val subIndex = getColumnIndex("subcategory")
        return Bill(
            id = getLong(getColumnIndexOrThrow("id")),
            amount = getDouble(getColumnIndexOrThrow("amount")),
            type = getString(getColumnIndexOrThrow("type")),
            category = getString(getColumnIndexOrThrow("category")) ?: "其他",
            subcategory = if (subIndex >= 0) getString(subIndex) ?: "" else "",
            merchant = getString(getColumnIndexOrThrow("merchant")) ?: "",
            note = getString(getColumnIndexOrThrow("note")) ?: "",
            paymentMethod = getString(getColumnIndexOrThrow("payment_method")) ?: "",
            source = getString(getColumnIndexOrThrow("source")),
            rawText = getString(getColumnIndexOrThrow("raw_text")) ?: "",
            billTime = getString(getColumnIndexOrThrow("bill_time")),
            createdAt = getString(getColumnIndexOrThrow("created_at")) ?: "",
            updatedAt = getString(getColumnIndexOrThrow("updated_at")) ?: ""
        )
    }
}
