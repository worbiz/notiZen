package de.notizen.app.ui.pgp

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Error
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.notizen.core.model.KeyInfo
import de.notizen.core.model.SignatureStatus
import de.notizen.core.model.SignatureVerification

@Composable
fun CryptoScreen(
    keys: List<KeyInfo>,
    keysLoading: Boolean,
    controller: CryptoTextController,
) {
    var tab by remember { mutableStateOf(0) }
    val titles = listOf("Verschlüsseln", "Entschlüsseln", "Signieren", "Prüfen")

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 12.dp)) {
            Text(
                text = "Kryptographie",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "OpenPGP-Operationen laufen ausschließlich lokal auf diesem Gerät.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        ScrollableTabRow(selectedTabIndex = tab, edgePadding = 24.dp) {
            titles.forEachIndexed { index, title ->
                Tab(
                    selected = tab == index,
                    onClick = { tab = index },
                    text = { Text(title) },
                    modifier = Modifier.testTag("crypto-tab-$index"),
                )
            }
        }
        Box(Modifier.weight(1f)) {
            when (tab) {
                0 -> EncryptSection(keys, keysLoading, controller)
                1 -> DecryptSection(keys, keysLoading, controller)
                2 -> SignSection(keys, keysLoading, controller)
                else -> VerifySection(keys, keysLoading, controller)
            }
        }
    }
}

@Composable
private fun EncryptSection(
    keys: List<KeyInfo>,
    keysLoading: Boolean,
    controller: CryptoTextController,
) {
    val state = controller.encrypt
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        KeyDropdown(
            tag = "encrypt-recipient",
            label = "Empfänger",
            keys = keys.filter { it.canEncrypt },
            selectedFingerprint = state.recipientFingerprint,
            emptyText = if (keysLoading) "Schlüssel werden geladen…" else "Kein Verschlüsselungsschlüssel vorhanden",
            onSelect = controller::setEncryptRecipient,
        )
        OutlinedTextField(
            value = state.input,
            onValueChange = controller::setEncryptInput,
            label = { Text("Klartext") },
            minLines = 5,
            maxLines = 12,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(
                onClick = controller::encryptText,
                enabled = !state.busy,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.testTag("encrypt-action"),
            ) {
                if (state.busy) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                }
                Text("Verschlüsseln")
            }
            if (state.output.isNotEmpty()) {
                Spacer(Modifier.width(12.dp))
                OutlinedButton(
                    onClick = controller::clearEncryptOutput,
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Text("Leeren")
                }
            }
        }
        if (state.output.isNotEmpty()) {
            OutputField(label = "Verschlüsselte Nachricht (Armor)", value = state.output)
        }
        InfoText(
            "Die Nachricht wird mit AES-256 verschlüsselt und mit einem " +
                "Integritätsschutz (MDC) versehen. Nur der Inhaber des privaten Schlüssels " +
                "kann sie wieder lesen.",
        )
    }
}

@Composable
private fun DecryptSection(
    keys: List<KeyInfo>,
    keysLoading: Boolean,
    controller: CryptoTextController,
) {
    val state = controller.decrypt
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        KeyDropdown(
            tag = "decrypt-key",
            label = "Eigener privater Schlüssel",
            keys = keys.filter { it.isSecret },
            selectedFingerprint = state.keyFingerprint,
            emptyText = if (keysLoading) "Schlüssel werden geladen…" else "Kein privater Schlüssel vorhanden",
            onSelect = controller::setDecryptKey,
        )
        OutlinedTextField(
            value = state.passphrase,
            onValueChange = controller::setDecryptPassphrase,
            label = { Text("Passphrase des Schlüssels") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = state.ciphertext,
            onValueChange = controller::setDecryptCiphertext,
            label = { Text("Verschlüsselte Nachricht") },
            placeholder = { Text("-----BEGIN PGP MESSAGE-----") },
            minLines = 4,
            maxLines = 10,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(
                onClick = controller::decryptText,
                enabled = !state.busy,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.testTag("decrypt-action"),
            ) {
                if (state.busy) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                }
                Text("Entschlüsseln")
            }
            if (state.plaintext.isNotEmpty()) {
                Spacer(Modifier.width(12.dp))
                OutlinedButton(
                    onClick = controller::clearDecryptResult,
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Text("Leeren")
                }
            }
        }
        state.signerInfo?.let { info ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(info, style = MaterialTheme.typography.bodySmall)
            }
        }
        if (state.plaintext.isNotEmpty()) {
            OutputField(label = "Klartext", value = state.plaintext)
        }
    }
}

@Composable
private fun SignSection(
    keys: List<KeyInfo>,
    keysLoading: Boolean,
    controller: CryptoTextController,
) {
    val state = controller.sign
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        KeyDropdown(
            tag = "sign-key",
            label = "Signaturschlüssel",
            keys = keys.filter { it.isSecret && it.canSign },
            selectedFingerprint = state.keyFingerprint,
            emptyText = if (keysLoading) "Schlüssel werden geladen…" else "Kein privater Signaturschlüssel vorhanden",
            onSelect = controller::setSignKey,
        )
        OutlinedTextField(
            value = state.passphrase,
            onValueChange = controller::setSignPassphrase,
            label = { Text("Passphrase des Schlüssels") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = state.text,
            onValueChange = controller::setSignText,
            label = { Text("Text") },
            minLines = 5,
            maxLines = 12,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(
                onClick = controller::signText,
                enabled = !state.busy,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.testTag("sign-action"),
            ) {
                if (state.busy) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                }
                Text("Signieren")
            }
            if (state.signature.isNotEmpty()) {
                Spacer(Modifier.width(12.dp))
                OutlinedButton(
                    onClick = controller::clearSignOutput,
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Text("Leeren")
                }
            }
        }
        if (state.signature.isNotEmpty()) {
            OutputField(label = "Abgetrennte Signatur (SHA-256)", value = state.signature)
        }
        InfoText(
            "Die Signatur wird als abgetrennter Armor-Block erzeugt (BINARY_DOCUMENT, SHA-256). " +
                "Empfänger benötigen den Originaltext und den öffentlichen Schlüssel.",
        )
    }
}

