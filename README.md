![EchoWP](branding/echowp-banner.png)

# Echo Begleiter

**Aktuelle Version: 1.0.0**

Ein zweites Handy steht auf dem Tisch und zeigt Echo, den orangen Pixel-Roboter. Echo lässt nur wichtige Nachrichten durch, damit das Haupthandy liegen bleibt.

- **Eine App, zwei Rollen:** Echo-Anzeige oder Haupthandy, Auswahl beim ersten Start.
- **Filter:** wichtige Personen und Gruppen kommen immer durch; je App „Nur Personen“, „Alles“ oder „Nie“; eingehende Anrufe abschaltbar.
- **Echo-Anzeige:** Nachricht im Vollbild, Zähler für Zurückgehaltenes, Fokus-Timer, Nachtuhr (von selbst 22 bis 6 Uhr, einstellbar), Einbrennschutz.
- **Privat:** direkt von Handy zu Handy im WLAN, verschlüsselt (AES-256), ohne Cloud. Inhalte werden nie gespeichert oder protokolliert. Zurückgehaltene Nachrichten verlassen das Haupthandy nicht, nur ihre Anzahl.

Einrichtung Schritt für Schritt: [docs/Anleitung.md](docs/Anleitung.md)

## Grenzen

- Beide Handys müssen im selben WLAN sein. Gastnetze trennen Geräte oft voneinander.
- Echo zeigt nur an; Antworten geht am Haupthandy.
- Einmal-Codes (TAN, Login) schwärzt Android ab Version 15 für Apps wie diese.
- Ob Xiaomi den Dienst über Stunden laufen lässt, muss der Alltag zeigen: siehe Laufzeit-Protokoll in der App.

## Entwicklung

Java ohne Gradle und ohne Bibliotheken, ab Android 8.

| Was | Befehl |
| --- | --- |
| Logik-Tests | `tool/test.sh` |
| APK bauen | `ANDROID_JAR=… app/build.sh` |
| Beide Rollen im simulierten Android | `ANDROID_JAR=… mvn -q -f app/test/geraete test` (nach dem Bauen) |

Für eine dauerhaft gleiche Signatur im GitHub-Build die Secrets `ANDROID_KEYSTORE_B64` und `ANDROID_KEYSTORE_PASSWORD` anlegen. Ohne sie ist die gebaute APK nur zum Prüfen da.

Schrift: Silkscreen (SIL Open Font License, liegt bei).

## Versionsverlauf

- **1.0.0** (24.12.2026): erste Version.
