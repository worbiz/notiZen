package de.notizen.core.platform

import java.nio.file.Path

/**
 * Per-user desktop data directory. Linux follows XDG, Windows uses
 * `LOCALAPPDATA`. The directory is created lazily by the vault/database layer.
 */
fun appDataDirectory(): Path {
    val osName = System.getProperty("os.name").orEmpty().lowercase()
    val base = if (osName.contains("win")) {
        envPath("LOCALAPPDATA")
            ?: Path.of(userHome(), "AppData", "Local")
    } else {
        envPath("XDG_DATA_HOME")
            ?: Path.of(userHome(), ".local", "share")
    }
    return base.resolve("notiZen")
}

private fun envPath(name: String): Path? =
    System.getenv(name)?.takeIf { it.isNotBlank() }?.let(Path::of)

private fun userHome(): String =
    requireNotNull(System.getProperty("user.home")) { "user.home is not set" }
