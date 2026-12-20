package org.snapbill.app.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class BillDatabaseHelper(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        createBillsTable(db)
        createPendingBillsTable(db)
        createIndexes(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            // Rebuild the table to add the subcategory column and allow source = 'manual'.
            dropIndexes(db)
            db.execSQL("ALTER TABLE bills RENAME TO bills_old")
            createBillsTable(db)
            db.execSQL(
                """
                INSERT INTO bills (
                    id, amount, type, category, subcategory, merchant, note,
                    source, raw_text, bill_time, created_at, updated_at
                )
                SELECT
                    id, amount, type, category, '', merchant, note,
                    source, raw_text, bill_time, created_at, updated_at
                FROM bills_old
                """.trimIndent()
            )
            db.execSQL("DROP TABLE bills_old")
            createIndexes(db)
        }
        if (oldVersion < 3) {
            dropIndexes(db)
            db.execSQL("ALTER TABLE bills RENAME TO bills_old_v3")
            createBillsTable(db)
            db.execSQL(
                """
                INSERT INTO bills (
                    id, amount, type, category, subcategory, merchant, note, payment_method,
                    source, raw_text, bill_time, created_at, updated_at
                )
                SELECT
                    id, amount, type, category, subcategory, merchant, note, '',
                    CASE WHEN source IN ('text', 'image', 'manual', 'notification')
                         THEN source ELSE 'manual' END,
                    raw_text, bill_time, created_at, updated_at
                FROM bills_old_v3
                """.trimIndent()
            )
            db.execSQL("DROP TABLE bills_old_v3")
            createPendingBillsTable(db)
            createIndexes(db)
        }
    }

    private fun createBillsTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE bills (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                amount REAL NOT NULL,
                type TEXT NOT NULL CHECK(type IN ('income', 'expense')),
                category TEXT NOT NULL DEFAULT '其他',
                subcategory TEXT NOT NULL DEFAULT '',
                merchant TEXT DEFAULT '',
                note TEXT DEFAULT '',
                payment_method TEXT DEFAULT '',
                source TEXT NOT NULL CHECK(source IN ('text', 'image', 'manual', 'notification')),
                raw_text TEXT DEFAULT '',
                bill_time TEXT NOT NULL,
                created_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%d %H:%M', 'now', 'localtime')),
                updated_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%d %H:%M', 'now', 'localtime'))
            )
            """.trimIndent()
        )
    }

    private fun createPendingBillsTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS pending_bills (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                amount REAL NOT NULL,
                type TEXT NOT NULL CHECK(type IN ('income', 'expense')),
                category TEXT NOT NULL DEFAULT '其他',
                subcategory TEXT NOT NULL DEFAULT '',
                merchant TEXT DEFAULT '',
                note TEXT DEFAULT '',
                payment_method TEXT DEFAULT '',
                raw_text TEXT DEFAULT '',
                bill_time TEXT NOT NULL,
                source_package TEXT NOT NULL,
                source_app TEXT NOT NULL,
                notification_key TEXT DEFAULT '',
                created_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%d %H:%M', 'now', 'localtime')),
                updated_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%d %H:%M', 'now', 'localtime'))
            )
            """.trimIndent()
        )
    }

    private fun createIndexes(db: SQLiteDatabase) {
        db.execSQL("CREATE INDEX idx_bill_time ON bills(bill_time)")
        db.execSQL("CREATE INDEX idx_category ON bills(category)")
        db.execSQL("CREATE INDEX idx_type ON bills(type)")
    }

    private fun dropIndexes(db: SQLiteDatabase) {
        db.execSQL("DROP INDEX IF EXISTS idx_bill_time")
        db.execSQL("DROP INDEX IF EXISTS idx_category")
        db.execSQL("DROP INDEX IF EXISTS idx_type")
    }

    companion object {
        const val DB_NAME = "bills.db"
        const val DB_VERSION = 3
    }
}
