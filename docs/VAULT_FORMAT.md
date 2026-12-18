# Vault-Dateiformat v1

## Zweck

`core:crypto` speichert den zufälligen Vault-Schlüssel passwortgeschützt in
einer kleinen, versionierten Datei. Notizinhalte werden nicht in dieser Datei
abgelegt; sie werden mit einem aus dem Vault-Schlüssel abgeleiteten
Notizschlüssel verschlüsselt.

Die Datei heißt `vault.bin` und liegt im app-privaten Vault-Verzeichnis.

## Dateiaufbau

Alle Ganzzahlen sind Big-Endian. Die Datei ist in Version 1 exakt 124 Bytes
groß.

| Offset | Länge | Feld |
|---:|---:|---|
| 0 | 8 | Magic `NZVAULT\0` |
| 8 | 4 | Formatversion (`1`) |
| 12 | 4 | KDF-ID (`1` = PBKDF2-HMAC-SHA256) |
| 16 | 4 | PBKDF2-Iterationen (310.000 bis 2.000.000) |
| 20 | 32 | Zufälliges KDF-Salt |
| 52 | 8 | Erstellungszeitpunkt in Millisekunden seit Epoch |
| 60 | 12 | AES-GCM-Nonce für den gewrappten Vault-Schlüssel |
| 72 | 4 | Länge des gewrappten Schlüssels (`48`) |
| 76 | 48 | Gewrappter Vault-Schlüssel (32 Byte + 16 Byte GCM-Tag) |

Die Bytes 0 bis 59 (Magic bis einschließlich Erstellungszeitpunkt) sind
Additional Authenticated Data (AAD) der Schlüssel-Wrapping-Operation.

## Schlüsselableitung

1. Ein Passwort wird als UTF-8 kodiert.
2. `KEK = PBKDF2-HMAC-SHA256(password, salt, iterations, 32 Byte)`.
3. Ein zufälliger 256-Bit-Vault-Schlüssel wird mit AES-256-GCM und dem KEK
   verschlüsselt. Die AAD bindet Formatversion, KDF-Parameter, Salt und
   Erstellungszeitpunkt an den gewrappten Schlüssel.
4. Aus dem Vault-Schlüssel werden per HKDF-SHA256 mit leerem Salt und
   eindeutigen Info-Labels getrennte Unterschlüssel abgeleitet:
   - `notizen/note-key/v1` für Notiz-Payloads,
   - `notizen/search-key/v1` für den späteren Suchindex.
5. Der Vault-Schlüssel und der KEK werden nach der Ableitung aus dem
   Speicher überschrieben. Eine geöffnete Sitzung hält nur die Unterschlüssel.

Ein Passwortwechsel würfelt Salt und Nonce neu, leitet einen neuen KEK ab und
ersetzt die Datei atomar. Der Vault-Schlüssel und damit alle vorhandenen
Notizinhalte bleiben unverändert.

## Notiz-Payloads

Jede Notizrevision wird separat verschlüsselt:

- AES-256-GCM mit dem Notizschlüssel,
- zufällige 12-Byte-Nonce pro Verschlüsselung,
- AAD: `notizen/note/v1`, Nullbyte, Notiz-ID (UTF-8), Revision (8 Byte,
  Big-Endian),
- Ciphertext inklusive 16-Byte-GCM-Tag.

Die Bindung an ID und Revision verhindert, dass ein Ciphertext unbemerkt einer
anderen Notiz oder Revision zugeordnet wird.

## Fehlerverhalten

- Strukturell ungültige Dateien: `InvalidVaultFormat`.
- Unbekannte Formatversion: `UnsupportedVaultVersion`.
- Fehlgeschlagene GCM-Authentifizierung beim Öffnen: `WrongPassword`.
  Kryptographisch lässt sich ein falsches Passwort nicht von einer
  manipulierten Datei unterscheiden.
- Fehlgeschlagene GCM-Authentifizierung einer Notiz: `IntegrityFailure`.
- Gesperrte Sitzung: `VaultLocked`.

## Grenzen

- Es gibt keine Passwortwiederherstellung. Ohne Passwort ist der Vault nicht
  zugänglich.
- Die Vault-Datei selbst ist nicht an einen OS-Keystore gebunden. Die
  optionale App-Lock-Speicherung des Vault-Passworts nutzt Android Keystore,
  Windows DPAPI bzw. Linux Secret Service (`secret-tool`). Ist keiner dieser
  Dienste verfügbar, bleibt der App-Lock aktiv und verlangt das Passwort bei
  jedem Start.
- Speicher lässt sich in einer verwalteten Laufzeit nicht garantiert
  vollständig löschen. Die Implementierung überschreibt Schlüsselarrays, kann
  aber Kopien in Laufzeitinterna nicht ausschließen.
- Ein kompromittiertes Betriebssystem oder ein Root-Angreifer kann den
  entsperrten Prozess auslesen. Der Vault schützt ruhende Daten, nicht den
  laufenden Prozess.
- Die Datei wird mit POSIX-Rechten `0600` und das Verzeichnis mit `0700`
  angelegt, sofern die Plattform POSIX-Modi unterstützt. Auf Android ist das
  Verzeichnis zusätzlich durch die App-Sandbox geschützt.

## Tests

`./gradlew :core:crypto:desktopTest` prüft unter anderem:

- PBKDF2 gegen einen bekannten SHA-256-Testvektor,
- HKDF gegen RFC 5869,
- AES-GCM-Roundtrip und Tamper-Erkennung,
- Vault-Erstellung, Öffnen, falsches Passwort und Passwortwechsel,
- manipulierte Header, abgeschnittene Dateien und unbekannte Versionen,
- AAD-Bindung von Notiz-ID und Revision,
- eindeutige Nonces,
- private Dateirechte auf POSIX-Systemen.
