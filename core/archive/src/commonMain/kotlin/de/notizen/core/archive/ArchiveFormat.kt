package de.notizen.core.archive

enum class ArchiveFormat(
    val displayName: String,
    val extension: String,
    val singleStream: Boolean = false,
) {
    ZIP("ZIP", "zip"),
    SEVEN_ZIP("7z", "7z"),
    TAR("TAR", "tar"),
    TAR_GZ("TAR.GZ", "tar.gz"),
    TAR_BZ2("TAR.BZ2", "tar.bz2"),
    TAR_XZ("TAR.XZ", "tar.xz"),
    TAR_LZMA("TAR.LZMA", "tar.lzma"),
    TAR_7Z("TAR.7Z", "tar.7z"),
    GZ("GZ", "gz", singleStream = true),
    BZ2("BZ2", "bz2", singleStream = true),
    XZ("XZ", "xz", singleStream = true),
    LZMA("LZMA", "lzma", singleStream = true),
}
