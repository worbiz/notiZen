package de.notizen.core.data

import app.cash.sqldelight.db.SqlDriver
import de.notizen.db.NotizenDatabase

/** Owns the SQLDelight driver and the generated database facade. */
class DatabaseHandle internal constructor(
    val database: NotizenDatabase,
    private val driver: SqlDriver,
) : AutoCloseable {
    private var closed = false

    override fun close() {
        if (closed) return
        closed = true
        driver.close()
    }
}
