package de.notizen.core.data

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import de.notizen.db.NotizenDatabase
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermissions

/**
 * Opens the SQLite database below the desktop app-data directory. The database
 * itself is not encrypted, but every note payload is an authenticated
 * AES-GCM ciphertext.
 */
fun createDesktopDatabase(databasePath: Path): DatabaseHandle {
    val absolutePath = databasePath.toAbsolutePath().normalize()
    val parent = absolutePath.parent
    if (parent != null) {
        Files.createDirectories(parent)
        setDirectoryPermissions(parent)
    }

    val existsWithContent = Files.exists(absolutePath) && Files.size(absolutePath) > 0L
    val driver = JdbcSqliteDriver("jdbc:sqlite:$absolutePath")
    try {
        if (!existsWithContent) {
            NotizenDatabase.Schema.create(driver)
        }
        setFilePermissions(absolutePath)
    } catch (error: Exception) {
        driver.close()
        throw error
    }
    return DatabaseHandle(NotizenDatabase(driver), driver)
}

private fun setDirectoryPermissions(path: Path) {
    try {
        Files.setPosixFilePermissions(
            path,
            PosixFilePermissions.fromString("rwx------"),
        )
    } catch (_: UnsupportedOperationException) {
        // Windows and some file systems do not expose POSIX modes.
    }
}

private fun setFilePermissions(path: Path) {
    try {
        Files.setPosixFilePermissions(
            path,
            PosixFilePermissions.fromString("rw-------"),
        )
    } catch (_: UnsupportedOperationException) {
        // Windows and some file systems do not expose POSIX modes.
    }
}
