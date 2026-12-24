# Echo Begleiter einrichten

Dauer etwa zehn Minuten. Beide Handys müssen im selben WLAN sein (nicht im Gastnetz). Auf beiden wird dieselbe Datei `Echo-Begleiter.apk` installiert.

## 1. App installieren (auf beiden Handys)

1. `Echo-Begleiter.apk` auf das Handy laden und antippen.
2. Fragt Android nach „Unbekannte Apps installieren“: für den Browser oder Dateimanager erlauben, zurück und installieren.
3. Warnt Play Protect: **Trotzdem installieren**.

## 2. Motorola Edge 40: Hier wohnt Echo

1. App öffnen, **Als Echo-Anzeige nutzen** antippen.
2. Echo zeigt einen Code mit zwölf Zeichen. Handy so liegen lassen.

## 3. POCO F9 Ultra: Hier kommen Nachrichten an

1. App öffnen, **Als Haupthandy nutzen** antippen.
2. **Code eingeben** antippen, den Code vom Edge 40 abtippen, **Koppeln**. Nach einigen Sekunden steht oben **Verbunden**.
3. **Testnachricht an Echo** antippen. Echo zeigt sie sofort.
4. **Zugriff öffnen** antippen und „Echo Begleiter“ einschalten.
   Ist der Schalter grau: zurück in die App, **App-Infos öffnen**, oben rechts auf die drei Punkte, **Eingeschränkte Einstellungen zulassen**, danach noch einmal.
5. **Freigeben** bei „Akku ohne Beschränkung“ antippen und bestätigen.
6. **Autostart öffnen** antippen und „Echo Begleiter“ einschalten.
7. **Erlauben** bei „Eigene Mitteilung“ antippen.

## 4. Filter einstellen (am POCO)

- Unter **Wichtige Personen** Namen eintragen, wie sie in der Benachrichtigung stehen. Ein Vorname genügt, Gruppennamen gehen auch.
- Apps erscheinen in der Liste, sobald sie eine Nachricht bekommen haben. Voreinstellung ist **Nur Personen**.
- Alles andere hält Echo zurück und zählt es oben rechts („3 warten“).

## 5. Dauertest

1. POCO einige Stunden oder über Nacht normal liegen lassen, Edge 40 am Ladegerät mit Echo im Vordergrund.
2. Danach am POCO unten das **Laufzeit-Protokoll** ansehen.
   - Kein Eintrag „Dienst neu gestartet“: alles gut.
   - „Dienst neu gestartet, letztes Lebenszeichen …“: Xiaomi hat die App beendet. Bitte Screenshot schicken.

## Wenn etwas nicht klappt

| Anzeige am POCO | Lösung |
| --- | --- |
| Echo-Anzeige nicht erreichbar | Ist Echo am Edge 40 offen? Selbes WLAN? Sonst am Edge 40 **Mehr > Kopplungscode zeigen**: Dort steht die Adresse. Am POCO unter **Code eingeben** bzw. **Ändern** in das Feld „Adresse“ eintragen. |
| Kopplungscode passt nicht | Code neu eingeben. |
| Kein WLAN | WLAN am POCO einschalten. |
