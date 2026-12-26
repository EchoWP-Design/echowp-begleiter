# Echo Begleiter – Hinweise für Claude

- Sprache: Deutsch (UI, Texte, Commits). Jan ist kein Entwickler: Anleitungen Schritt für Schritt.
- Java 8 ohne Gradle, ohne Bibliotheken, ohne Lambdas (dalvik-exchange). Code in `app/src`, Bau mit `app/build.sh`.
- Logik ohne Android-Klassen (`Schluessel`, `Kanal`, `Nachricht`, `Filter`, `Anzeige`, `Gewohnheit`, `Handyzeit`, `Suche`, `Netz`, `Releases`) hat Tests in `tool/test.sh`. Beide Rollen laufen in `tool/geraete-test.sh` (Robolectric, Code in `app/test/geraete`) und legen Bilder in `target/bild` ab: nach Änderungen ansehen.
- Datenschutz ist Kernversprechen: Inhalte und Namen aus Nachrichten nie speichern, nie ins Protokoll oder Log. Zurückgehaltenes verlässt das Haupthandy nur als Zahl.
- Ablauf: `MitleserService` → `Filter` → `Sender` (Haupthandy, Client) → `Kanal` → `Empfaenger` (Anzeige, Server) → `Anzeige`/`AnzeigeActivity`. Es geht immer der ganze Stand, nie eine einzelne Änderung.
- Einbrennschutz am pOLED nicht schwächen: nichts darf dauerhaft hell an derselben Stelle stehen.
- Wege des Senders (`Sender.wege`): erst WLAN (an das `Network` gebunden), dann der eigene Hotspot des Haupthandys (nur Schnittstelle, kein `Network`). Dazu der Rückweg: Die Anzeige ruft auf TCP 47112 ihren Router, die gemerkte Adresse oder nach und nach das ganze Heimnetz an (`Empfaenger.rufen`, `Sender.horchen`); steht schon eine Verbindung, gilt die des Haupthandys.
- targetSdk 34 bewusst: ab 37 braucht der WLAN-Zugriff die Berechtigung `ACCESS_LOCAL_NETWORK`.
- Zwei APKs aus einem Code: Im Manifest steht alles fürs Haupthandy zwischen HAUPTHANDY-Marken und fehlt in `Echo-Anzeige.apk`. Grund: Play Protect sperrt APKs mit Benachrichtigungszugriff aus Browser/Dateimanager; am Haupthandy per `adb install`.
- Repo ist öffentlich: Schlüssel und Passwörter nie einchecken. Signatur über GitHub-Secrets.
- Neue Version: `app/version.txt` (VERSION_CODE nie senken), **Aktuelle Version** und Versionsverlauf in der README.
- `tool/poco-update.ps1` aktualisiert das POCO per WLAN (QR-Code, Windows PowerShell 5.1, Aufruf über `irm … | iex` von main, also kein `exit` und kein BOM). Test: `tool/update-test.sh`.
- Updates: `Updater` liest höchstens einmal am Tag die GitHub-Releases (Tag `vX.Y.Z`), Logik in `Releases` (getestet). Die App installiert nichts selbst, `REQUEST_INSTALL_PACKAGES` nicht aufnehmen.
- Corporate Design: Skill `echowp-corporate-design`. Echo selbst bleibt orange (#D97757).
- Zu Beginn `HANDOFF.md` lesen (falls vorhanden); am Ende einer langen Sitzung `/handoff`.