@Composable
private fun VerifySection(
    keys: List<KeyInfo>,
    keysLoading: Boolean,
    controller: CryptoTextController,
) {
    val state = controller.verify
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        KeyDropdown(
            tag = "verify-key",
            label = "Schlüssel des Absenders",
            keys = keys,
            selectedFingerprint = state.keyFingerprint,
            emptyText = if (keysLoading) "Schlüssel werden geladen…" else "Kein Schlüssel vorhanden",
            onSelect = controller::setVerifyKey,
        )
        OutlinedTextField(
            value = state.text,
            onValueChange = controller::setVerifyText,
            label = { Text("Originaltext") },
            minLines = 4,
            maxLines = 10,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = state.signature,
            onValueChange = controller::setVerifySignature,
            label = { Text("Signatur") },
            placeholder = { Text("-----BEGIN PGP SIGNATURE-----") },
            minLines = 3,
            maxLines = 8,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(
                onClick = controller::verifyText,
                enabled = !state.busy,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.testTag("verify-action"),
            ) {
                if (state.busy) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                }
                Text("Prüfen")
            }
            if (state.verification != null) {
                Spacer(Modifier.width(12.dp))
                OutlinedButton(
                    onClick = controller::clearVerifyResult,
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Text("Leeren")
                }
            }
        }
        state.verification?.let { VerificationCard(it) }
    }
}

@Composable
private fun VerificationCard(verification: SignatureVerification) {
    val valid = verification.status == SignatureStatus.VALID
    val container = when (verification.status) {
        SignatureStatus.VALID -> MaterialTheme.colorScheme.primaryContainer
        SignatureStatus.INVALID -> MaterialTheme.colorScheme.errorContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val onContainer = when (verification.status) {
        SignatureStatus.VALID -> MaterialTheme.colorScheme.onPrimaryContainer
        SignatureStatus.INVALID -> MaterialTheme.colorScheme.onErrorContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = container),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = when {
                        valid -> Icons.Outlined.CheckCircle
                        verification.status == SignatureStatus.INVALID -> Icons.Outlined.Error
                        else -> Icons.Outlined.Warning
                    },
                    contentDescription = null,
                    tint = onContainer,
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = signatureStatusLabel(verification.status),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = onContainer,
                )
            }
            Spacer(Modifier.height(8.dp))
            detailLine("Schlüssel", verification.signerUserId ?: "unbekannt", onContainer)
            verification.signerFingerprint?.let {
                detailLine("Fingerabdruck", fingerprintGrouped(it), onContainer, monospace = true)
            }
            verification.keyId?.let { detailLine("Key-ID", it, onContainer, monospace = true) }
            verification.hashAlgorithm?.let { detailLine("Hash", it, onContainer) }
            verification.trust?.let { detailLine("Vertrauen", trustLabel(it), onContainer) }
        }
    }
}

@Composable
private fun detailLine(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color,
    monospace: Boolean = false,
) {
    Text(
        text = "$label: $value",
        style = MaterialTheme.typography.bodySmall,
        fontFamily = if (monospace) FontFamily.Monospace else null,
        color = color,
    )
}

@Composable
private fun KeyDropdown(
    tag: String,
    label: String,
    keys: List<KeyInfo>,
    selectedFingerprint: String?,
    emptyText: String,
    onSelect: (String) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val selected = keys.firstOrNull { it.fingerprint == selectedFingerprint }

    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))
        Box {
            OutlinedButton(
                onClick = { open = true },
                enabled = keys.isNotEmpty(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("$tag-button"),
            ) {
                Text(
                    text = selected?.let(::keyDisplayName)
                        ?: if (keys.isEmpty()) emptyText else "Bitte Schlüssel wählen",
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Start,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Icon(Icons.Outlined.ArrowDropDown, contentDescription = "Schlüssel wählen")
            }
            DropdownMenu(
                expanded = open,
                onDismissRequest = { open = false },
                modifier = Modifier
                    .heightIn(max = 320.dp)
                    .widthIn(min = 280.dp),
            ) {
                keys.forEachIndexed { index, key ->
                    DropdownMenuItem(
                        modifier = Modifier.testTag("$tag-option-$index"),
                        text = {
                            Column {
                                Text(
                                    text = keyDisplayName(key),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = fingerprintShort(key.fingerprint),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                        onClick = {
                            open = false
                            onSelect(key.fingerprint)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun OutputField(label: String, value: String) {
    val clipboard = LocalClipboardManager.current
    OutlinedTextField(
        value = value,
        onValueChange = {},
        readOnly = true,
        label = { Text(label) },
        minLines = 5,
        maxLines = 12,
        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
        trailingIcon = {
            IconButton(onClick = { clipboard.setText(AnnotatedString(value)) }) {
                Icon(Icons.Outlined.ContentCopy, contentDescription = "In Zwischenablage kopieren")
            }
        },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun InfoText(text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Icon(
            imageVector = Icons.Outlined.Info,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
