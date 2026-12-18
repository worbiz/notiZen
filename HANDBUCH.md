# notiZen – Das Handbuch

**Für notiZen 0.1.0 · Stand: 18. November 2026**

Dieses Handbuch erklärt jede Funktion von notiZen – so einfach, dass du es auch ohne Vorwissen verstehst. Es gilt für Android, Windows und Linux. Wenn sich die Geräte unterscheiden, steht das dabei.

> **So liest du dieses Handbuch:** „Wählen“ bedeutet: mit dem Finger tippen (Handy oder Tablet) oder mit der Maus klicken (Computer). Namen von Knöpfen und Feldern stehen **fett** und sehen genauso aus wie in der App.

## Inhalt

1. [Was ist notiZen?](#1-was-ist-notizen)
2. [Die wichtigsten Wörter](#2-die-wichtigsten-wörter)
3. [Der erste Start: Vault einrichten](#3-der-erste-start-vault-einrichten)
4. [Vault öffnen und sperren](#4-vault-öffnen-und-sperren)
5. [Die Oberfläche und die fünf Bereiche](#5-die-oberfläche-und-die-fünf-bereiche)
6. [Notizen](#6-notizen)
7. [Schlüssel](#7-schlüssel)
8. [Krypto: Texte verschlüsseln, entschlüsseln, signieren und prüfen](#8-krypto-texte-verschlüsseln-entschlüsseln-signieren-und-prüfen)
9. [Dateien verschlüsseln und entschlüsseln](#9-dateien-verschlüsseln-und-entschlüsseln)
10. [Archive ansehen und sicher entpacken](#10-archive-ansehen-und-sicher-entpacken)
11. [Einstellungen](#11-einstellungen)
12. [Sicherheit: Was die App schützt – und was nicht](#12-sicherheit-was-die-app-schützt--und-was-nicht)
13. [Wenn etwas nicht klappt](#13-wenn-etwas-nicht-klappt)
14. [Kleine Übungen](#14-kleine-übungen)
15. [Technische Kurzinfo und Grenzen](#15-technische-kurzinfo-und-grenzen)
16. [Häufige Fragen](#16-häufige-fragen)

---

## 1. Was ist notiZen?

notiZen ist eine App für Notizen und geheime Sachen. Sie speichert deine Notizen und deine Schlüssel in einem **Vault**. Das ist ein verschlüsselter Bereich auf deinem Gerät.

Stell dir einen Tresor vor. Der Tresor steht in deinem Zimmer. Nur du hast den Schlüssel. Niemand kann einfach hineinschauen – auch nicht über das Internet, denn notiZen schickt deine Daten nicht an einen Server.

### Das kann notiZen

- **Notizen** schreiben, durchsuchen, anpinnen und als Markdown-Vorschau ansehen.
- Notizen als **TXT, PDF, DOCX, DOCM oder ODT** exportieren.
- **OpenPGP-Schlüssel** erzeugen, importieren, exportieren und als vertrauenswürdig markieren.
- **Texte verschlüsseln, entschlüsseln, signieren und prüfen**.
- **Dateien und ganze Ordner** verschlüsseln und wieder entschlüsseln.
- **Archive** wie ZIP oder TAR ansehen und sicher entpacken.
- Das Aussehen ändern: **System, Hell oder Dunkel**.
- Den Vault mit einem **Passwort** schützen und den **App-Lock** ein- oder ausschalten.

### Das kann notiZen nicht

- **Kein Konto:** Du musst dich nirgendwo anmelden.
- **Keine Cloud:** Es gibt keine Synchronisierung zwischen Handy und Computer.
- **Keine Telemetrie:** Die App sammelt keine Nutzungsdaten. Auf Android hat sie nicht einmal die Internet-Berechtigung.
- **Kein Papierkorb:** Wenn du etwas löschst, ist es in der App endgültig weg.
- **Keine Passwort-Wiederherstellung:** Wenn du dein Vault-Passwort vergisst, kommt niemand mehr an die Daten.
- **Keine eingebaute Sicherung:** Du musst wichtige Notizen und Schlüssel selbst exportieren, wenn du eine Kopie brauchst.
- **Kein Dateispeicher:** Die App bewahrt deine Dateien nicht im Vault auf. Sie verschlüsselt oder entschlüsselt sie nur und speichert das Ergebnis dort, wo du es auswählst.

> **Merke:** notiZen ist wie ein Tresor in deinem Zimmer. Es beschützt die Sachen, die drinnen liegen. Aber wenn du eine Kopie nach draußen legst, ist diese Kopie nicht mehr durch den Tresor geschützt.

---

## 2. Die wichtigsten Wörter

| Wort | Einfach erklärt |
|---|---|
| **Vault** | Der verschlüsselte „Tresor“ der App. Darin liegen deine Notizen und Schlüssel. |
| **Passwort** | Der Schlüssel zum Vault. Die App nennt es an verschiedenen Stellen **App-Lock-Passwort** oder **Vault-Passwort**. Es ist immer dasselbe Passwort. |
| **Passphrase** | Ein zusätzliches Passwort für einen privaten Schlüssel. Sie ist **nicht** dasselbe wie das Vault-Passwort. |
| **Schlüsselpaar** | Zwei Teile, die zusammengehören: ein öffentlicher und ein privater Schlüssel. |
| **Öffentlicher Schlüssel** | Wie ein offenes Vorhängeschloss. Du darfst ihn weitergeben. Andere verschlüsseln damit Nachrichten an dich oder prüfen deine Signaturen. |
| **Privater Schlüssel** | Wie der passende Schlüssel zum Schloss. Nur du hast ihn. Er entschlüsselt Nachrichten und erzeugt Signaturen. |
| **Fingerabdruck** | Eine lange, eindeutige Kennung eines Schlüssels. Sie ist wie ein Personalausweis für den Schlüssel. |
| **Verschlüsseln** | Eine Nachricht in eine Geheimsprache verwandeln. Nur der richtige Schlüssel kann sie wieder lesbar machen. |
| **Entschlüsseln** | Die Geheimsprache wieder in normalen Text zurückverwandeln. |
| **Signieren** | Eine Art Siegel unter einen Text setzen. Andere können prüfen, ob das Siegel echt ist. |
| **Prüfen** | Nachsehen, ob ein Siegel echt ist und ob der Text unverändert ist. |
| **OpenPGP** | Ein weit verbreiteter Standard für Verschlüsselung und Signaturen. |
| **Armor** | Ein Schlüssel oder eine Nachricht als Textblock, der mit `-----BEGIN PGP ...` beginnt. So kann man ihn per E-Mail oder Chat verschicken. |
| **Markdown** | Eine einfache Art, Text zu formatieren – zum Beispiel mit `**fett**` oder `# Überschrift`. |
| **Archiv** | Eine Datei, in der mehrere Dateien und Ordner stecken, zum Beispiel eine ZIP-Datei. |
| **App-Lock** | Die Einstellung, ob die App beim Start nach dem Passwort fragt oder es sicher im Betriebssystem speichert. |
| **OS-Speicher** | Der sichere Speicher des Betriebssystems. Dort kann die App das Vault-Passwort ablegen, wenn der App-Lock ausgeschaltet ist. |
| **Export** | Eine Kopie einer Notiz aus dem Vault, zum Beispiel als PDF. Notiz-Exporte sind **nicht** verschlüsselt. |

> **Wichtig:** Die App benutzt drei Namen für dasselbe Passwort: **App-Lock-Passwort**, **Vault-Passwort** und einfach **Passwort**. Es gibt nur ein Vault-Passwort. Die **Passphrase** eines Schlüssels ist etwas anderes.

---

## 3. Der erste Start: Vault einrichten

Wenn du notiZen zum ersten Mal öffnest, gibt es noch keinen Vault. Die App zeigt dann den Einrichtungsbildschirm.

### So richtest du den Vault ein

1. Öffne notiZen.
2. Auf dem Bildschirm steht **notiZen** und darunter **Dein lokaler, verschlüsselter Vault.**
3. Der Kasten heißt **Vault einrichten**.
4. Gib im Feld **App-Lock-Passwort** dein Passwort ein.
5. Gib dasselbe Passwort noch einmal im Feld **Passwort wiederholen** ein.
6. Setze ein Häkchen bei **Mir ist bewusst, dass es keine Wiederherstellung des Passworts gibt.**
7. Wähle **Vault anlegen**.
8. Warte, bis **Vault wird angelegt…** verschwindet. Danach ist der Vault offen.

### Regeln für das Passwort

- Das Passwort muss **mindestens 8 Zeichen** lang sein.
- Beide Eingaben müssen gleich sein.
- Du musst das Häkchen für die Warnung setzen.
- Das Passwort verlässt dein Gerät nicht und wird nicht gespeichert – außer du schaltest später den App-Lock aus. Dann legt die App es verschlüsselt im OS-Speicher ab.

### Ein gutes Passwort finden

Ein Passwort wie `12345678` ist lang genug, aber sehr leicht zu raten. Besser ist etwas, das du dir merken kannst und das andere nicht kennen:

- Vier zusammenhanglose Wörter, zum Beispiel `KäseLaterneFahrradWolke`.
- Ein Satz, den nur du kennst.
- Eine lange Zeichenfolge aus einem Passwort-Manager.

> **Tipp:** Schreibe das Passwort auf einen Zettel und lege ihn an einen sicheren Ort – nicht neben das Gerät. Denn wenn du es vergisst, gibt es **keinen** „Passwort vergessen“-Knopf.

### Was nach dem Anlegen passiert

- Der Vault ist geöffnet.
- Du siehst die fünf Bereiche **Notizen**, **Dateien**, **Krypto**, **Schlüssel** und **Einstellungen**.
- Der App-Lock ist standardmäßig **an**. Beim nächsten Start fragt die App also wieder nach dem Passwort.
- Deine Notizen und Schlüssel werden verschlüsselt im Vault gespeichert.

---

## 4. Vault öffnen und sperren

### Den Vault öffnen

Wenn der Vault gesperrt ist, zeigt die App **Willkommen zurück.** und den Kasten **Vault entsperren**.

1. Gib dein Passwort im Feld **App-Lock-Passwort** ein.
2. Mit dem Augensymbol kannst du das Passwort kurz sichtbar machen. Es heißt **Passwort anzeigen** oder **Passwort verbergen**.
3. Wähle **Entsperren**.
4. Warte, bis **Wird entsperrt…** verschwindet.

Wenn das Passwort falsch ist, erscheint **Falsches Passwort. Bitte versuche es erneut.** Prüfe dann die Groß- und Kleinschreibung und deine Tastatur.

### Automatisch öffnen

Wenn der **App-Lock aus** ist und dein Gerät den OS-Speicher unterstützt, öffnet notiZen den Vault beim Start ohne Passwort. Das ist bequem, aber weniger sicher: Wer dein entsperrtes Gerät hat, kann dann auch notiZen öffnen.

### Den Vault sperren

Es gibt zwei Wege:

- **Oben rechts:** Das Schloss-Symbol in der oberen Leiste. Es heißt **Vault sperren** und funktioniert immer.
- **Einstellungen:** Im Bereich **App-Lock** gibt es den Knopf **Jetzt sperren**. Diesen Knopf siehst du nur, wenn der App-Lock eingeschaltet ist.

Beim Sperren speichert die App zuerst die aktuelle Notiz. Danach verschwinden alle Notizen und Schlüssel vom Bildschirm. Erst nach dem nächsten Entsperren sind sie wieder da.

> **Tipp:** Sperre den Vault, bevor du dein Gerät aus der Hand legst oder in die Tasche steckst. Das geht schnell mit dem Schloss oben rechts.

### Der Unterschied zwischen „sperren“ und „App-Lock“

- **Sperren** heißt: Der Vault ist gerade zu. Du musst das Passwort eingeben, um weiterzumachen.
- **App-Lock an** heißt: Nach jedem Neustart der App fragt sie nach dem Passwort.
- **App-Lock aus** heißt: Die App speichert das Passwort verschlüsselt im OS-Speicher und öffnet den Vault beim Start automatisch.

---

## 5. Die Oberfläche und die fünf Bereiche

### Die obere Leiste

Oben siehst du immer:

- den Namen **notiZen**,
- den Namen des aktuellen Bereichs, zum Beispiel **Notizen**,
- das Schloss-Symbol **Vault sperren**.

### Die Navigation

- Auf dem Handy und in einem schmalen Fenster sitzt die Navigation **unten**.
- Am Computer und in einem breiten Fenster sitzt sie **links** als schmale Leiste.

Die fünf Bereiche sind:

| Bereich | Wofür er da ist |
|---|---|
| **Notizen** | Notizen schreiben, suchen, anpinnen, ansehen, exportieren und löschen. |
| **Dateien** | Dateien und Ordner verschlüsseln, verschlüsselte Dateien wieder öffnen und Archive entpacken. |
| **Krypto** | Texte verschlüsseln, entschlüsseln, signieren und Signaturen prüfen. |
| **Schlüssel** | OpenPGP-Schlüssel erzeugen, importieren, exportieren, markieren und löschen. |
| **Einstellungen** | Design, App-Lock, Vault-Passwort, Datenschutz und Informationen. |

### Kurze Meldungen

Wenn etwas geklappt hat oder ein Fehler passiert ist, erscheint unten oft eine kurze Meldung. Beispiele:

- **Verschlüsselt gespeichert: …**
- **Exportiert: …**
- **Die Passphrase ist falsch.**
- **Bitte mindestens einen Empfänger wählen.**

Diese Meldung verschwindet nach kurzer Zeit von selbst.

### Schmaler und breiter Bildschirm

- **Schmal:** Du siehst zuerst die Notizenliste. Wenn du eine Notiz öffnest, wird der Editor groß. Mit dem Pfeil **Zurück zur Liste** kommst du zurück.
- **Breit:** Die Notizenliste steht links, der Editor rechts. Beide sind gleichzeitig sichtbar.

---

## 6. Notizen

Notizen sind der erste Bereich in der Navigation. Hier schreibst du deine Gedanken, Listen, Ideen oder Geheimnisse auf. Alles wird verschlüsselt im Vault gespeichert.

### 6.1 Eine neue Notiz erstellen

1. Wähle **Notizen**.
2. Wähle unten rechts **Neue Notiz**.
3. Oben im Editor steht das Feld **Ohne Titel**. Tippe dort einen Titel ein.
4. Darunter ist das große Textfeld **Schreibe in Markdown…**. Schreibe deinen Text.
5. Die Notiz speichert sich automatisch.

Wenn du noch keine Notiz hast, zeigt die App **Noch keine Notizen** und den Hinweis **Erstelle deine erste Notiz mit „Neue Notiz“.**

### 6.2 Automatisches Speichern

notiZen hat **keinen Speichern-Knopf**. Die App speichert selbst:

- Etwa **600 Millisekunden**, nachdem du aufgehört hast zu tippen.
- Wenn du zu einer anderen Notiz wechselst.
- Wenn du eine neue Notiz erstellst.
- Wenn du den Editor schließt.
- Wenn du den Vault sperrst.

Unten im Editor siehst du den Zustand:

- **Speichert…** – die App schreibt gerade.
- **Autosave aktiv** – alles ist gespeichert.
- Daneben steht die Anzahl der Zeichen, zum Beispiel **245 Zeichen**.

> **Tipp:** Warte kurz, bis **Autosave aktiv** da ist, bevor du die App schließt. So geht nichts verloren.

### 6.3 Notizen suchen

Über der Liste ist das Suchfeld **Titel und Inhalt durchsuchen**.

- Die Suche beginnt, sobald du tippst.
- Sie durchsucht **Titel und Text**.
- Groß- und Kleinschreibung ist egal.
- Mit dem **X** löschst du die Suche wieder.
- Wenn nichts passt, erscheint **Keine Treffer** mit dem Hinweis **Keine Notiz enthält „…“.**

### 6.4 Eine Notiz anpinnen

Mit dem Pin-Symbol oben im Editor kannst du eine Notiz anpinnen:

- Symbol **Notiz anpinnen** – die Notiz wird angepinnt.
- Symbol **Notiz lösen** – die Notiz wird wieder gelöst.

Angepinnte Notizen stehen **oben in der Liste** und tragen ein kleines Pin-Zeichen. Innerhalb der angepinnten und der normalen Notizen stehen die zuletzt geänderten Notizen zuerst. Bei gleicher Zeit sortiert die App nach dem Titel.

### 6.5 Die Markdown-Vorschau

Oben im Editor gibt es ein Augensymbol:

- **Markdown-Vorschau anzeigen** – du siehst den formatierten Text.
- **Editor anzeigen** – du bist wieder im Bearbeitungsmodus.

In der Vorschau kannst du Text markieren und kopieren. Die Vorschau führt **keine** Programme aus, lädt **keine** Bilder aus dem Internet und öffnet **keine** Links. Links werden nur farbig und unterstrichen dargestellt.

Wenn die Notiz leer ist, steht in der Vorschau **Nichts zu zeigen.**

### 6.6 Markdown: kleine Formatierhilfe

Markdown ist Text mit ein paar Zeichen, die eine Formatierung bedeuten. Du kannst auch ganz normal ohne Markdown schreiben. Wenn du willst, probiere diese Beispiele:

| Was du schreibst | Was du siehst |
|---|---|
| `# Meine Überschrift` | Eine große Überschrift |
| `## Kleinere Überschrift` | Eine etwas kleinere Überschrift |
| `**fett**` | **fett** |
| `*kursiv*` oder `_kursiv_` | *kursiv* |
| `` `Code` `` | `Code` in einer anderen Schrift |
| `- Apfel` | Ein Punkt in der Liste |
| `1. Erster Punkt` | Eine nummerierte Liste |
| `> Das ist ein Zitat` | Ein eingerücktes Zitat |
| `---` | Eine Trennlinie |
| `[OpenPGP](https://example.org)` | Der Linktext und die Adresse, aber nicht anklickbar |

Einen ganzen Codeblock schreibst du so:

````text
```text
Das ist ein Codeblock.
```
````

> **Gut zu wissen:** Bilder, Tabellen und HTML werden in der Vorschau nicht speziell dargestellt. Notizen sind Text.

### 6.7 Eine Notiz exportieren

Mit dem Symbol **Notiz exportieren** öffnest du den Dialog **Notiz exportieren**.

Dort steht: **Die aktuelle Editorfassung wird exportiert. Wähle ein Format:**

| Format | Endung | Wofür |
|---|---|---|
| **Text** | `.txt` | Einfacher Text, überall lesbar. |
| **PDF** | `.pdf` | Zum Ansehen und Drucken, sieht überall gleich aus. |
| **Word (DOCX)** | `.docx` | Zum Weiterbearbeiten in Word oder LibreOffice. |
| **Word makrofrei (DOCM)** | `.docm` | Eine Word-Datei im DOCM-Format, aber ohne Makros. |
| **OpenDocument (ODT)** | `.odt` | Zum Weiterbearbeiten in LibreOffice oder OpenOffice. |

So gehst du vor:

1. Wähle das Format.
2. Es öffnet sich der Speichern-Dialog deines Systems.
3. Wähle einen Ort und einen Dateinamen.
4. Bestätige.

Die App schlägt einen Dateinamen aus dem Notiztitel vor. Zeichen, die in Dateinamen nicht erlaubt sind, ersetzt sie durch `_`. Am Computer fragt sie nach, bevor sie eine vorhandene Datei überschreibt.

> **Achtung:** Eine exportierte Notiz ist **nicht mehr verschlüsselt**. Jeder, der die Datei findet, kann sie lesen. Bewahre Exporte sicher auf oder lösche sie, wenn du sie nicht mehr brauchst.

### 6.8 Eine Notiz löschen

1. Öffne die Notiz.
2. Wähle das Papierkorb-Symbol **Notiz löschen**.
3. Es erscheint **Notiz endgültig löschen?**
4. Die App zeigt den Titel und den Hinweis: **„…“ wird ohne Papierkorb gelöscht. Das kann nicht rückgängig gemacht werden.**
5. Wähle **Endgültig löschen** oder **Abbrechen**.

> **Achtung:** Es gibt keinen Papierkorb. Nach dem Löschen ist die Notiz in der App weg. Eine Wiederherstellung ist nicht vorgesehen.

### 6.9 Gut zu wissen

- Eine Notiz darf höchstens **2 MiB** groß sein. Das sind ungefähr zwei Millionen Zeichen. Wenn sie größer wird, erscheint **Die Notiz ist zu groß (maximal 2 MiB).**
- Ein leerer Titel wird als **Ohne Titel** angezeigt.
- Eine leere Notiz zeigt in der Liste **Keine Vorschau**.
- Die Liste zeigt oben, wie viele Notizen lokal verschlüsselt sind.
- Es gibt keine Versionsgeschichte und keinen Papierkorb.
- Notizen liegen im Vault, nicht als einzelne Dateien auf deinem Schreibtisch.

---

## 7. Schlüssel

Im Bereich **Schlüssel** verwaltest du deine OpenPGP-Schlüssel. Mit ihnen verschlüsselst du Texte und Dateien und prüfst Signaturen.

### 7.1 Was ist ein Schlüsselpaar?

Ein Schlüsselpaar besteht aus zwei Teilen:

- Der **öffentliche Schlüssel** ist wie ein offenes Vorhängeschloss. Du gibst ihn Freunden. Sie können damit eine Kiste zuschließen, in die sie eine Nachricht für dich legen.
- Der **private Schlüssel** ist wie der Schlüssel zum Schloss. Nur du hast ihn. Damit öffnest du die Kiste.

Beim **Signieren** ist es umgekehrt: Du erzeugst mit dem privaten Schlüssel ein Siegel. Andere prüfen das Siegel mit deinem öffentlichen Schlüssel.

> **Merke:** Den öffentlichen Schlüssel darfst du weitergeben. Den privaten Schlüssel gibst du **niemals** aus der Hand.

### 7.2 Die Schlüsselliste

Im Bereich **Schlüssel** siehst du alle Schlüssel im Vault. Jeder Eintrag zeigt:

- den Namen aus dem Schlüssel, zum Beispiel `Anna Beispiel <anna@example.org>`,
- das Verfahren, zum Beispiel `RSA 4096`,
- ob es ein **privater Schlüssel** oder ein **öffentlicher Schlüssel** ist,
- den **Fingerabdruck**,
- das lokale Vertrauen: **Unbekannt**, **Vertraut** oder **Misstraut**,
- den Knopf **Exportieren** und das Papierkorb-Symbol **Schlüssel löschen**.

Oben steht **X Schlüssel im Vault**. Wenn noch keiner da ist, siehst du **Noch kein Schlüssel** und den Hinweis, einen Schlüssel zu erzeugen oder zu importieren.

### 7.3 Einen Schlüssel erzeugen

1. Wähle **Schlüssel erzeugen**.
2. Trage bei **Name und E-Mail** einen Namen ein. Das kann dein echter Name sein, ein Spitzname oder eine E-Mail-Adresse. Andere sehen diesen Namen, wenn sie deinen Schlüssel bekommen.
3. Wähle das Verfahren über das Auswahlfeld. Standard ist **RSA 4096**.
4. Gib eine **Passphrase** ein. Sie muss mindestens **8 Zeichen** lang sein.
5. Gib dieselbe Passphrase bei **Passphrase wiederholen** ein.
6. Wenn du ein Expertenverfahren gewählt hast, setze das Häkchen für den Expertenmodus.
7. Wähle **Erzeugen**.
8. Warte, bis **Wird erzeugt…** verschwindet. Bei großen RSA-Schlüsseln kann das mehrere Minuten dauern.

Die Passphrase schützt den privaten Schlüssel. Zusätzlich verschlüsselt die App den Schlüssel mit dem Vault-Schlüssel. Das ist wie zwei Schlösser hintereinander.

> **Achtung:** Wenn du die Passphrase vergisst, kannst du den privaten Schlüssel nicht mehr benutzen. Es gibt keine Wiederherstellung. Dasselbe gilt, wenn der Schlüssel gelöscht wird.

### 7.4 Welches Verfahren?

| Verfahren | Bedeutung | Für wen? |
|---|---|---|
| **RSA 2048** | Kleiner und schneller, aber schwächer als RSA 4096. | Für ältere Programme, die keine größeren Schlüssel unterstützen. |
| **RSA 4096** | Guter Allrounder. Standard der App. | Die meisten Nutzer. |
| **RSA 8192** | Sehr großer RSA-Schlüssel. | Expertenmodus; dauert länger. |
| **RSA 16384** | Extrem großer RSA-Schlüssel. | Nur für Experten; kann etwa 5 Minuten dauern und viel Speicher brauchen. |
| **ECDSA P-256 + ECDH** | Modernes, kurzes Verfahren mit Verschlüsselungs-Subkey. | Wenn du kurze Schlüssel und schnelle Berechnungen möchtest. |
| **ECDSA P-384 + ECDH** | Wie P-256, aber größer. | Gute moderne Wahl. |
| **ECDSA P-521 + ECDH** | Noch größer als P-384. | Nicht jedes andere Programm unterstützt diesen Schlüssel. |

Für die meisten reicht **RSA 4096** oder **ECDSA P-384**. Größer ist nicht automatisch besser: Es dauert länger und macht die Schlüssel unhandlicher.

### 7.5 Einen Schlüssel importieren

Du kannst einen vorhandenen OpenPGP-Schlüssel aus einer anderen App oder von einem Freund importieren.

1. Wähle **Importieren**.
2. Es öffnet sich **Schlüssel importieren**.
3. Füge den Schlüssel als Text in das Feld **OpenPGP-Schlüssel (Armor)** ein. Der Text beginnt meistens mit `-----BEGIN PGP PUBLIC KEY BLOCK-----` oder `-----BEGIN PGP PRIVATE KEY BLOCK-----`.
4. Wähle **Importieren**.
5. Warte, bis **Wird importiert…** verschwindet.

Die App erkennt selbst, ob es ein öffentlicher oder ein privater Schlüssel ist. Private Schlüssel werden zusätzlich mit dem Vault-Schlüssel verschlüsselt gespeichert. Die Passphrase des Schlüssels brauchst du trotzdem noch, wenn du ihn benutzt.

### 7.6 Einen Schlüssel exportieren

1. Wähle bei einem Schlüssel **Exportieren**.
2. Wähle **Öffentlichen Schlüssel exportieren** oder – wenn vorhanden – **Privaten Schlüssel exportieren**.
3. Es öffnet sich ein Fenster mit dem Schlüssel als Text.
4. Wähle **Kopieren**. Der Schlüssel liegt jetzt in der Zwischenablage.
5. Wähle **Schließen**.

Der Export geht über die **Zwischenablage**, nicht direkt als Datei. Du kannst den Text in eine E-Mail, einen Chat oder ein Textdokument einfügen.

> **Achtung:** Ein exportierter privater Schlüssel ist weiterhin durch seine Passphrase geschützt, aber er ist trotzdem sehr wertvoll. Bewahre ihn sicher auf und lösche die Zwischenablage, wenn du ihn nicht mehr brauchst. Die Zwischenablage kann von anderen Programmen gelesen werden.

### 7.7 Vertrauen markieren

Neben jedem Schlüssel steht **Unbekannt**, **Vertraut** oder **Misstraut**. Du kannst die Markierung über das kleine Menü ändern.

Diese Markierung ist **nur eine Notiz für dich**. Die App blockiert damit nicht automatisch. Sie zeigt dir bei der Prüfung einer Signatur, wie du den Schlüssel eingestuft hast.

So gehst du sicher vor:

1. Frage deinen Freund nach seinem **Fingerabdruck** – am besten persönlich oder über einen anderen Weg als die Nachricht selbst.
2. Vergleiche die Zeichen genau.
3. Erst wenn alles passt, markiere den Schlüssel als **Vertraut**.
4. Wenn etwas nicht passt, markiere ihn als **Misstraut** und benutze ihn nicht.

### 7.8 Einen Schlüssel löschen

1. Wähle das Papierkorb-Symbol **Schlüssel löschen**.
2. Es erscheint **Schlüssel löschen?**
3. Die App zeigt den Namen und den Fingerabdruck.
4. Bei einem privaten Schlüssel warnt sie: **Ohne den privaten Schlüssel können verschlüsselte Nachrichten nicht mehr entschlüsselt werden. Exportiere ihn vorher, falls nötig.**
5. Wähle **Endgültig löschen** oder **Abbrechen**.

> **Achtung:** Das Löschen ist endgültig. Wenn du den privaten Schlüssel löschst, kannst du alte verschlüsselte Nachrichten nicht mehr lesen. Exportiere ihn vorher, wenn du ihn noch brauchst.

### 7.9 Der Fingerabdruck

Der Fingerabdruck ist die genaue Kennung eines Schlüssels. In der Schlüsselkarte und in der Prüfansicht siehst du den vollständigen Fingerabdruck in Vierergruppen. In Auswahllisten und bei der Signaturanzeige steht eine kurze Form mit den ersten und letzten Zeichen.

Ein Fingerabdruck ist wie ein Personalausweis: Zwei Schlüssel können ähnliche Namen haben, aber niemals denselben Fingerabdruck. Vergleiche ihn, bevor du einem Schlüssel vertraust.

### 7.10 Gut zu wissen

- Es gibt **keinen Schlüsselserver**. Du tauschst Schlüssel selbst aus, zum Beispiel per Chat oder E-Mail.
- Es gibt **keine automatische Suche** nach Schlüsseln.
- Die Passphrase eines Schlüssels ist **unabhängig** vom Vault-Passwort.
- Ein importierter abgelaufener oder widerrufener Schlüssel wird bei der Prüfung entsprechend angezeigt.
- Die App kann Schlüssel nicht nachträglich bearbeiten. Für einen neuen Namen oder ein neues Verfahren erzeugst du einen neuen Schlüssel.
- Auch die Passphrase eines Schlüssels lässt sich in der App nicht ändern.

---

## 8. Krypto: Texte verschlüsseln, entschlüsseln, signieren und prüfen

Im Bereich **Krypto** bearbeitest du Texte. Für Dateien gibt es den Bereich **Dateien**. Beide benutzen dieselben OpenPGP-Schlüssel.

Oben siehst du vier Tabs:

- **Verschlüsseln**
- **Entschlüsseln**
- **Signieren**
- **Prüfen**

### 8.1 Text verschlüsseln

1. Wähle den Tab **Verschlüsseln**.
2. Wähle bei **Empfänger** einen Schlüssel, der verschlüsseln kann.
3. Schreibe deinen Text in das Feld **Klartext**.
4. Wähle **Verschlüsseln**.
5. Im Feld **Verschlüsselte Nachricht (Armor)** erscheint ein Textblock, der mit `-----BEGIN PGP MESSAGE-----` beginnt.
6. Mit dem Kopier-Symbol am rechten Rand des Feldes kopierst du den Block.

Nur der Besitzer des passenden **privaten Schlüssels** kann die Nachricht wieder lesen. Wenn du eine Nachricht an dich selbst testen willst, wähle deinen eigenen Schlüssel als Empfänger.

Für Text wählst du **genau einen Empfänger**. Für mehrere Empfänger bei Dateien gibt es den Bereich **Dateien**.

Mit **Leeren** entfernst du die Ausgabe, ohne den eingegebenen Klartext zu löschen.

### 8.2 Text entschlüsseln

1. Wähle den Tab **Entschlüsseln**.
2. Wähle bei **Eigener privater Schlüssel** deinen privaten Schlüssel.
3. Gib die **Passphrase des Schlüssels** ein.
4. Füge die verschlüsselte Nachricht in das Feld **Verschlüsselte Nachricht** ein.
5. Wähle **Entschlüsseln**.
6. Der lesbare Text erscheint im Feld **Klartext**.

Nach einer erfolgreichen Entschlüsselung leert die App das Passphrase-Feld. Das ist Absicht: Die Passphrase soll nicht unnötig lange auf dem Bildschirm bleiben.

Wenn die Nachricht signiert war, zeigt die App eine Zeile wie **Signaturhinweis (ungeprüft): …** mit einer kurzen Kennung. Das ist nur ein Hinweis auf den im Nachrichtenkopf genannten Signaturschlüssel; die Signatur wird dabei nicht geprüft. Ob die Signatur gültig ist, prüfst du im Tab **Prüfen**.

### 8.3 Text signieren

1. Wähle den Tab **Signieren**.
2. Wähle bei **Signaturschlüssel** deinen privaten Schlüssel, der signieren kann.
3. Gib die **Passphrase des Schlüssels** ein.
4. Schreibe den Text in das Feld **Text**.
5. Wähle **Signieren**.
6. Im Feld **Abgetrennte Signatur (SHA-256)** erscheint ein Signaturblock.

Eine **abgetrennte Signatur** gehört nicht direkt zur Nachricht. Du verschickst also zwei Dinge:

- den Originaltext,
- die Signatur.

Der Empfänger braucht außerdem deinen **öffentlichen Schlüssel**. Er kann dann prüfen, ob der Text wirklich von dir stammt und unverändert ist.

Schon eine kleine Änderung am Text macht die Signatur ungültig. Das ist wie ein Siegel, das bricht, wenn jemand am Brief herumknibbelt.

### 8.4 Signatur prüfen

1. Wähle den Tab **Prüfen**.
2. Wähle bei **Schlüssel des Absenders** den passenden Schlüssel. Das kann ein öffentlicher oder ein privater Schlüssel aus deinem Vault sein.
3. Füge den Originaltext in das Feld **Originaltext** ein.
4. Füge die Signatur in das Feld **Signatur** ein.
5. Wähle **Prüfen**.

Das Ergebnis erscheint als Karte mit einem der folgenden Zustände:

| Anzeige | Bedeutung |
|---|---|
| **Signatur gültig** | Der Text passt zur Signatur und wurde nicht verändert. |
| **Signatur ungültig** | Text oder Signatur wurden verändert, oder der Schlüssel passt nicht. |
| **Unbekannter Schlüssel** | Der Schlüssel ist nicht im Vault. Importiere ihn zuerst. |
| **Schlüssel abgelaufen** | Der Schlüssel war zum Signierzeitpunkt oder jetzt nicht mehr gültig. |
| **Schlüssel widerrufen** | Der Besitzer hat den Schlüssel zurückgezogen. |
| **Nicht unterstütztes Verfahren** | Die Signatur benutzt ein Verfahren, das die App nicht prüfen kann. |

Unter dem Ergebnis können weitere Angaben stehen: **Schlüssel**, **Fingerabdruck**, **Key-ID**, **Hash** und **Vertrauen**.

> **Wichtig:** „Signatur gültig“ bedeutet nur, dass die Signatur zum Text und zum Schlüssel passt. Es bedeutet nicht automatisch, dass die Person vertrauenswürdig ist. Prüfe den Fingerabdruck, bevor du jemandem vertraust.

### 8.5 Ein Beispiel: Eine geheime Nachricht an einen Freund

1. Dein Freund erzeugt in notiZen ein Schlüsselpaar.
2. Er exportiert seinen **öffentlichen Schlüssel** und schickt ihn dir.
3. Du importierst den öffentlichen Schlüssel und vergleichst den Fingerabdruck mit ihm.
4. Du markierst den Schlüssel als **Vertraut**.
5. Du schreibst deine Nachricht im Tab **Verschlüsseln**, wählst seinen Schlüssel als Empfänger und verschlüsselst.
6. Du schickst den entstandenen Textblock an deinen Freund.
7. Dein Freund entschlüsselt ihn mit seinem **privaten Schlüssel** und seiner **Passphrase**.

Für eine signierte Nachricht gehst du genauso vor, benutzt aber den Tab **Signieren** und schickst Text und Signatur getrennt.

### 8.6 Welcher Schlüssel wofür?

| Aufgabe | Du brauchst |
|---|---|
| Text an jemanden verschlüsseln | den **öffentlichen Schlüssel** des Empfängers |
| Text entschlüsseln | deinen **privaten Schlüssel** und deine **Passphrase** |
| Text signieren | deinen **privaten Schlüssel** und deine **Passphrase** |
| Signatur prüfen | den **öffentlichen Schlüssel** des Absenders |
| Datei verschlüsseln | den **öffentlichen Schlüssel** der Empfänger |
| Datei entschlüsseln | deinen **privaten Schlüssel** und deine **Passphrase** |

---

## 9. Dateien verschlüsseln und entschlüsseln

Im Bereich **Dateien** behandelst du Dateien und Ordner. Die App liest sie von deinem Gerät, verschlüsselt sie und speichert das Ergebnis an einem Ort, den du auswählst. Die Dateien werden **nicht** in den Vault kopiert.

Oben gibt es drei Tabs:

- **Dateien** – verschlüsseln
- **Entschlüsseln** – verschlüsselte Dateien wieder öffnen
- **Archiv** – Archive ansehen und entpacken

### 9.1 Dateien oder einen Ordner auswählen

Im Tab **Dateien** hast du zwei Knöpfe:

- **Dateien wählen** – du kannst mehrere Dateien auswählen.
- **Ordner wählen** – die App nimmt alle Dateien im Ordner und in seinen Unterordnern.

Nach der Auswahl erscheint eine Karte mit dem Ordner- oder Dateinamen, der Anzahl der Dateien und der Gesamtgröße. Bis zu acht Dateinamen werden angezeigt; bei mehr steht **… und N weitere**.

Mit **Auswahl leeren** entfernst du die Auswahl und die gewählten Empfänger.

### 9.2 Als ZIP-Archiv verschlüsseln

Es gibt ein Häkchen **Als ZIP-Archiv verschlüsseln** mit dem Hinweis **Empfohlen für Ordner und mehrere Dateien. Der Dateiname bleibt erhalten.**

So verhält sich die App:

- **Eine einzelne Datei, Häkchen aus:** Die Datei wird direkt verschlüsselt.
- **Eine einzelne Datei, Häkchen an:** Die Datei wird zuerst in ein ZIP gepackt und dann verschlüsselt.
- **Mehrere Dateien oder ein Ordner:** Die App packt automatisch ein ZIP, auch wenn das Häkchen aus ist.

Das ZIP bekommt den Namen des Ordners oder `notizen-archiv.zip`. Wenn zwei Dateien denselben Namen haben, hängt die App eine Nummer an, zum Beispiel `Foto (2).jpg`. Bei einer einzelnen Datei mit Häkchen heißt die äußere Datei `notizen-archiv.zip.pgp`; der ursprüngliche Dateiname steckt im ZIP.

### 9.3 Empfänger wählen

Unter **Empfänger** öffnest du eine Liste mit allen Schlüsseln, die verschlüsseln können.

- Setze bei einem oder mehreren Empfängern ein Häkchen.
- Ein Klick auf einen Empfänger wählt ihn aus oder wieder ab.
- Ausgewählte Empfänger erscheinen als Liste mit einem Punkt davor.
- Der Knopf zeigt **X Empfänger gewählt**.

Jeder ausgewählte Empfänger kann die Datei später mit seinem privaten Schlüssel entschlüsseln. Wenn du die Datei auch selbst öffnen willst, wähle deinen eigenen Schlüssel mit aus.

### 9.4 Dateien verschlüsseln und speichern

1. Wähle die Dateien oder den Ordner.
2. Entscheide, ob du ein ZIP-Archiv möchtest.
3. Wähle mindestens einen Empfänger.
4. Wähle **Verschlüsseln & speichern**.
5. Es öffnet sich der Speichern-Dialog.
6. Wähle einen Ort und einen Dateinamen.
7. Bestätige.

Die Ausgabe endet auf **`.pgp`**. Bei einer einzelnen Datei ohne ZIP heißt sie zum Beispiel `Foto.jpg.pgp`. Bei einem Ordner heißt sie zum Beispiel `MeinOrdner.zip.pgp`.

Die App zeigt danach **Verschlüsselt gespeichert: …** mit dem Ziel.

### 9.5 Verschlüsselte Dateien entschlüsseln

1. Wähle den Tab **Entschlüsseln**.
2. Wähle **Verschlüsselte Datei wählen**.
3. Die ausgewählte Datei erscheint mit Name und Größe. Mit **Entfernen** nimmst du sie wieder aus der Auswahl.
4. Wähle bei **Eigener privater Schlüssel** deinen Schlüssel.
5. Gib die **Passphrase des Schlüssels** ein.
6. Wähle **Entschlüsseln & speichern**.
7. Wähle im Speichern-Dialog einen Ort und bestätige.

Die App stellt den ursprünglichen Dateinamen wieder her. Aus `Foto.jpg.pgp` wird also wieder `Foto.jpg`. Wenn die Datei ein Archiv ist, kannst du sie anschließend im Tab **Archiv** entpacken.

> **Achtung:** Die entschlüsselte Datei liegt **außerhalb des Vaults** und ist **nicht mehr verschlüsselt**. Jeder, der sie findet, kann sie öffnen. Bewahre sie sicher auf oder lösche sie nach Gebrauch.

### 9.6 Grenzen

- Höchstens **64 MiB pro Datei**.
- Höchstens **256 MiB insgesamt** pro Auswahl.
- Höchstens **2.000 Dateien** pro Auswahl.
- Bei zu großen Dateien erscheint **Zu groß: maximal 64 MiB pro Datei und 256 MiB gesamt.**

### 9.7 Gut zu wissen

- Die Verschlüsselung nutzt AES-256 und einen Integritätsschutz. Wenn jemand die Datei verändert, schlägt die Entschlüsselung fehl.
- Eine einzelne Datei behält ihren Namen im OpenPGP-Datenpaket. Deshalb kann die App ihn beim Entschlüsseln wiederherstellen.
- Ordner und mehrere Dateien werden zuerst als ZIP gepackt. Deshalb ist die Ausgabe dann ein verschlüsseltes ZIP.
- Auf Android öffnet sich der System-Dateiauswahldialog. Die App braucht keine Speicherberechtigung und bekommt nur Zugriff auf das, was du auswählst.
- Am Computer öffnet sich der Datei- oder Ordnerdialog des Systems. Beim Überschreiben einer vorhandenen Datei fragt die App nach.
- Wenn du den Dialog abbrichst, passiert nichts. Manchmal erscheint **Keine Dateien ausgewählt.** oder **Der Ordner enthält keine Dateien.**

---

## 10. Archive ansehen und sicher entpacken

Der Tab **Archiv** ist zum Ansehen und Entpacken von Archiven da. Er erstellt **keine** beliebigen neuen Archive. Ein ZIP entsteht nur automatisch, wenn du Dateien oder Ordner verschlüsselst.

### 10.1 Unterstützte Formate

Die App unterstützt:

- **ZIP**
- **7z**
- **TAR**
- **TAR.GZ**
- **TAR.BZ2**
- **TAR.XZ**
- **TAR.LZMA**
- **TAR.7Z**
- **GZ**
- **BZ2**
- **XZ**
- **LZMA**

### 10.2 Ein Archiv öffnen

1. Wähle den Tab **Archiv**.
2. Wähle **Archiv wählen**.
3. Suche eine Archivdatei aus.
4. Die App erkennt das Format und zeigt den Namen, das Format und die Anzahl der Einträge.
5. In der Liste siehst du die Einträge. Bei Dateien steht die entpackte Größe dabei.
6. Mit **Schließen** entfernst du das Archiv wieder aus der Ansicht.

Wenn kein Archiv ausgewählt ist, steht dort **Kein Archiv ausgewählt** und eine Liste der unterstützten Formate.

### 10.3 Ein Archiv sicher entpacken

1. Öffne das Archiv.
2. Wähle **Sicher entpacken**.
3. Wähle den Zielordner.
4. Die App legt dort einen Unterordner mit dem Namen des Archivs an, zum Beispiel `MeinArchiv`.
5. Die Dateien und Unterordner werden darin wiederhergestellt.
6. Die App meldet: **X Dateien entpackt nach „…“**.

Wenn ein Ordner mit dem Namen schon existiert, wählt die App automatisch einen Namen mit einer Nummer, zum Beispiel `MeinArchiv (2)`.

### 10.4 Was die App aus Sicherheitsgründen nicht zulässt

Die App lässt keine unsicheren Einträge in den Zielordner:

- **absolute Pfade** wie `/etc/passwd` werden übersprungen,
- **`..`-Pfade**, die aus dem Zielordner ausbrechen wollen, werden übersprungen,
- **symbolische Links** werden nicht als Links angelegt.

**Verschlüsselte Archive** werden komplett abgelehnt. Bei mehr als **10.000 Einträgen**, mehr als **256 MiB** Gesamtgröße oder mehr als **64 MiB** pro Eintrag bricht die App ab.

Wenn einzelne Einträge unsicher oder nicht unterstützt sind, überspringt die App sie und zeigt: **X unsichere oder nicht unterstützte Einträge wurden übersprungen.**

> **Gut zu wissen:** Ein verschlüsseltes Archiv kannst du zuerst im Tab **Entschlüsseln** öffnen und die entschlüsselte Datei dann hier entpacken.

### 10.5 Gut zu wissen

- Die App entpackt nur, sie packt keine beliebigen Archive.
- Ein Archiv mit lauter Ordnern und ohne Dateien meldet **Das Archiv enthält keine extrahierbaren Dateien.**
- Wenn das Format nicht erkannt wird, erscheint **Archivformat nicht erkannt: …**
- Die entpackten Dateien liegen **außerhalb des Vaults** und sind **nicht verschlüsselt**.

---

## 11. Einstellungen

Im Bereich **Einstellungen** änderst du das Aussehen, den App-Lock und das Vault-Passwort. Außerdem findest du dort Datenschutzinformationen und die Versionsnummer.

Oben siehst du einen Hinweis: **Vault, Notizen, Krypto & Dateien aktiv** mit einer kurzen Liste aller Funktionen. Das ist nur eine Information.

### 11.1 Darstellung

Im Kasten **Darstellung** gibt es die Zeile **Design** mit drei Knöpfen:

- **System** – die App folgt automatisch dem Betriebssystem.
- **Hell** – helle Farben.
- **Dunkel** – dunkle Farben.

Die Auswahl wird sofort angewendet und lokal in der app-privaten Datenbank gespeichert. Sie ist kein Geheimnis und wird nicht verschlüsselt.

### 11.2 Der obere App-Lock-Kasten

Der obere Kasten **App-Lock** zeigt den aktuellen Zustand:

- **Vault-Entsperrung** – die Überschrift.
- Wenn der App-Lock **an** ist: **Der Vault wird beim Start und nach dem Sperren mit deinem Passwort entsperrt.** Daneben steht **Aktiv**.
- Wenn der App-Lock **aus** ist: **Der Vault wird beim Start automatisch über den OS-Speicher entsperrt. Du kannst den App-Lock unten wieder einschalten.** Daneben steht **Aus**.
- **Es gibt keine Wiederherstellung des Passworts und keinen Cloud-Schlüssel.**

Wenn der App-Lock eingeschaltet ist, siehst du hier den Knopf **Jetzt sperren**. Wenn er ausgeschaltet ist, steht dort: **Manuelles Sperren ist bei deaktiviertem App-Lock nicht verfügbar.** Das betrifft diesen Knopf in den Einstellungen. Das Schloss-Symbol oben rechts in der Leiste funktioniert trotzdem immer.

### 11.3 Daten & Datenschutz

Der Kasten **Daten & Datenschutz** nennt drei Dinge:

- **Kein Konto, keine Cloud** – **Alle Notizen und Schlüssel bleiben im app-privaten Vault.**
- **Keine Telemetrie** – **Keine Analyse-SDKs, keine Netzwerkberechtigung für Android.**
- **Kein Papierkorb** – **Löschen erfordert eine Bestätigung und ist endgültig.**

### 11.4 Das Vault-Passwort ändern

1. Scrolle zum Kasten **Vault-Passwort**.
2. Wähle **Passwort ändern**.
3. Es öffnet sich **Vault-Passwort ändern**.
4. Gib dein **Aktuelles Passwort** ein.
5. Gib ein **Neues Passwort** ein. Es muss mindestens **8 Zeichen** lang sein.
6. Wiederhole es bei **Neues Passwort wiederholen**.
7. Wähle **Ändern**.

Bei Erfolg erscheint **Passwort geändert.** Bei einem Fehler steht dort zum Beispiel **Die neuen Passwörter stimmen nicht überein.** oder eine Meldung, die mit **Änderung fehlgeschlagen:** beginnt.

Die App verschlüsselt deine Notizen nicht komplett neu. Sie packt den Vault-Schlüssel nur mit dem neuen Passwort ein. Für dich ändert sich nichts an den Notizen.

Wenn der App-Lock ausgeschaltet ist und der OS-Speicher verfügbar ist, legt die App das neue Passwort auch dort ab. Wenn das Speichern dort fehlschlägt, schaltet sie den App-Lock wieder ein und zeigt eine Meldung. Du kannst dich dann mit dem neuen Passwort entsperren.

> **Achtung:** Auch beim Ändern gibt es keine Wiederherstellung. Merke dir das neue Passwort gut.

### 11.5 Den App-Lock ein- und ausschalten

Weiter unten gibt es den Kasten **App-Lock** mit einem Schalter. Die Überschrift und der Text daneben zeigen:

- **App-Lock aktiv** und **Passwort beim Start erforderlich** – der App-Lock ist an.
- **App-Lock deaktiviert** und **Automatische Entsperrung über OS-Speicher** – der App-Lock ist aus.

**App-Lock einschalten:**

- Schalter nach rechts.
- Die App löscht das gespeicherte Passwort aus dem OS-Speicher.
- Beim nächsten Start musst du das Passwort eingeben.

**App-Lock ausschalten:**

- Schalter nach links.
- Es öffnet sich **App-Lock deaktivieren**.
- Gib dein **Vault-Passwort** ein.
- Wähle **Deaktivieren**.
- Die App prüft das Passwort und legt es verschlüsselt im OS-Speicher ab.
- Beim nächsten Start öffnet sich der Vault automatisch.

Wenn der OS-Speicher nicht verfügbar ist, siehst du **OS-Speicher nicht verfügbar** und keinen Schalter. Dann bleibt der App-Lock faktisch immer an, und du gibst dein Passwort bei jedem Start ein.

Auf Android ist der OS-Speicher immer verfügbar; die App benutzt den Android Keystore. Auf Linux braucht sie das Programm `secret-tool`, auf Windows PowerShell. Fehlt das, bleibt der App-Lock an.

> **Tipp:** Wenn du dein Gerät oft mit anderen teilst oder viel unterwegs bist, lass den App-Lock **an**. Wenn du allein zu Hause bist und Bequemlichkeit möchtest, kannst du ihn ausschalten. Bedenke: Bei ausgeschaltetem App-Lock reicht es, dein Gerät zu entsperren, um auch notiZen zu öffnen.

### 11.6 Export

Der Kasten **Export** zeigt nur eine Liste: **Notizen exportieren als:** **Text · PDF · Word (DOCX) · Word makrofrei (DOCM) · OpenDocument (ODT)**.

Der eigentliche Export passiert im Bereich **Notizen** über das Symbol **Notiz exportieren**. Die Liste hier ist eine Erinnerung an die möglichen Formate.

### 11.7 Über notiZen

Der Kasten **Über notiZen** zeigt:

- **Version 0.1.0**
- **Plattform** – zum Beispiel Android, Windows oder Linux
- den Hinweis: **notiZen ist lokal-first. Es gibt kein Benutzerkonto, keine Synchronisation und keine Wiederherstellung des App-Lock-Passworts.**
- ganz unten: **Paket-ID: de.notizen.app**

---

## 12. Sicherheit: Was die App schützt – und was nicht

### 12.1 Was geschützt ist

- **Notizen und Schlüssel** liegen verschlüsselt im Vault.
- Der Vault liegt im **app-privaten Datenbereich** und ist verschlüsselt. Andere Apps können die Inhalte nicht einfach mitlesen.
- **Private Schlüssel** sind zusätzlich mit ihrer Passphrase geschützt.
- Auf Android hat die App **keine Internet-Berechtigung**. Sie kann deine Daten nicht von sich aus an einen Server schicken.
- Es gibt **keine Telemetrie** und **keine Analyse-SDKs**.
- Beim Export und beim Entschlüsseln von Dateien entscheidest **du**, wohin die Kopie geht.

### 12.2 Was die App nicht schützt

notiZen ist kein Schutz gegen alles. Es kann nicht verhindern, dass:

- jemand dein **entsperrtes Gerät** benutzt und die App offen sieht,
- **Malware oder ein Keylogger** dein Passwort mitliest,
- jemand einen **Screenshot** macht,
- andere Apps deine **Zwischenablage** auslesen,
- du eine **exportierte oder entschlüsselte Datei** ungeschützt liegen lässt,
- du ein **leicht zu ratendes Passwort** benutzt,
- du dein Passwort oder deine Passphrase **vergißt**,
- gelöschte Daten auf dem Speicher physikalisch noch irgendwo vorhanden sind.

> **Merke:** Verschlüsselung schützt die Daten, solange das Passwort geheim ist und das Gerät sicher ist. Sie ersetzt keinen wachsamen Umgang mit deinem Gerät.

### 12.3 Passwort-Regeln

- Nimm mindestens **8 Zeichen**. Länger ist besser.
- Benutze **nicht dasselbe** Passwort wie bei anderen Diensten.
- Vermeide Namen, Geburtstage und einfache Zahlenfolgen.
- Ein Passwort-Manager ist eine gute Idee.
- Wenn du das Passwort aufschreibst, bewahre den Zettel **getrennt vom Gerät** auf.
- Gib dein Passwort **niemals** an andere weiter.
- Es gibt **keinen** Support, der es zurücksetzen kann.

### 12.4 Regeln für Schlüssel

- Den **öffentlichen Schlüssel** darfst du teilen.
- Den **privaten Schlüssel** teilst du **nie**.
- Benutze für den Schlüssel eine **andere Passphrase** als für den Vault.
- Prüfe **Fingerabdrücke**, bevor du jemandem vertraust.
- Exportiere einen privaten Schlüssel nur, wenn du wirklich eine Sicherung brauchst.
- Lösche einen privaten Schlüssel erst, wenn du keine alten Nachrichten mehr lesen musst.

### 12.5 Zwischenablage und Bildschirm

Wenn du einen Schlüssel oder eine Nachricht kopierst, liegt sie in der **Zwischenablage**. Andere Apps können sie unter Umständen lesen. Kopiere keine privaten Schlüssel, wenn du sie nicht brauchst, und leere die Zwischenablage danach.

Die App verhindert keine Screenshots. Wenn du einen privaten Schlüssel oder eine geheime Notiz zeigst, achte darauf, wer auf den Bildschirm schaut.

### 12.6 Sicherungen

notiZen hat **keine eingebaute Sicherung** und **keine Synchronisierung**. Wenn du das Gerät verlierst oder der Speicher kaputtgeht, sind die Daten weg.

So kannst du wichtige Dinge sichern:

- Exportiere wichtige **Notizen** als PDF, DOCX oder ODT.
- Exportiere wichtige **öffentliche Schlüssel** und, wenn nötig, **private Schlüssel** über die Zwischenablage.
- Wenn du eine exportierte Datei sicher aufbewahren willst, kannst du sie mit notiZen selbst wieder verschlüsseln: Im Bereich **Dateien** wählst du die Datei, deinen eigenen Schlüssel als Empfänger und speicherst die `.pgp`-Datei an einem sicheren Ort.

> **Achtung:** Eine Sicherung ist nur so sicher wie ihr Aufbewahrungsort. Eine unverschlüsselte Exportdatei auf dem Schreibtisch ist keine sichere Sicherung.

### 12.7 Löschen ist endgültig

- Es gibt **keinen Papierkorb**.
- Notizen und Schlüssel werden nach einer Bestätigung aus der App entfernt.
- Eine Wiederherstellung ist nicht vorgesehen.
- Ob alte Daten auf dem Speicher physikalisch überschrieben werden, hängt vom Gerät und vom Dateisystem ab. Die App verspricht keine forensische Löschung.

---

## 13. Wenn etwas nicht klappt

Hier findest du die häufigsten Meldungen und was du tun kannst.

| Meldung | Was sie bedeutet | Was du tun kannst |
|---|---|---|
| **Falsches Passwort. Bitte versuche es erneut.** | Das eingegebene Vault-Passwort stimmt nicht. | Prüfe Groß-/Kleinschreibung, Tastatur und Ziffernblock. Es gibt keinen Reset. |
| **Das Passwort muss mindestens 8 Zeichen lang sein.** | Das neue Passwort ist zu kurz. | Gib mindestens 8 Zeichen ein. |
| **Die beiden Passwörter stimmen nicht überein.** | Passwort und Wiederholung sind verschieden. | Tippe beide Felder noch einmal gleich ein. |
| **Bitte bestätige, dass das Passwort nicht wiederhergestellt werden kann.** | Das Häkchen bei der Warnung fehlt. | Setze das Häkchen und versuche es erneut. |
| **Auf diesem Gerät existiert bereits ein Vault.** | Die App hat schon einen Vault gefunden. | Starte die App neu. Lege keinen zweiten Vault an. |
| **Es wurde kein Vault gefunden.** | Die Vault-Datei fehlt oder ist nicht lesbar. | Prüfe, ob die App-Daten noch da sind. Wenn du eine Sicherung hast, spiele sie zurück. |
| **Der Vault ist gesperrt.** | Eine Aktion braucht einen offenen Vault. | Entsperre den Vault mit deinem Passwort. |
| **Der Vault konnte nicht kryptographisch geöffnet werden.** | Die Vault-Datei passt nicht zum Passwort oder ist beschädigt. | Prüfe das Passwort. Wenn es sicher richtig ist, ist die Datei wahrscheinlich beschädigt. |
| **Die Vault-Datei hat ein unbekanntes Format.** | Die Vault-Datei stammt aus einer anderen Version oder ist kaputt. | Starte die App neu. Überschreibe die Datei nicht. |
| **Die Passphrase ist falsch.** | Die Passphrase des Schlüssels stimmt nicht. | Prüfe die Eingabe. Ohne die richtige Passphrase geht es nicht weiter. |
| **Kein passender privater Schlüssel gefunden.** (Text) / **Kein passender privater Schlüssel für diese Datei.** (Datei) | Keiner deiner privaten Schlüssel passt zur Nachricht oder Datei. | Importiere den richtigen Schlüssel oder wähle einen anderen aus. |
| **Der Schlüssel kann nicht verschlüsseln.** | Der gewählte Schlüssel hat keinen Verschlüsselungsteil. | Wähle einen anderen Schlüssel oder erzeuge einen neuen. |
| **Der Schlüssel kann nicht signieren.** | Der gewählte Schlüssel hat keinen Signaturteil. | Wähle einen anderen Schlüssel oder erzeuge einen neuen. |
| **Die Integritätsprüfung ist fehlgeschlagen; die Nachricht wurde verändert.** (Text) / **Die Integritätsprüfung ist fehlgeschlagen.** (Datei) | Die verschlüsselte Nachricht oder Datei wurde manipuliert oder ist beschädigt. | Benutze sie nicht. Frage den Absender nach einer neuen Kopie. |
| **Die Eingabe ist zu groß.** | Der Text überschreitet die erlaubte Größe. | Kürze den Text oder teile ihn auf. |
| **Die Notiz ist zu groß (maximal 2 MiB).** | Die Notiz überschreitet 2 MiB. | Kürze die Notiz oder teile sie in mehrere Notizen auf. |
| **Zu groß: maximal 64 MiB pro Datei und 256 MiB gesamt.** | Die Dateiauswahl ist zu groß. | Verkleinere die Dateien oder verschlüssele sie einzeln. |
| **Archivformat nicht erkannt: …** | Die Datei ist kein unterstütztes Archiv. | Prüfe die Endung und das Format. Entpacke sie eventuell mit einem anderen Programm. |
| **Verschlüsselte Archive werden nicht unterstützt.** | Das Archiv ist selbst verschlüsselt. | Entschlüssele es zuerst im Tab **Entschlüsseln**. |
| **Archiv überschreitet die Sicherheitsgrenzen (10.000 Einträge, 256 MiB).** | Das Archiv ist zu groß oder hat zu viele Einträge. | Entpacke es mit einem anderen Programm oder teile es auf. |
| **X unsichere oder nicht unterstützte Einträge wurden übersprungen.** | Einzelne Einträge waren gefährlich oder nicht lesbar. | Prüfe die entpackten Dateien. Entpacke unsichere Einträge nicht mit anderen Programmen. |
| **OS-Speicher nicht verfügbar** | Das Betriebssystem bietet keinen sicheren Speicher für das Passwort. | Der App-Lock bleibt an. Auf Linux hilft die Installation von `secret-tool`. |
| **Aktivierung fehlgeschlagen: …** | Der App-Lock konnte nicht eingeschaltet werden. | Versuche es erneut. Prüfe den OS-Speicher. |
| **Deaktivierung fehlgeschlagen: …** | Das Passwort war falsch oder der OS-Speicher hat nicht funktioniert. | Prüfe das Vault-Passwort und versuche es erneut. |
| **Passwort geändert, aber OS-Speicher fehlgeschlagen: …** | Das Vault-Passwort wurde geändert, aber das Ablegen im OS-Speicher hat nicht geklappt. | Der App-Lock ist jetzt an. Entsperre mit dem neuen Passwort. |
| **Export fehlgeschlagen: …** | Der Speichervorgang wurde abgebrochen oder der Ort ist nicht beschreibbar. | Wähle einen anderen Ort, prüfe den freien Speicher und versuche es erneut. |
| **Die Exportvorlage ist ungültig.** | Die Vorlage für das Exportformat ist beschädigt. | Versuche ein anderes Format. |
| **Dieses Exportformat wird nicht unterstützt.** | Das Format ist in dieser Version nicht verfügbar. | Wähle TXT, PDF, DOCX, DOCM oder ODT. |
| **Die Notiz ist zu groß für den Export.** | Die Notiz ist für das gewählte Format zu groß. | Kürze die Notiz oder wähle ein einfacheres Format. |
| **Keine Dateien ausgewählt.** | Der Auswahldialog wurde ohne Datei geschlossen. | Öffne den Dialog erneut und wähle eine Datei. |
| **Der Ordner enthält keine Dateien.** | Im gewählten Ordner waren keine Dateien. | Wähle einen anderen Ordner. |
| **Das Archiv enthält keine extrahierbaren Dateien.** | Das Archiv enthält nur Ordner oder keine Dateien. | Prüfe den Inhalt mit einem anderen Programm. |
| **Dateizugriff fehlgeschlagen: …** | Die Datei ist nicht lesbar, wurde verschoben oder der Speicher ist voll. | Prüfe den Speicherort, die Berechtigungen und den freien Platz. |
| **Speicherfehler: …** | Die App konnte nicht schreiben oder lesen. | Prüfe den freien Speicher und starte die App neu. |
| **Der Vorgang ist fehlgeschlagen.** / **Vorgang fehlgeschlagen.** | Ein unerwarteter Fehler ist aufgetreten. | Starte die App neu. Tritt der Fehler wieder auf, notiere die Version aus **Einstellungen → Über notiZen**. |

### Erste Hilfe bei Problemen

1. **Prüfe die Tastatur:** Groß-/Kleinschreibung, Sonderzeichen, Ziffernblock.
2. **Starte die App neu:** Schließe sie vollständig und öffne sie wieder.
3. **Prüfe den freien Speicher:** Volle Geräte können nicht speichern.
4. **Prüfe den Dateizugriff:** Wurde die Datei verschoben oder gelöscht?
5. **Lösche nichts** aus dem App-Speicher, wenn du deine Daten behalten willst.
6. **Probiere ein anderes Format** beim Export, wenn ein Format nicht klappt.
7. **Nutze eine Sicherung**, wenn du eine hast – aber überschreibe den Vault nicht mit einer alten Kopie, wenn du die neuesten Daten brauchst.

---

## 14. Kleine Übungen

Diese Übungen helfen dir, die App kennenzulernen. Benutze für die Dateiübungen **Kopien** von unwichtigen Dateien.

### Übung 1: Die erste Notiz mit Markdown

1. Öffne **Notizen** und wähle **Neue Notiz**.
2. Schreibe als Titel `Meine erste Notiz`.
3. Schreibe in den Text:

   ```markdown
   # Hallo notiZen

   Das ist **fett** und das ist *kursiv*.

   - Apfel
   - Birne
   - Pflaume
   ```

4. Warte, bis **Autosave aktiv** erscheint.
5. Wähle das Augensymbol **Markdown-Vorschau anzeigen**.

**Was du sehen solltest:** Eine große Überschrift, fetten und kursiven Text und eine Liste mit drei Punkten.

### Übung 2: Suchen, anpinnen und exportieren

1. Erstelle eine zweite Notiz mit dem Titel `Einkaufsliste`.
2. Schreibe `Milch, Brot, Käse` in den Text.
3. Pinne die Notiz mit **Notiz anpinnen** an.
4. Tippe in die Suche `milch`.
5. Öffne die Notiz und wähle **Notiz exportieren**.
6. Wähle **Text** und speichere die Datei.

**Was du sehen solltest:** Die Einkaufsliste steht oben in der Liste, die Suche findet sie, und die exportierte `.txt`-Datei enthält deinen Text.

### Übung 3: Eine Nachricht an dich selbst

1. Gehe zu **Schlüssel** und wähle **Schlüssel erzeugen**.
2. Trage einen Namen ein, zum Beispiel `Testschlüssel`.
3. Wähle **RSA 4096**.
4. Vergib eine Passphrase mit mindestens 8 Zeichen und wiederhole sie.
5. Wähle **Erzeugen** und warte.
6. Gehe zu **Krypto → Verschlüsseln**.
7. Wähle deinen neuen Schlüssel als **Empfänger**.
8. Schreibe `Das ist ein Test.` in **Klartext** und wähle **Verschlüsseln**.
9. Kopiere die Ausgabe.
10. Gehe zu **Krypto → Entschlüsseln**, wähle denselben Schlüssel, gib die Passphrase ein und füge die Ausgabe ein.
11. Wähle **Entschlüsseln**.

**Was du sehen solltest:** Im Feld **Klartext** steht wieder `Das ist ein Test.`

### Übung 4: Eine Datei verschlüsseln

1. Lege eine kleine Textdatei auf deinem Gerät an, zum Beispiel `test.txt`.
2. Gehe zu **Dateien → Dateien**.
3. Wähle **Dateien wählen** und dann `test.txt`.
4. Wähle deinen eigenen Schlüssel als **Empfänger**.
5. Wähle **Verschlüsseln & speichern** und speichere die Datei als `test.txt.pgp`.
6. Gehe zu **Dateien → Entschlüsseln**.
7. Wähle `test.txt.pgp`, deinen Schlüssel und deine Passphrase.
8. Wähle **Entschlüsseln & speichern** und speichere die Datei.

**Was du sehen solltest:** Die entschlüsselte Datei heißt wieder `test.txt` und hat denselben Inhalt.

### Übung 5: Ein Archiv entpacken

1. Lege einen Ordner mit zwei kleinen Dateien an und packe ihn mit einem anderen Programm als ZIP.
2. Gehe zu **Dateien → Archiv**.
3. Wähle **Archiv wählen** und dann die ZIP-Datei.
4. Sieh dir die Einträge an.
5. Wähle **Sicher entpacken** und dann einen Zielordner.

**Was du sehen solltest:** Im Zielordner entsteht ein Unterordner mit dem Namen des Archivs und den zwei Dateien.

### Übung 6: Design und App-Lock

1. Gehe zu **Einstellungen → Darstellung**.
2. Wähle **Dunkel**. Die App wird dunkel.
3. Wähle **System**. Die App folgt wieder dem Betriebssystem.
4. Gehe zu **Einstellungen → App-Lock**.
5. Wenn der Schalter verfügbar ist, schalte den App-Lock aus und wieder ein.
6. Probiere das Schloss-Symbol oben rechts.

**Was du sehen solltest:** Das Design ändert sich sofort. Nach dem Ausschalten des App-Locks startet die App beim nächsten Mal ohne Passwort. Nach dem Einschalten fragt sie wieder danach.

---

## 15. Technische Kurzinfo und Grenzen

Dieser Abschnitt ist für neugierige Leser. Du musst ihn nicht verstehen, um die App zu benutzen.

### 15.1 Grenzen auf einen Blick

| Bereich | Grenze |
|---|---|
| Vault-Passwort | mindestens 8 Zeichen |
| Passphrase eines Schlüssels | mindestens 8 Zeichen |
| Notiz | maximal 2 MiB |
| Dateiverschlüsselung | maximal 64 MiB pro Datei, 256 MiB gesamt, 2.000 Dateien |
| Archiv | maximal 10.000 Einträge, 256 MiB gesamt, 64 MiB pro Eintrag |
| Schlüsselverfahren | RSA 2048/4096/8192/16384, ECDSA P-256/P-384/P-521 mit ECDH-Subkey |

### 15.2 Wie der Vault geschützt ist

- Der Vault wird mit **AES-256-GCM** verschlüsselt.
- Das Passwort wird mit **PBKDF2-HMAC-SHA256** und **600.000 Iterationen** verarbeitet. Das macht das Raten von Passwörtern langsam.
- Ein zufälliger Vault-Schlüssel wird mit dem Passwort verpackt.
- Notizen werden einzeln mit dem Vault-Schlüssel verschlüsselt. Dabei werden Notiz-ID und Revision gebunden. So kann niemand heimlich eine alte Notiz unterschieben.
- Private Schlüssel werden zusätzlich mit ihrer Passphrase geschützt.
- Die App benutzt **BouncyCastle 1.83** für OpenPGP.

### 15.3 Lokal und offline

- Es gibt **kein Benutzerkonto**.
- Es gibt **keine Cloud** und **keine Synchronisierung**.
- Es gibt **keine Telemetrie** und **keine Analyse-SDKs**.
- Auf Android hat die App **keine `INTERNET`-Berechtigung**.
- Die App baut von sich aus keine Verbindung zu einem Server auf.
- Der Vault liegt im app-privaten Speicher. Auf Android ist `allowBackup=false` gesetzt; die App-Daten sind also nicht für ein normales Systembackup vorgesehen.

### 15.4 Was „lokal-first“ bedeutet

„Lokal-first“ heißt: Die Daten leben zuerst auf deinem Gerät. Es gibt keinen Server, der sie sammelt. Wenn du eine Datei exportierst oder entschlüsselst, entscheidest du, wohin sie geht. Ab diesem Moment liegt die Verantwortung für die Kopie bei dir.

### 15.5 Version und Plattform

- **Version:** 0.1.0
- **Paket-ID:** `de.notizen.app`
- **Plattformen:** Android, Windows, Linux
- Die App zeigt die genaue Plattform in **Einstellungen → Über notiZen**.

---

## 16. Häufige Fragen

**Muss ich online sein, um notiZen zu benutzen?**
Nein. Die App funktioniert offline. Sie braucht keinen Server und kein Konto.

**Wo sind meine Notizen gespeichert?**
Verschlüsselt im Vault im app-privaten Speicher deines Geräts. Nicht als einzelne Textdateien auf dem Schreibtisch.

**Kann ich meine Notizen zwischen Handy und Computer synchronisieren?**
Nein. Es gibt keine Cloud und keine Synchronisierung. Du kannst Notizen exportieren und die Datei manuell übertragen. Eine exportierte Datei ist aber unverschlüsselt.

**Kann ich mein Passwort zurücksetzen?**
Nein. Es gibt keinen Reset und keinen Support-Schlüssel. Wenn du das Passwort vergisst, kommst du nicht mehr an den Vault.

**Was passiert, wenn ich die Passphrase eines Schlüssels vergesse?**
Der private Schlüssel bleibt im Vault, aber du kannst ihn nicht mehr benutzen. Du kannst keine Nachrichten mehr entschlüsseln oder signieren, die diesen Schlüssel brauchen.

**Kann ich einen gelöschten Schlüssel wiederherstellen?**
Nein. Löschen ist endgültig. Exportiere den Schlüssel vorher, wenn du ihn noch brauchst.

**Kann ich eine gelöschte Notiz wiederherstellen?**
Nein. Es gibt keinen Papierkorb.

**Warum heißt es mal „App-Lock-Passwort“ und mal „Vault-Passwort“?**
Es ist dasselbe Passwort. Die App benutzt nur verschiedene Namen an verschiedenen Stellen.

**Was ist der Unterschied zwischen App-Lock und Vault-Passwort?**
Das Vault-Passwort schützt den Vault immer. Der App-Lock entscheidet, ob du es beim Start eingeben musst oder ob die App es verschlüsselt im OS-Speicher ablegt und automatisch entsperrt.

**Kann ich den App-Lock ausschalten, wenn mein Gerät keinen OS-Speicher hat?**
Nein. Dann bleibt der App-Lock an und du gibst dein Passwort bei jedem Start ein. Auf Linux braucht die App dafür `secret-tool`, auf Windows PowerShell.

**Werden meine Dateien im Vault gespeichert?**
Nein. Die App verschlüsselt oder entschlüsselt sie nur. Die Ausgabe speichert sie dort, wo du es auswählst. Nur Notizen und Schlüssel liegen im Vault.

**Kann ich mehrere Empfänger für eine Datei auswählen?**
Ja. Im Bereich **Dateien** kannst du mehrere Schlüssel auswählen. Jeder davon kann die Datei später entschlüsseln.

**Kann ich mehrere Empfänger für einen Text auswählen?**
Im Tab **Krypto → Verschlüsseln** wählst du genau einen Empfänger. Für mehrere Empfänger verschlüsselst du die Datei im Bereich **Dateien**.

**Kann ich ein Archiv erstellen?**
Im Tab **Archiv** nicht. Ein ZIP entsteht automatisch, wenn du im Bereich **Dateien** mehrere Dateien, einen Ordner oder eine einzelne Datei mit Häkchen verschlüsselst.

**Kann ich ein verschlüsseltes Archiv direkt entpacken?**
Nein. Entschlüssele es zuerst im Tab **Entschlüsseln** und entpacke die entschlüsselte Datei dann im Tab **Archiv**.

**Sind Links in der Markdown-Vorschau anklickbar?**
Nein. Sie werden nur farbig und unterstrichen angezeigt. Die Vorschau lädt auch keine Inhalte aus dem Internet.

**Kann ich Bilder in Notizen einfügen?**
Notizen sind Text. Die Markdown-Vorschau ist auf Textformatierung ausgelegt; Bilder werden nicht speziell dargestellt.

**Kann ich alle Notizen auf einmal exportieren?**
Nein. Du exportierst immer die gerade geöffnete Notiz. Für mehrere Notizen wiederholst du den Export.

**Kann ich drucken?**
Es gibt keinen direkten Druckknopf. Exportiere die Notiz als PDF und drucke die PDF-Datei mit einem PDF-Programm.

**Ist notiZen ein fertiges Sicherheitsprodukt?**
notiZen 0.1.0 ist eine funktionale lokale App. Die Entwickler prüfen die Release-Artefakte und Tests, aber eine absolute Sicherheitsgarantie gibt es bei keiner Software. Benutze die App bewusst und sichere wichtige Daten.

---

*Ende des Handbuchs. Diese Anleitung beschreibt notiZen 0.1.0. Wenn die App eine neuere Version hat, können einzelne Bezeichnungen abweichen.*
