# Echo Begleiter einrichten

Dauer etwa 20 Minuten. Beide Handys müssen im selben WLAN sein (nicht im Gastnetz). Das Edge 40 bekommt `Echo-Anzeige.apk`, das POCO bekommt `Echo-Begleiter.apk`.

## 1. Motorola Edge 40: Hier wohnt Echo

1. `Echo-Anzeige.apk` auf das Handy laden, antippen und installieren. „Unbekannte Apps“ dafür erlauben.
2. App öffnen. Echo zeigt einen Code mit zwölf Zeichen. Handy so liegen lassen.

## 2. POCO F9 Ultra: App vom PC aus installieren

Google Play Protect sperrt Apps, die Benachrichtigungen lesen, wenn sie aus Browser oder Dateimanager kommen. Vom PC aus per USB-Kabel geht es, und Play Protect bleibt dabei eingeschaltet.

**Am POCO**

1. **Einstellungen > Über das Telefon**: siebenmal auf **OS-Version** tippen.
2. **Einstellungen > Weitere Einstellungen > Entwickleroptionen**: **USB-Debugging** einschalten.
3. Dort auch **Über USB installieren** einschalten. Xiaomi verlangt dafür eine SIM-Karte und die Anmeldung im Mi-Konto. Klappt der Schalter nicht, VPN kurz ausschalten und noch einmal versuchen.

**Am PC**

4. `Echo-Begleiter.apk` in den Ordner **Downloads** laden.
5. PowerShell öffnen (Windows-Taste, „PowerShell“ tippen, Enter) und eingeben:

```
winget install Google.PlatformTools
```

6. PowerShell schließen und neu öffnen. POCO per USB anschließen, dann eingeben:

```
adb devices
```

7. Am POCO erscheint „USB-Debugging zulassen?“: **Zulassen**. Den Befehl aus Schritt 6 wiederholen. Neben der Gerätenummer muss `device` stehen.
8. App installieren:

```
adb install -r "$env:USERPROFILE\Downloads\Echo-Begleiter.apk"
```

9. Fragt das POCO nach, innerhalb von zehn Sekunden **Installieren** antippen. Am PC steht am Ende `Success`.
10. Danach am POCO **USB-Debugging** und **Über USB installieren** wieder ausschalten.

Updates laufen genauso, ab Schritt 6.

## 3. POCO F9 Ultra: einrichten

1. App öffnen, **Als Haupthandy nutzen** antippen.
2. **Code eingeben** antippen, den Code vom Edge 40 abtippen, **Koppeln**. Nach einigen Sekunden steht oben **Verbunden**.
3. **Testnachricht an Echo** antippen. Echo zeigt sie sofort.
4. **Zugriff öffnen** antippen und „Echo Begleiter“ einschalten.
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
| Echo-Anzeige nicht erreichbar, VPN ist an | VPN am POCO testweise ausschalten. Manche VPN-Apps sperren den Zugriff auf das Heimnetz. |
| Kein WLAN | WLAN am POCO einschalten. |
