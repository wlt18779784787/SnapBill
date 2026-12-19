package org.snapbill.app.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class BillDatabaseHelper(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE bills (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                amount REAL NOT NULL,
                type TEXT NOT NULL CHECK(type IN ('income', 'expense')),
                category TEXT NOT NULL DEFAULT '其他',
                merchant TEXT DEFAULT '',
                note TEXT DEFAULT '',
                source TEXT NOT NULL CHECK(source IN ('text', 'image')),
                raw_text TEXT DEFAULT '',
                bill_time TEXT NOT NULL,
                created_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%d %H:%M', 'now', 'localtime')),
                updated_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%d %H:%M', 'now', 'localtime'))
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_bill_time ON bills(bill_time)")
        db.execSQL("CREATE INDEX idx_category ON bills(category)")
        db.execSQL("CREATE INDEX idx_type ON bills(type)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Version 1: no migrations yet.
    }

    companion object {
        const val DB_NAME = "bills.db"
        const val DB_VERSION = 1
    }
}
