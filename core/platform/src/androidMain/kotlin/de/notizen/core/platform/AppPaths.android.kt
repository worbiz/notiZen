package de.notizen.core.platform

import android.content.Context
import java.io.File
import java.nio.file.Path

/**
 * App-private directory for the vault and future key material.
 *
 * `noBackupFilesDir` is excluded from Android backup transports; combined with
 * `allowBackup=false`, vault material never enters a cloud backup. The SQLite
 * database is opened separately via `createAndroidDatabase` in the app's
 * sandboxed databases directory.
 */
fun appDataDirectory(context: Context): Path =
    File(context.noBackupFilesDir, "notizen").toPath()
