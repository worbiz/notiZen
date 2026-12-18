# notiZen

Lokale Notizen, OpenPGP und sichere Dateiverarbeitung für Android, Windows und Linux.

> **Status: Funktionale lokale App (0.1.0).** Vault, App-Lock, Notizen,
> Markdown-Vorschau, OpenPGP-Schlüssel und Textkryptographie, Datei- und
> Ordner-Verschlüsselung, sicheres Entpacken von Archiven sowie Notiz-Exporte
> sind implementiert und getestet. Die Android-Release-APK ist signiert, die
> Linux-Artefakte (tar.gz, .run, .deb und AppImage) sind gebaut und geprüft.
> Die App gibt sich weiterhin nicht als fertiges Sicherheitsprodukt aus;
> Windows-MSI/EXE, RPM, die Installer-Prüfung auf den Zielsystemen und Tests
> auf echter Android-Hardware stehen aus.

## Handbuch

Eine ausführliche Bedienungsanleitung für alle Funktionen steht in
[`HANDBUCH.md`](HANDBUCH.md).

## Prinzipien

- **Lokal-first:** Notizen, Schlüssel, Dateien und Metadaten bleiben im
  app-privaten Vault bzw. verlassen ihn nur nach ausdrücklicher Nutzerauswahl.
- **Kein Konto:** keine Registrierung, keine E-Mail, keine Cloud-Synchronisation.
- **Keine Telemetrie:** keine Analyse-SDKs und keine Android-`INTERNET`-Berechtigung.
- **Kein Trash:** Löschen erfordert eine Bestätigung und ist endgültig.
- **Keine Wiederherstellung:** Das App-Lock-Passwort kann nicht zurückgesetzt werden.
- **Echte Kryptographie:** Bouncy Castle, AES-256-GCM, PBKDF2-HMAC-SHA256,
  OpenPGP. Keine Platzhalteralgorithmen.

## Voraussetzungen

- JDK 17
- Android SDK mit Plattform 36 und Build-Tools 36
- Windows 10/11 x64 oder Linux x86_64 (glibc ≥ 2.31) für den Desktop-Build
- Netzwerkzugriff beim ersten Build zum Laden der Gradle-Abhängigkeiten

Der Gradle Wrapper ist enthalten. `local.properties` verweist lokal auf das
Android SDK und wird nicht eingecheckt.

## Bauen

```bash
# Android Debug-APK
./gradlew :androidApp:assembleDebug

# Desktop-Anwendung starten
./gradlew :desktopApp:run

# Selbstenthaltenes Desktop-App-Image (ohne Paketwerkzeuge)
./gradlew :desktopApp:createDistributable

# Linux-Artefakte bauen: tar.gz, selbstextrahierendes .run und .deb
# Optional zusätzlich ein AppImage, wenn appimagetool verfügbar ist.
./scripts/package-linux.sh

# AppImage mit einem lokal entpackten appimagetool bauen
APPIMAGETOOL=/pfad/zu/appimagetool ./scripts/package-linux.sh

# Linux-Paket für das aktuelle Betriebssystem über Gradle
# Benötigt dpkg-deb + fakeroot (DEB) bzw. rpmbuild (RPM).
./gradlew :desktopApp:packageDistributionForCurrentOS

# Alle Checks und Tests
./gradlew check

# Vault- und OpenPGP-Tests
./gradlew :core:crypto:desktopTest

# Datenbank-, Schlüssel- und Repository-Tests
./gradlew :core:data:desktopTest

# Archiv-Tests (ZIP, 7z, TAR und Kompressionsvarianten)
./gradlew :core:archive:desktopTest

# Export-Tests (TXT, PDF, DOCX, DOCM, ODT)
./gradlew :core:export:desktopTest

# UI-End-to-End-Tests (Vault, Notizen, OpenPGP, Dateien, Exporte)
./gradlew :composeApp:desktopTest
```

Die Debug-APK liegt anschließend unter
`androidApp/build/outputs/apk/debug/androidApp-debug.apk`. Das selbstenthaltene
Desktop-App-Image liegt unter
`desktopApp/build/compose/binaries/main/app/notiZen/`.

