# Architektur

## Zielbild

notiZen ist eine lokale Anwendung ohne Benutzerkonto und ohne Netzwerkfunktionen.
Android und Desktop teilen Domänenlogik und Oberfläche; plattformspezifische
Integrationen liegen hinter kleinen Schnittstellen.

```
composeApp (Compose Multiplatform)
    │
    ├── core:model        Domänenmodelle und Fehler
    ├── core:common       Konstanten
    ├── core:platform     Plattforminformationen und app-private Pfade
    ├── core:data         SQLDelight-Schema und Repositories
    ├── core:crypto       Vault- und OpenPGP-Kryptographie
    ├── core:archive      Archivverarbeitung
    └── core:export       Dokumentexport
            │
      androidApp / desktopApp
            │
      DocumentAccess (SAF bzw. native Dialoge)
```

## Vault-Grenze

Der Vault-Kern ist in `core:crypto` implementiert:

- zufälliger 256-Bit-Vault-Schlüssel,
- PBKDF2-HMAC-SHA256 mit 600.000 Standard-Iterationen (Minimum 310.000),
- AES-256-GCM für den gewrappten Vault-Schlüssel und für Payloads,
- HKDF-SHA256 zur Trennung von Notiz- und Suchschlüssel,
- versioniertes, exakt 124 Bytes großes Vault-Dateiformat,
- atomare Dateisetzung mit `fsync` und POSIX-Rechten, sofern verfügbar,
- Passwortwechsel durch Neuverpacken des unveränderten Vault-Schlüssels.

Das Dateiformat ist in [`VAULT_FORMAT.md`](VAULT_FORMAT.md) dokumentiert.
Notizinhalte und private Schlüssel werden anwendungsseitig verschlüsselt.
Das Theme und öffentliche Metadaten können unverschlüsselt bleiben.

Die optionale OS-Keystore-Anbindung ist implementiert: Android Keystore,
Windows DPAPI und Linux Secret Service können das Vault-Passwort für einen
optionalen App-Lock speichern. Passwortwechsel und Magic-Bytes-Erkennung für
Archive sind ebenfalls implementiert.

## Datenbank

SQLDelight hält nur verschlüsselte Payloads und technische Metadaten:

- `notes`: ID, Revision, Nonce, Ciphertext
- `keys`: Fingerprint, Algorithmus, öffentliche Armor, verschlüsselte private
  Armor, Trust-Status und Nutzungszeitpunkte
- `settings`: nicht-sensible Schlüssel/Wert-Paare, z. B. das Theme

Die Datenbank selbst ist nicht verschlüsselt; die schutzbedürftigen Inhalte
sind es. Schreibkonflikte werden über Revisionen erkannt.

`core:data` enthält zusätzlich:

- `NotesRepository`/`EncryptedNotesRepository`: verschlüsselt jede
  Notiz-Revision mit AES-256-GCM und bindet sie über AAD an Notiz-ID und
  Revision; veraltete Updates und Löschvorgänge liefern
  `AppError.Conflict(currentRevision)`.
- `NotePayloadCodec`: versioniertes Binärformat für Titel, Markdown, Pinning
  und Zeitstempel mit harten Größenlimits (2 MiB gesamt, 4 KiB Titel).
- `PgpKeyRepository`: speichert öffentliche Schlüssel als ASCII-Armor und
  private Schlüssel zusätzlich verschlüsselt über `VaultSession` mit der
  Pseudo-Notiz-ID `pgp-key/<fingerprint>` und einer fortlaufenden Revision.
  Text- und Dateioperationen laufen über dasselbe Repository.
- Plattform-Factories `createAndroidDatabase` und `createDesktopDatabase`, die
  das Schema beim ersten Start anlegen und die Datei im app-privaten
  Datenverzeichnis ablegen. Den Vault-Pfad liefert
  `core:platform.appDataDirectory` (Android `noBackupFilesDir/notizen`,
  Desktop `%LOCALAPPDATA%\notiZen` bzw. `$XDG_DATA_HOME/notiZen`); die
  Android-Datenbank liegt im sandboxed `databases`-Verzeichnis der App.
- `NotesRepositoryFactory` und `PgpKeyRepositoryFactory` binden ein
  Datenbank-Handle an eine entsperrte `VaultSession`; `SettingsRepository`
  liest und schreibt nicht-sensible Einstellungen (Theme), auch bevor der
  Vault entsperrt ist.

