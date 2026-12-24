package org.snapbill.app.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class BillDatabaseHelper(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        createBillsTable(db)
        createPendingBillsTable(db)
        createPaymentEventsTable(db)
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
            createPaymentEventsTable(db)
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
                    CASE WHEN source IN ('text', 'image', 'manual', 'notification', 'accessibility')
                         THEN source ELSE 'manual' END,
                    raw_text, bill_time, created_at, updated_at
                FROM bills_old_v3
                """.trimIndent()
            )
            db.execSQL("DROP TABLE bills_old_v3")
            createPendingBillsTable(db)
            createPaymentEventsTable(db)
            createIndexes(db)
        }
        if (oldVersion < 4) {
            if (oldVersion >= 3) {
                rebuildBillsForV4(db)
            }
            ensurePendingColumns(db)
            createPaymentEventsTable(db)
            db.execSQL(
                """
                UPDATE pending_bills
                SET scene_package = source_package
                WHERE scene_package = ''
                """.trimIndent()
            )
            db.execSQL(
                """
                UPDATE pending_bills
                SET scene_app = source_app
                WHERE scene_app = ''
                """.trimIndent()
            )
            db.execSQL(
                """
                UPDATE pending_bills
                SET gateway_package = source_package
                WHERE source_kind = 'notification' AND gateway_package = ''
                """.trimIndent()
            )
            db.execSQL(
                """
                UPDATE pending_bills
                SET gateway_name = source_app
                WHERE source_kind = 'notification' AND gateway_name = ''
                """.trimIndent()
            )
            db.execSQL(
                """
                INSERT INTO payment_events (
                    event_key, transaction_id, fingerprint, amount, type, occurred_at,
                    notification_seen, accessibility_seen, pending_id, status,
                    scene_package, gateway_package, updated_at
                )
                SELECT
                    'n:' || notification_key,
                    upper(transaction_id),
                    '',
                    amount,
                    type,
                    COALESCE(
                        CAST(strftime('%s', bill_time) AS INTEGER) * 1000,
                        CAST(strftime('%s', 'now') AS INTEGER) * 1000
                    ),
                    1,
                    0,
                    id,
                    'pending',
                    scene_package,
                    gateway_package,
                    CAST(strftime('%s', 'now') AS INTEGER)
                FROM pending_bills
                WHERE notification_key <> ''
                  AND NOT EXISTS (
                      SELECT 1 FROM payment_events
                      WHERE payment_events.pending_id = pending_bills.id
                  )
                """.trimIndent()
            )
            createIndexes(db)
        }
    }

    private fun rebuildBillsForV4(db: SQLiteDatabase) {
        db.execSQL("DROP INDEX IF EXISTS idx_bill_time")
        db.execSQL("DROP INDEX IF EXISTS idx_category")
        db.execSQL("DROP INDEX IF EXISTS idx_type")
        db.execSQL("ALTER TABLE bills RENAME TO bills_old_v4")
        createBillsTable(db)
        db.execSQL(
            """
            INSERT INTO bills (
                id, amount, type, category, subcategory, merchant, note, payment_method,
                source, raw_text, bill_time, created_at, updated_at
            )
            SELECT
                id, amount, type, category, subcategory, merchant, note, payment_method,
                CASE WHEN source IN ('text', 'image', 'manual', 'notification', 'accessibility')
                     THEN source ELSE 'manual' END,
                raw_text, bill_time, created_at, updated_at
            FROM bills_old_v4
            """.trimIndent()
        )
        db.execSQL("DROP TABLE bills_old_v4")
    }

    private fun ensurePendingColumns(db: SQLiteDatabase) {
        ensureColumn(db, "pending_bills", "source_kind", "TEXT NOT NULL DEFAULT 'notification'")
        ensureColumn(db, "pending_bills", "scene_package", "TEXT NOT NULL DEFAULT ''")
        ensureColumn(db, "pending_bills", "scene_app", "TEXT NOT NULL DEFAULT ''")
        ensureColumn(db, "pending_bills", "gateway_package", "TEXT NOT NULL DEFAULT ''")
        ensureColumn(db, "pending_bills", "gateway_name", "TEXT NOT NULL DEFAULT ''")
        ensureColumn(db, "pending_bills", "transaction_id", "TEXT NOT NULL DEFAULT ''")
        ensureColumn(db, "pending_bills", "event_key", "TEXT NOT NULL DEFAULT ''")
        ensureColumn(db, "pending_bills", "user_edited", "INTEGER NOT NULL DEFAULT 0")
        ensureColumn(db, "pending_bills", "banner_dismissed", "INTEGER NOT NULL DEFAULT 0")
    }

    private fun ensureColumn(
        db: SQLiteDatabase,
        table: String,
        column: String,
        definition: String
    ) {
        var exists = false
        db.rawQuery("PRAGMA table_info($table)", null).use { cursor ->
            val nameIndex = cursor.getColumnIndex("name")
            while (cursor.moveToNext()) {
                if (nameIndex >= 0 && cursor.getString(nameIndex) == column) {
                    exists = true
                    break
                }
            }
        }
        if (!exists) {
            db.execSQL("ALTER TABLE $table ADD COLUMN $column $definition")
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
                source TEXT NOT NULL CHECK(source IN (
                    'text', 'image', 'manual', 'notification', 'accessibility'
                )),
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
                source_kind TEXT NOT NULL DEFAULT 'notification',
                scene_package TEXT NOT NULL DEFAULT '',
                scene_app TEXT NOT NULL DEFAULT '',
                gateway_package TEXT NOT NULL DEFAULT '',
                gateway_name TEXT NOT NULL DEFAULT '',
                transaction_id TEXT NOT NULL DEFAULT '',
                event_key TEXT NOT NULL DEFAULT '',
                user_edited INTEGER NOT NULL DEFAULT 0,
                banner_dismissed INTEGER NOT NULL DEFAULT 0,
                created_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%d %H:%M', 'now', 'localtime')),
                updated_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%d %H:%M', 'now', 'localtime'))
            )
            """.trimIndent()
        )
    }

    private fun createPaymentEventsTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS payment_events (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                event_key TEXT NOT NULL DEFAULT '',
                secondary_event_key TEXT NOT NULL DEFAULT '',
                transaction_id TEXT NOT NULL DEFAULT '',
                fingerprint TEXT NOT NULL DEFAULT '',
                amount REAL NOT NULL,
                type TEXT NOT NULL CHECK(type IN ('income', 'expense')),
                occurred_at INTEGER NOT NULL,
                notification_seen INTEGER NOT NULL DEFAULT 0,
                accessibility_seen INTEGER NOT NULL DEFAULT 0,
                pending_id INTEGER NOT NULL DEFAULT 0,
                bill_id INTEGER,
                status TEXT NOT NULL DEFAULT 'pending',
                scene_package TEXT NOT NULL DEFAULT '',
                gateway_package TEXT NOT NULL DEFAULT '',
                updated_at INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
    }

    private fun createIndexes(db: SQLiteDatabase) {
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_bill_time ON bills(bill_time)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_category ON bills(category)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_type ON bills(type)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_event_key ON payment_events(event_key)")
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS idx_event_transaction ON payment_events(transaction_id)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS idx_event_fingerprint ON payment_events(fingerprint)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS idx_event_pending ON payment_events(pending_id)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS idx_event_occurred ON payment_events(occurred_at)"
        )
    }

    private fun dropIndexes(db: SQLiteDatabase) {
        db.execSQL("DROP INDEX IF EXISTS idx_bill_time")
        db.execSQL("DROP INDEX IF EXISTS idx_category")
        db.execSQL("DROP INDEX IF EXISTS idx_type")
    }

    companion object {
        const val DB_NAME = "bills.db"
        const val DB_VERSION = 4
    }
}