`scripts/package-linux.sh` erzeugt aus diesem Image mit einem Befehl
`notizen-0.1.0-linux.tar.gz`, `notizen-0.1.0-linux.run`,
`notizen_0.1.0_amd64.deb` und optional `notizen-0.1.0-x86_64.AppImage`
einschließlich `SHA256SUMS` unter `dist/linux`. Das Skript benötigt weder
Root-Rechte noch `dpkg-deb` oder `fakeroot`; das `.deb` wird direkt als
`ar`-Archiv mit `control.tar.xz` und `data.tar.xz` gebaut. Für das AppImage
wird `appimagetool` benötigt. Ohne `appimagetool` entstehen die übrigen drei
Artefakte trotzdem.

Windows-MSI/EXE und Linux-RPM werden auf dem jeweiligen Zielsystem gebaut;
für RPM wird `rpmbuild` benötigt. Der manuelle Workflow **Release packages**
baut Windows-MSI/EXE auf einem Windows-Runner und RPM auf Ubuntu und lädt die
Artefakte als `notizen-windows` bzw. `notizen-linux` hoch. Die Installer werden
vor einer Veröffentlichung zusätzlich auf den Zielsystemen getestet.

### Android-Release-Signierung

Release-Builds verwenden `androidApp/keystore.properties` und
`androidApp/release.keystore`. Beide Dateien bleiben lokal, sind von Git
ausgeschlossen und sollten nur für den eigenen Benutzer lesbar sein (`0600`).
Das Keystore-Passwort gehört in eine sichere, getrennte Sicherung: Ohne den
Schlüssel sind keine Updates unter derselben Paket-ID möglich. Fehlt die
Konfiguration, baut Gradle eine unsignierte Release-APK; die CI lädt deshalb
nur die Debug-APK hoch. Die Signatur der lokalen Release-APK lässt sich mit
`apksigner verify --print-certs` prüfen.

## Vault-Kern

`core:crypto` enthält den Vault-Kern:

- PBKDF2-HMAC-SHA256 mit 600.000 Standard-Iterationen (Minimum 310.000),
- AES-256-GCM zum Verpacken eines zufälligen 256-Bit-Vault-Schlüssels,
- HKDF-SHA256 zur Trennung von Notiz- und Suchschlüssel,
- ein versioniertes, exakt 124 Bytes großes Vault-Dateiformat,
- AES-256-GCM für Notiz-Payloads mit Bindung an Notiz-ID und Revision,
- atomare Dateisetzung, `fsync` und POSIX-Rechte `0600`/`0700`, sofern
  verfügbar,
- Erstellen, Öffnen und Passwortwechsel des Vaults.

Das Dateiformat und die Sicherheitsgrenzen sind in
[`docs/VAULT_FORMAT.md`](docs/VAULT_FORMAT.md) dokumentiert.

## OpenPGP

`core:crypto` und `core:data` bilden die OpenPGP-Schicht:

- Schlüsselerzeugung mit RSA 2048/4096/8192/16384 und ECDSA P-256/P-384/P-521.
  8192 und 16384 Bit sind als Expertenoptionen gekennzeichnet. Jeder
  ECDSA-Schlüssel erhält automatisch einen ECDH-Verschlüsselungssubkey.
- Öffentliche Schlüssel liegen als ASCII-Armor in SQLite. Private Schlüssel
  werden über den Vault-Schlüssel mit AES-256-GCM verschlüsselt; die
  Passphrase schützt zusätzlich das OpenPGP-Schlüsselmaterial.
- Text verschlüsseln, entschlüsseln, signieren und verifizieren. Signaturen
  sind abgetrennte, armierte `BINARY_DOCUMENT`-Signaturen mit SHA-256.
- Dateien und Ordner verschlüsseln und entschlüsseln. Der ursprüngliche
  Dateiname wird im OpenPGP-Literal-Datenpaket transportiert; Pfadanteile und
  Steuerzeichen werden entfernt.
- Trust-Stufen sind lokale Metadaten, bleiben bei erneutem Import erhalten und
  werden auf Verifikationsergebnisse angewendet.
- **Android-Provider-Isolation:** Die gebündelte Bouncy-Castle-Implementierung
  wird unter dem eigenen JCA-Provider-Namen `NotiZenBC` registriert. Android
  stellt unter dem Namen `BC` einen eingeschränkten Plattform-Provider bereit
  (je nach API ohne EC-Schlüsselerzeugung, SHA-Digests oder Signaturen); die
  Isolation verhindert diese Kollision und macht RSA-/ECDSA-Operationen
  reproduzierbar.
- Limits: 64 MiB pro Datei, 256 MiB gesamt. Entschlüsselte Nutzlast wird
  größenbegrenzt gelesen, um Dekompressionsbomben zu verhindern.

