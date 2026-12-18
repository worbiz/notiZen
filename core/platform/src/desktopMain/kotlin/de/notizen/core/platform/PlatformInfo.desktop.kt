package de.notizen.core.platform

actual fun platformDisplayName(): String {
    val os = System.getProperty("os.name").orEmpty()
    val version = System.getProperty("os.version").orEmpty()
    return if (version.isBlank()) os else "$os $version"
}
