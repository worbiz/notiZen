package de.notizen.core.data

import android.content.Context
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import de.notizen.db.NotizenDatabase

/**
 * Opens the app-private SQLite database. Android stores it below the app's
 * databases directory, which is excluded from other apps by the sandbox.
 */
fun createAndroidDatabase(
    context: Context,
    name: String = DatabaseContract.FILE_NAME,
): DatabaseHandle {
    val driver = AndroidSqliteDriver(
        NotizenDatabase.Schema,
        context.applicationContext,
        name,
    )
    return DatabaseHandle(NotizenDatabase(driver), driver)
}
