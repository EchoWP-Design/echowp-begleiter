![EchoWP](branding/echowp-banner.png)

# Echo Begleiter

**Aktuelle Version: 1.3.0**

Ein zweites Handy steht auf dem Tisch und zeigt Echo, den orangen Pixel-Roboter. Echo lässt nur wichtige Nachrichten durch, damit das Haupthandy liegen bleibt.

- **Eine App, zwei Rollen:** Echo-Anzeige oder Haupthandy, Auswahl beim ersten Start.
- **Filter:** wichtige Personen und Gruppen kommen immer durch; je App „Nur Personen“, „Alles“ oder „Nie“; eingehende Anrufe abschaltbar.
- **Echo-Anzeige:** Nachricht im Vollbild, Zähler für Zurückgehaltenes, Fokus-Timer, Nachtuhr (von selbst 22 bis 6 Uhr, einstellbar), Einbrennschutz.
- **Tagesziele mit Serien:** Wasser, Dehnen und Lesen auf der Echo-Anzeige, mit Animationen. Läuft ohne Internet und ohne Haupthandy.
- **Strenger Blick:** Ist das Haupthandy zu lange am Stück in der Hand, schaut Echo böse. Grenze einstellbar, abschaltbar.
- **Privat:** direkt von Handy zu Handy im WLAN, verschlüsselt (AES-256), ohne Cloud. Inhalte werden nie gespeichert oder protokolliert. Zurückgehaltene Nachrichten verlassen das Haupthandy nicht, nur ihre Anzahl. Von der Handyzeit gehen nur zwei Zahlen an Echo (Minuten am Stück und heute); welche App läuft, weiß Echo Begleiter nicht. Ins Internet geht nur die Frage an GitHub nach einer neuen Version, höchstens einmal am Tag.

Einrichtung Schritt für Schritt: [docs/Anleitung.md](docs/Anleitung.md)

## Zwei APKs

| Datei | Für | Installation |
| --- | --- | --- |
| `Echo-Anzeige.apk` | Echo-Anzeige | direkt am Handy |
| `Echo-Begleiter.apk` | Haupthandy (kann beide Rollen) | vom PC aus per USB, weil Google Play Protect Apps mit Benachrichtigungszugriff aus Browser und Dateimanager [immer sperrt](https://developers.google.com/android/play-protect/warning-dev-guidance#app-blocked) |

## Grenzen

- Beide Handys müssen im selben WLAN sein oder die Anzeige im Hotspot des Haupthandys. Gastnetze trennen Geräte oft voneinander.
- Echo zeigt nur an; Antworten geht am Haupthandy.
- Einmal-Codes (TAN, Login) schwärzt Android ab Version 15 für Apps wie diese.
- Ob Xiaomi den Dienst über Stunden laufen lässt, muss der Alltag zeigen: siehe Laufzeit-Protokoll in der App.

## Entwicklung

Java ohne Gradle und ohne Bibliotheken, ab Android 8.

| Was | Befehl |
| --- | --- |
| Logik-Tests | `tool/test.sh` |
| APK bauen | `ANDROID_JAR=… app/build.sh` |
| Beide Rollen im simulierten Android | `ANDROID_JAR=… tool/geraete-test.sh` (nach dem Bauen) |

Für eine dauerhaft gleiche Signatur im GitHub-Build die Secrets `ANDROID_KEYSTORE_B64` und `ANDROID_KEYSTORE_PASSWORD` anlegen. Ohne sie ist die gebaute APK nur zum Prüfen da. Mit ihnen veröffentlicht jeder Merge auf `main` mit neuer Versionsnummer ein Release, das die Apps dann als Update anbieten. Der Schlüssel muss zu `app/zertifikat.sha256` passen.

Schrift: Silkscreen (SIL Open Font License, liegt bei).

## Versionsverlauf

- **1.3.0** (26.12.2026): Tagesziele Wasser, Dehnen und Lesen mit Serien, neue Animationen, strenger Blick bei viel Handyzeit. Für den strengen Blick brauchen beide Handys dieses Update, für die Tagesziele genügt das Anzeige-Handy.
- **1.2.2** (26.12.2026): Echo sucht das Haupthandy auch im Heim-WLAN selbst und merkt sich dessen Adresse. Nötig ist das Update auf dem Anzeige-Handy; das Haupthandy braucht mindestens 1.2.1.
- **1.2.1** (25.12.2026): Im Hotspot des Haupthandys ruft Echo zusätzlich selbst dort an; der Hotspot wird auch unter ungewohnten Gerätenamen erkannt. Beide Handys brauchen dieses Update.
- **1.2.0** (25.12.2026): Unterwegs reicht der Hotspot des Haupthandys. Eine fest eingetragene Adresse gilt nur noch in ihrem Netz; hat der Router eine neue vergeben, sucht die App selbst.
- **1.1.0** (24.12.2026): Update-Hinweis in beiden Apps. Adresse steht unter dem Kopplungscode, Tippfehler im Code werden gemeldet, zweite Suche bei WLANs ohne Rundruf.
- **1.0.1** (24.12.2026): eigene APK für die Echo-Anzeige ohne Benachrichtigungszugriff, Installation am Haupthandy vom PC aus.
- **1.0.0** (24.12.2026): erste Version.