## OpenPGP

Die API liegt in `core:crypto/commonMain`, die Bouncy-Castle-Implementierung in
`jvmMain`, die von Android und Desktop gemeinsam genutzt wird:

- `PgpEngine`: Schlüsselerzeugung, Parsen, Text- und Byte-Operationen,
  Signaturen.
- RSA 2048/4096/8192/16384 als einzelner Primary-Key für Signieren und
  Verschlüsseln; 8192/16384 sind Expertenoptionen.
- ECDSA P-256/P-384/P-521 mit automatischem ECDH-Encryption-Subkey.
- Textsignaturen sind abgetrennte, armierte `BINARY_DOCUMENT`-Signaturen mit
  SHA-256.
- Dateiverschlüsselung nutzt ein binäres OpenPGP-Literal-Datenpaket mit
  Dateinamen. Der Name wird auf den Basisnamen reduziert, Steuerzeichen werden
  entfernt und auf 255 UTF-8-Bytes begrenzt.
- Entschlüsselte Nutzlast wird größenbegrenzt gelesen (Text 2 MiB, Binärdaten
  256 MiB), um Dekompressionsbomben zu verhindern.
- Trust-Stufen sind lokale DB-Metadaten, bleiben bei erneutem Import erhalten
  und werden auf Verifikationsergebnisse angewendet.
- **Provider-Isolation:** Android liefert unter dem Namen `BC` einen
  eingeschränkten Plattform-Provider. Die gebündelte Bouncy-Castle-
  Implementierung wird deshalb idempotent als eigener JCA-Provider `NotiZenBC`
  registriert (Delegations-Provider, da `BouncyCastleProvider` `final` ist), um
  Kollisionen bei EC-Schlüsselerzeugung, Digests und Signaturen zu vermeiden.

## Dateien und Archive

`core:archive` arbeitet auf `ByteArray`:

- ZIP, 7z, TAR, TAR.GZ, TAR.BZ2, TAR.XZ, TAR.LZMA, TAR.7Z sowie einzelne
  GZ-, BZ2-, XZ- und LZMA-Streams.
- ZIP-Erstellung für Ordner und Mehrfachauswahlen.
- Grenzen: 10.000 Einträge, 256 MiB gesamt, 64 MiB pro Eintrag.
- Pfadnormalisierung weist absolute Pfade, Laufwerksbuchstaben, `..`-Segmente
  und NUL-Zeichen ab; symbolische Links werden übersprungen und gezählt.
- Verschlüsselte Archive werden abgelehnt.
- `tar.7z` wird aus dem 7z-Container entpackt und anschließend als TAR gelesen.

`DocumentAccess` ist in `composeApp/commonMain` definiert und wird von den
Plattformmodulen implementiert:

- Desktop: `FileDialog` für Dateien, `JFileChooser` für Ordner, eindeutige
  Zielordner, Überschreibbestätigung.
- Android: Storage Access Framework mit `OpenDocument`,
  `OpenMultipleDocuments`, `OpenDocumentTree` und `CreateDocument`;
  `DocumentFile` für verschachtelte Ordner. Keine breite
  Speicherberechtigung.
- Beide Implementierungen erzwingen 2.000 Dateien, 64 MiB pro Datei und
  256 MiB gesamt, normalisieren relative Pfade und verweigern Pfad-Escape.

## Exporte

`core:export` trennt die Dokumenterzeugung von der Plattform:

- `NoteExporter`/`DefaultNoteExporter` in `commonMain`/`jvmMain` erzeugen TXT,
  DOCX, DOCM und ODT.
- PDF ist über `PlatformPdfWriter` als `expect`/`actual` umgesetzt:
  PDFBox auf Desktop, `android.graphics.pdf.PdfDocument` auf Android.
- TXT enthält das unveränderte Markdown mit Titelzeile.
- PDF, DOCX, DOCM und ODT erhalten eine konservative Markdown-zu-Text-
  Konvertierung: Überschriften, Listenpunkte, Zitate und Codeblöcke bleiben
  lesbar; Inline-Marker und Link-Ziele werden aufgelöst.
