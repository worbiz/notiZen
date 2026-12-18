package de.notizen.app.ui.pgp

import de.notizen.core.model.AppError
import de.notizen.core.model.KeyInfo
import de.notizen.core.model.SignatureStatus
import de.notizen.core.model.TrustLevel

internal fun pgpErrorText(error: AppError): String = when (error) {
    AppError.VaultLocked -> "Der Vault ist gesperrt."
    AppError.WrongPassphrase -> "Die Passphrase ist falsch."
    AppError.NoMatchingSecretKey -> "Kein passender privater Schlüssel gefunden."
    AppError.NoEncryptionSubkey -> "Der Schlüssel kann nicht verschlüsseln."
    AppError.NoRecipients -> "Bitte mindestens einen Empfänger wählen."
    AppError.NoSigningKey -> "Der Schlüssel kann nicht signieren."
    AppError.IntegrityFailure -> "Die Integritätsprüfung ist fehlgeschlagen; die Nachricht wurde verändert."
    AppError.PayloadTooLarge -> "Die Eingabe ist zu groß."
    is AppError.KeyNotFound -> "Der Schlüssel wurde nicht gefunden."
    is AppError.PasswordTooShort ->
        "Die Passphrase ist zu kurz (mindestens ${error.minimumLength} Zeichen)."

    is AppError.UnsupportedFormat -> "Nicht unterstützt: ${error.name}."
    is AppError.InvalidParameter -> when (error.name) {
        "secretKey" -> "Für diesen Schlüssel ist kein privater Teil gespeichert."
        "userId" -> "Bitte einen Namen oder eine E-Mail-Adresse angeben."
        "passphraseConfirmation" -> "Die Passphrasen stimmen nicht überein."
        "signature" -> "Die Signatur konnte nicht gelesen werden."
        "ciphertext" -> "Die verschlüsselte Nachricht konnte nicht gelesen werden."
        "keyRing" -> "Der Schlüssel konnte nicht gelesen werden."
        else -> "Ungültige Eingabe: ${error.name}."
    }

    is AppError.Io -> "Speicherfehler: ${error.message}"
    else -> "Vorgang fehlgeschlagen."
}

internal fun fingerprintShort(fingerprint: String): String =
    if (fingerprint.length <= 20) {
        fingerprint
    } else {
        "${fingerprint.take(10)}…${fingerprint.takeLast(10)}"
    }

internal fun fingerprintGrouped(fingerprint: String): String =
    fingerprint.chunked(4).joinToString(" ")

internal fun keyDisplayName(key: KeyInfo): String =
    key.userIds.firstOrNull { it.isNotBlank() }?.trim() ?: fingerprintShort(key.fingerprint)

internal fun trustLabel(trust: TrustLevel): String = when (trust) {
    TrustLevel.UNKNOWN -> "Unbekannt"
    TrustLevel.TRUSTED -> "Vertraut"
    TrustLevel.DISTRUSTED -> "Misstraut"
}

internal fun signatureStatusLabel(status: SignatureStatus): String = when (status) {
    SignatureStatus.VALID -> "Signatur gültig"
    SignatureStatus.INVALID -> "Signatur ungültig"
    SignatureStatus.UNKNOWN_KEY -> "Unbekannter Schlüssel"
    SignatureStatus.EXPIRED_KEY -> "Schlüssel abgelaufen"
    SignatureStatus.REVOKED_KEY -> "Schlüssel widerrufen"
    SignatureStatus.UNSUPPORTED_ALGORITHM -> "Nicht unterstütztes Verfahren"
}
