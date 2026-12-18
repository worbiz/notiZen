package de.notizen.core.crypto.internal

import de.notizen.core.crypto.VaultFormat
import de.notizen.core.model.AppError
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption
import java.nio.file.attribute.PosixFilePermissions

/**
 * Reads and atomically creates the vault file inside an app-private directory.
 * Passwords and keys never reach this class.
 */
internal class VaultFileStore(directory: Path) {
    private val directory = directory.toAbsolutePath().normalize()
    private val vaultFile = this.directory.resolve(VAULT_FILE_NAME)

    fun exists(): Boolean =
        Files.isRegularFile(vaultFile, LinkOption.NOFOLLOW_LINKS)

    fun read(): ByteArray {
        if (!Files.exists(vaultFile, LinkOption.NOFOLLOW_LINKS)) {
            throw NoSuchFileException(vaultFile.toString())
        }
        if (Files.isSymbolicLink(vaultFile) ||
            !Files.isRegularFile(vaultFile, LinkOption.NOFOLLOW_LINKS)
        ) {
            throw IOException("Vault path is not a regular file")
        }

        val size = Files.size(vaultFile)
        if (size != VaultFormat.MIN_FILE_BYTES.toLong()) {
            throw VaultFormatException(AppError.InvalidVaultFormat)
        }

        return Files.readAllBytes(vaultFile).also {
            if (it.size != VaultFormat.MIN_FILE_BYTES) {
                throw VaultFormatException(AppError.InvalidVaultFormat)
            }
        }
    }

    fun writeNew(data: ByteArray) {
        require(data.size == VaultFormat.MIN_FILE_BYTES)
        ensurePrivateDirectory()

        if (Files.exists(vaultFile, LinkOption.NOFOLLOW_LINKS)) {
            throw FileAlreadyExistsException(vaultFile.toString())
        }

        writeAtomically(data, replace = false)
    }

    fun writeReplace(data: ByteArray) {
        require(data.size == VaultFormat.MIN_FILE_BYTES)
        if (!Files.exists(vaultFile, LinkOption.NOFOLLOW_LINKS)) {
            throw NoSuchFileException(vaultFile.toString())
        }
        if (Files.isSymbolicLink(vaultFile) ||
            !Files.isRegularFile(vaultFile, LinkOption.NOFOLLOW_LINKS)
        ) {
            throw IOException("Vault path is not a regular file")
        }

        writeAtomically(data, replace = true)
    }

    private fun writeAtomically(data: ByteArray, replace: Boolean) {
        val tempFile = Files.createTempFile(directory, ".vault-", ".tmp")
        var moved = false
        try {
            setPermissions(tempFile, "rw-------")
            writeSynced(tempFile, data)
            try {
                if (replace) {
                    Files.move(
                        tempFile,
                        vaultFile,
                        StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING,
                    )
                } else {
                    Files.move(tempFile, vaultFile, StandardCopyOption.ATOMIC_MOVE)
                }
            } catch (_: AtomicMoveNotSupportedException) {
                if (replace) {
                    Files.move(
                        tempFile,
                        vaultFile,
                        StandardCopyOption.REPLACE_EXISTING,
                    )
                } else {
                    Files.move(tempFile, vaultFile)
                }
            }
            moved = true
        } finally {
            if (!moved) {
                try {
                    Files.deleteIfExists(tempFile)
                } catch (_: IOException) {
                    // Best effort cleanup; the original failure is more relevant.
                }
            }
        }
    }

    private fun ensurePrivateDirectory() {
        Files.createDirectories(directory)
        setPermissions(directory, "rwx------")
    }

    private fun writeSynced(path: Path, data: ByteArray) {
        FileChannel.open(
            path,
            StandardOpenOption.WRITE,
            StandardOpenOption.TRUNCATE_EXISTING,
        ).use { channel ->
            val buffer = ByteBuffer.wrap(data)
            while (buffer.hasRemaining()) {
                channel.write(buffer)
            }
            channel.force(true)
        }
    }

    private fun setPermissions(path: Path, permissions: String) {
        try {
            Files.setPosixFilePermissions(
                path,
                PosixFilePermissions.fromString(permissions),
            )
        } catch (_: UnsupportedOperationException) {
            // Windows and some Android file systems do not expose POSIX modes.
        }
    }

    private companion object {
        const val VAULT_FILE_NAME = "vault.bin"
    }
}