## Dateien und Archive

`core:archive` verarbeitet Archive vollständig im Speicher:

- Lesen und sicheres Entpacken von ZIP, 7z, TAR, TAR.GZ, TAR.BZ2, TAR.XZ,
  TAR.LZMA, TAR.7Z sowie einzelnen GZ-, BZ2-, XZ- und LZMA-Streams.
- ZIP-Erstellung für Ordner und Mehrfachauswahlen vor der Verschlüsselung.
- Abweisung absoluter Pfade, von Laufwerksbuchstaben, `..`-Segmenten und
  symbolischen Links.
- Grenzen: 10.000 Einträge, 256 MiB gesamt, 64 MiB pro Eintrag. Verschlüsselte
  Archive werden abgelehnt.
- `tar.7z` wird zuerst aus dem 7z-Container entpackt und anschließend als TAR
  gelesen.

Der Dateizugriff liegt hinter `DocumentAccess`:

- Desktop: native AWT-Dateidialoge und Swing-Ordnerauswahl, Schreiben in
  eindeutig benannte Zielordner.
- Android: Storage Access Framework ohne breite Speicherberechtigung; Lesen
  und Schreiben über `ContentResolver` und `DocumentFile`.
- Kein Plattformpfad wird ungeprüft übernommen; Ausgabepfade werden normalisiert
  und müssen innerhalb des gewählten Zielordners bleiben.

## Notiz-Exporte

`core:export` erzeugt:

- **TXT:** Markdown unverändert, mit Titelzeile.
- **PDF:** PDFBox auf Desktop, Android-`PdfDocument` auf Android. Markdown wird
  in lesbaren Text überführt; nicht darstellbare Zeichen werden ersetzt.
- **DOCX/DOCM:** minimales OOXML ohne `styles.xml`. DOCM ist makrofähig
  deklariert, enthält aber bewusst kein `vbaProject.bin`.
- **ODT:** OpenDocument-Text mit `mimetype` als erstem, unkomprimiertem
  Archiveintrag sowie Manifest, Content, Styles und Metadaten.

Alle Exporte werden erst nach Auswahl eines Zielorts geschrieben.

## Datenbank-Schicht

`core:data` verbindet den Vault mit SQLDelight:

- `NotesRepository` bzw. `EncryptedNotesRepository` verschlüsselt jede
  Notiz-Revision als AES-256-GCM-Payload, gebunden an Notiz-ID und Revision.
- Schreibkonflikte werden über Revisionen erkannt: veraltete Updates oder
  Löschvorgänge liefern `AppError.Conflict` mit der aktuellen Revision.
- `NotePayloadCodec` kodiert Titel, Markdown, Pinning und Zeitstempel in einem
  versionierten Binärformat (Gesamtlimit 2 MiB, Titel maximal 4 KiB).
- `PgpKeyRepository` speichert öffentliche Armor im Klartext und private Armor
  verschlüsselt über `VaultSession`; Trust und Nutzungszeitpunkte bleiben lokal.
- `createAndroidDatabase` und `createDesktopDatabase` öffnen die SQLite-Datei,
  legen das Schema beim ersten Start an und setzen auf Desktop POSIX-Rechte
  `0600` für die Datei und `0700` für das Verzeichnis, sofern verfügbar.
- `core:platform` liefert den app-privaten Vault-Pfad: auf Android
  `noBackupFilesDir/notizen`, auf Desktop `%LOCALAPPDATA%\notiZen` bzw.
  `$XDG_DATA_HOME/notiZen`. Die Android-SQLite-Datei liegt im separat
  sandboxed `databases`-Verzeichnis der App.
- `NotesRepositoryFactory` verbindet einen entsperrten `VaultSession` mit dem
  Datenbank-Handle; `SettingsRepository` speichert nicht-sensible Einstellungen
  wie das Theme.

## App-Oberfläche

`composeApp` verbindet Vault, Datenbank, Kryptographie und UI:

- **Onboarding:** Beim ersten Start wird der Vault mit App-Lock-Passwort und
  Wiederholung angelegt. PBKDF2 läuft auf einem Hintergrund-Dispatcher.
- **App-Lock:** Nach dem Start und nach jedem Sperren entsperrt das Passwort
  den Vault. Es gibt keine Wiederherstellung.
- **Notizen:** Liste mit Suche über Titel und Inhalt, Erstellen, Pinning,
  Markdown-Vorschau, Export und endgültiges Löschen mit Bestätigungsdialog.
