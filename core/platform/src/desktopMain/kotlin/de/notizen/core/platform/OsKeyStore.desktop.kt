package de.notizen.core.platform

import de.notizen.core.model.AppError
import de.notizen.core.model.Outcome
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

class DesktopOsKeyStore(
    private val dataDirectory: Path,
) : OsKeyStore {

    private val windowsFile: Path = dataDirectory.resolve("os-keystore.bin")

    override fun isAvailable(): Boolean {
        val os = System.getProperty("os.name").orEmpty().lowercase()
        return when {
            os.contains("win") -> commandAvailable("powershell")
            os.contains("linux") -> commandAvailable("secret-tool")
            else -> false
        }
    }

    override fun storeSecret(alias: String, secret: CharArray): Outcome<Unit> {
        if (!isAvailable()) return Outcome.Err(AppError.SecureStorageUnavailable)
        val os = System.getProperty("os.name").orEmpty().lowercase()
        return when {
            os.contains("win") -> runWindowsStore(secret)
            os.contains("linux") -> runLinuxStore(secret)
            else -> Outcome.Err(AppError.SecureStorageUnavailable)
        }
    }

    override fun loadSecret(alias: String): Outcome<CharArray?> {
        if (!isAvailable()) return Outcome.Err(AppError.SecureStorageUnavailable)
        val os = System.getProperty("os.name").orEmpty().lowercase()
        return when {
            os.contains("win") -> runWindowsLoad()
            os.contains("linux") -> runLinuxLoad()
            else -> Outcome.Err(AppError.SecureStorageUnavailable)
        }
    }

    override fun deleteSecret(alias: String): Outcome<Unit> {
        val os = System.getProperty("os.name").orEmpty().lowercase()
        return try {
            when {
                os.contains("win") -> Files.deleteIfExists(windowsFile)
                os.contains("linux") -> {
                    val process = ProcessBuilder(
                        "secret-tool", "clear",
                        "service", "de.notizen.app",
                        "account", "vault",
                    ).redirectErrorStream(true).start()
                    process.waitFor()
                }
            }
            Outcome.Ok(Unit)
        } catch (e: Exception) {
            Outcome.Err(AppError.Io("Geheimnis konnte nicht gelöscht werden: ${e.message}"))
        }
    }

    private fun runLinuxStore(secret: CharArray): Outcome<Unit> {
        return try {
            val process = ProcessBuilder(
                "secret-tool", "store",
                "--label=notiZen",
                "service", "de.notizen.app",
                "account", "vault",
            ).redirectErrorStream(true).start()
            process.outputStream.use { output ->
                output.write(String(secret).toByteArray(Charsets.UTF_8))
                output.flush()
            }
            val exit = process.waitFor()
            if (exit == 0) Outcome.Ok(Unit)
            else Outcome.Err(AppError.Io("Geheimnis konnte nicht gespeichert werden (Exit $exit)"))
        } catch (e: Exception) {
            Outcome.Err(AppError.Io("Geheimnis konnte nicht gespeichert werden: ${e.message}"))
        }
    }

    private fun runLinuxLoad(): Outcome<CharArray?> {
        return try {
            val process = ProcessBuilder(
                "secret-tool", "lookup",
                "service", "de.notizen.app",
                "account", "vault",
            ).redirectErrorStream(true).start()
            val output = process.inputStream.readBytes()
            val exit = process.waitFor()
            if (exit != 0) return Outcome.Ok(null)
            val text = output.toString(Charsets.UTF_8).trimEnd('\n', '\r')
            if (text.isEmpty()) Outcome.Ok(null) else Outcome.Ok(text.toCharArray())
        } catch (e: Exception) {
            Outcome.Err(AppError.Io("Geheimnis konnte nicht gelesen werden: ${e.message}"))
        }
    }

    private fun runWindowsStore(secret: CharArray): Outcome<Unit> {
        return try {
            dataDirectory.toFile().mkdirs()
            val script = """
                ${'$'}ErrorActionPreference = 'Stop'
                ${'$'}path = ${'$'}args[0]
                ${'$'}password = [Console]::In.ReadToEnd().TrimEnd("`r", "`n")
                ${'$'}secure = ConvertTo-SecureString -String ${'$'}password -AsPlainText -Force
                ${'$'}encrypted = ${'$'}secure | ConvertFrom-SecureString
                [System.IO.File]::WriteAllText(${'$'}path, ${'$'}encrypted)
            """.trimIndent()
            val process = ProcessBuilder(
                "powershell", "-NoProfile", "-NonInteractive",
                "-ExecutionPolicy", "Bypass",
                "-Command", script,
                windowsFile.toString(),
            ).redirectErrorStream(true).start()
            process.outputStream.use { output ->
                output.write(String(secret).toByteArray(Charsets.UTF_8))
                output.flush()
            }
            val exit = process.waitFor()
            if (exit == 0) Outcome.Ok(Unit)
            else {
                val message = process.inputStream.readBytes().toString(Charsets.UTF_8)
                Outcome.Err(AppError.Io("Geheimnis konnte nicht gespeichert werden: $message"))
            }
        } catch (e: Exception) {
            Outcome.Err(AppError.Io("Geheimnis konnte nicht gespeichert werden: ${e.message}"))
        }
    }

    private fun runWindowsLoad(): Outcome<CharArray?> {
        if (!Files.exists(windowsFile)) return Outcome.Ok(null)
        return try {
            val script = """
                ${'$'}ErrorActionPreference = 'Stop'
                ${'$'}path = ${'$'}args[0]
                ${'$'}encrypted = Get-Content -Raw ${'$'}path
                ${'$'}secure = ConvertTo-SecureString ${'$'}encrypted
                ${'$'}bstr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR(${'$'}secure)
                [Runtime.InteropServices.Marshal]::PtrToStringAuto(${'$'}bstr)
            """.trimIndent()
            val process = ProcessBuilder(
                "powershell", "-NoProfile", "-NonInteractive",
                "-ExecutionPolicy", "Bypass",
                "-Command", script,
                windowsFile.toString(),
            ).redirectErrorStream(true).start()
            val output = process.inputStream.readBytes()
            val exit = process.waitFor()
            if (exit != 0) {
                return Outcome.Err(AppError.Io("Geheimnis konnte nicht gelesen werden: ${output.toString(Charsets.UTF_8)}"))
            }
            val text = output.toString(Charsets.UTF_8).trimEnd('\n', '\r')
            if (text.isEmpty()) Outcome.Ok(null) else Outcome.Ok(text.toCharArray())
        } catch (e: Exception) {
            Outcome.Err(AppError.Io("Geheimnis konnte nicht gelesen werden: ${e.message}"))
        }
    }

    private fun commandAvailable(command: String): Boolean {
        return try {
            val check = if (System.getProperty("os.name").orEmpty().lowercase().contains("win")) {
                ProcessBuilder("where", command)
            } else {
                ProcessBuilder("sh", "-c", "command -v " + command)
            }
            check.redirectErrorStream(true).start().waitFor() == 0
        } catch (_: Exception) {
            false
        }
    }

}

fun createOsKeyStore(dataDirectory: Path): OsKeyStore = DesktopOsKeyStore(dataDirectory)