- DOCX/DOCM sind minimale OOXML-ZIPs ohne `styles.xml`; der Titel ist ein
  fetter 18-pt-Run. DOCM deklariert den makrofähigen Content-Type, enthält
  aber kein `vbaProject.bin`.
- ODT schreibt `mimetype` als ersten, unkomprimierten Eintrag, danach Manifest,
  Content, Styles und Metadaten.
- PDFBox nutzt Helvetica mit WinAnsi-Bereinigung; Android nutzt Sans-Serif.

## UI-Anbindung

Die Plattform-Einstiege (`androidApp`, `desktopApp`) erzeugen den
`FileVaultService`, das Datenbank-Handle, die Repository-Factories, das
`SettingsRepository`, den `ArchiveService`, den `NoteExporter` und die
`DocumentAccess`-Implementierung und reichen sie an `App` weiter. Der
`VaultController` hält den Zustand `Setup`, `Locked` oder `Unlocked`, führt
PBKDF2 auf `Dispatchers.Default` aus und schließt die Session beim Sperren.

Nach dem Entsperren erzeugt `MainShell` vier Controller:

- `NotesController`: Schreibvorgänge werden über einen `Mutex` serialisiert,
  Autosave debounced 600 ms, Revision-Konflikte werden neu aufgesetzt. Export
  nutzt die aktuelle Editorfassung und den Plattform-Zieldialog.
- `KeysController`: Schlüsselerzeugung, Import/Export, Trust und Löschen.
- `CryptoTextController`: vier Text-Tabs mit Passphrase-Dialogen.
- `FilesController`: Datei-/Ordnerauswahl, ZIP+OpenPGP, Entschlüsselung,
  Archiv-Liste und sicheres Entpacken. Kryptographie und Archivparsing laufen
  auf `Dispatchers.Default`.

Das Theme geht über `SettingsRepository` in die `settings`-Tabelle.

## Plattformen

- Android: minSdk 26, targetSdk 36, keine `INTERNET`-Berechtigung,
  `allowBackup=false`, SAF statt Speicherberechtigungen.
- Windows: 10/11 x64, MSI/EXE über `jpackage`.
- Linux: x86_64, glibc ≥ 2.31, DEB/RPM über `jpackage`.
- ARM64 folgt später.

Die eigenständigen Linux-Artefakte werden mit `scripts/package-linux.sh` aus
dem Gradle-Distributable gebaut und unter `dist/linux` abgelegt: `.tar.gz`,
selbstextrahierendes `.run`, `.deb` und optional `.AppImage`, jeweils mit
`SHA256SUMS`. Das Skript arbeitet ohne Root-Rechte; das `.deb` entsteht direkt
als `ar`-Archiv mit `control.tar.xz` und `data.tar.xz`. Die AppImage wird nur
gebaut, wenn `appimagetool` verfügbar ist. Sie enthält Desktop-Datei und
AppStream-Metadaten; die strenge AppStream-Validierung von `appimagetool` wird
übersprungen, weil keine öffentliche Homepage-URL existiert. RPM bleibt an
`rpmbuild` gebunden und wird auf einem RPM-fähigen Host gebaut. Der manuelle
GitHub-Actions-Workflow `Release packages` baut RPM auf Ubuntu sowie MSI/EXE
auf einem Windows-Runner und stellt die Pakete als Artefakte bereit.

## Aktueller Stand

Vault-Kern, verschlüsselte SQLDelight-Datenschicht, Onboarding, App-Lock,
Notizen mit Autosave, Markdown-Vorschau, Suche, Pinning, Löschbestätigung,
Theme-Persistenz, OpenPGP-Schlüssel und Text-/Dateioperationen,
Archivverarbeitung sowie TXT/PDF/DOCX/DOCM/ODT-Exporte sind implementiert und
getestet.

Die Android-Release-APK ist mit dem lokalen Release-Schlüssel signiert
(Paket-ID `de.notizen.app`, MIT-Lizenz). Die Linux-Artefakte unter
`dist/linux` sind gebaut und lokal geprüft. Offen sind Windows-MSI/EXE, RPM,
die Prüfung der Installer auf den jeweiligen Zielsystemen und Tests auf echter
Android-Hardware. OS-Keystore, optionaler App-Lock und Passwortwechsel sind
implementiert.