- **Editor:** Autosave nach 600 ms, Konflikte werden über Revisionen erkannt
  und lokal neu aufgesetzt; die Oberfläche zeigt den Speicherstatus.
- **Schlüssel:** Erzeugen, Importieren, Exportieren, Trust setzen und Löschen.
- **Krypto:** Vier Text-Tabs für Verschlüsseln, Entschlüsseln, Signieren und
  Verifizieren.
- **Dateien:** Datei-/Ordnerauswahl, Empfängerauswahl, ZIP+OpenPGP,
  Datei-Entschlüsselung mit Passphrase sowie Archiv-Liste und sicheres
  Entpacken.
- **Theme:** System, Hell oder Dunkel; die Auswahl wird in der app-privaten
  SQLite-Datenbank gespeichert und übersteht Neustarts.

Desktop-UI-Tests führen die Abläufe mit echten Repositories und einem
In-Memory-Dateizugriff aus; native Dialoge werden dabei nicht geöffnet.

## Module

| Modul | Aufgabe |
|---|---|
| `composeApp` | Gemeinsame Compose-Multiplatform-Oberfläche und `DocumentAccess`-Schnittstelle |
| `androidApp` | Android-Einstieg, SAF-Dateizugriff und APK-Konfiguration |
| `desktopApp` | Desktop-Einstieg, native Dateidialoge und Distributionen |
| `core:model` | Domänenmodelle, Fehler und Vault-Zustände |
| `core:common` | Gemeinsame Konstanten und Hilfsbausteine |
| `core:data` | SQLDelight-Schema, Notiz- und Schlüssel-Repositories |
| `core:crypto` | Vault-Kern (PBKDF2, AES-GCM, HKDF) und OpenPGP |
| `core:archive` | Sicheres Ver- und Entpacken von Archiven |
| `core:export` | TXT-, PDF-, DOCX-, DOCM- und ODT-Export |
| `core:platform` | Plattforminformationen und app-private Pfade |

## Sicherheitsstatus

- Vault, Notizen, App-Lock, OpenPGP (Schlüssel, Text und Dateien), Archive und
  Exporte sind implementiert und durch automatisierte Tests abgedeckt. Die
  genauen Testzahlen stehen in den Build-Reports.
- Die Android-App besitzt bewusst keine `INTERNET`-Berechtigung.
- `allowBackup` ist deaktiviert, damit App-Daten nicht in Android-Backups landen.
- Notizinhalte und private Schlüssel werden auf Repository-Ebene verschlüsselt
  gespeichert; die SQLite-Datei enthält nur Ciphertext und technische Metadaten.
- Das Theme liegt als nicht-sensibler Wert unverschlüsselt in derselben
  app-privaten Datenbank.
- Entpackte Dateien und Exporte verlassen den Vault nur nach ausdrücklicher
  Nutzerbestätigung über den Systemdialog.
- Archive werden größenbegrenzt und ohne Pfad-Escape entpackt; verschlüsselte
  Archive und Links werden abgewiesen.
- Offene Restrisiken: DOCM-Kompatibilität in Microsoft Word, PDF-Layouttreue,
  Android-SAF-Verhalten auf exotischen Providern, RSA-16384-Speicherbedarf und
  die Prüfung der Installer auf den jeweiligen Zielsystemen.
- App-Lock ist jetzt optional: wenn deaktiviert, wird das Vault-Passwort im
  OS-Speicher abgelegt (Android Keystore, Linux Secret Service, Windows DPAPI)
  und die App startet ohne Passwortabfrage. Ohne verfügbaren OS-Speicher bleibt
  der App-Lock aktiv.

## Nächste Schritte

1. Windows-MSI/EXE und Linux-RPM auf den jeweiligen Zielsystemen bauen,
   signieren und installieren; die bestehenden Linux-Artefakte dort ebenfalls
   als Installations-Smoke-Test prüfen.
2. Release-APK auf einem echten Android-Gerät testen: alle ECDSA-Kurven,
   RSA 2048/4096 sowie optional RSA 8192/16384, Neustart/Entsperren und
   Signieren/Verschlüsseln.
3. DOCM-Kompatibilität in Microsoft Word sowie SAF- und PDF-Verhalten auf
   echten Geräten prüfen.
4. Android- und Desktop-UI-Tests um native Dateidialoge und große Archive
   erweitern.

## Lizenz

MIT License. Siehe [`LICENSE`](LICENSE).
