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

6. Das neue `adb` merken (andere Programme bringen oft ein altes mit, das die Verbindung stört):

```
$neu = (Get-ChildItem "$env:LOCALAPPDATA\Microsoft\WinGet\Packages\Google.PlatformTools*" -Recurse -Filter adb.exe | Select-Object -First 1).FullName
```

7. Installation starten. Der Befehl wartet auf das Handy:

```
& $neu wait-for-device install -r "$env:USERPROFILE\Downloads\Echo-Begleiter.apk"
```

8. POCO entsperren und per USB anschließen. War es schon angeschlossen, das Kabel kurz abziehen und wieder einstecken. „USB-Debugging zulassen?“ mit **Zulassen** bestätigen.
9. Fragt das POCO nach, innerhalb von zehn Sekunden **Installieren** antippen. Am PC steht am Ende `Success`.
10. Danach am POCO **USB-Debugging** und **Über USB installieren** wieder ausschalten.

Spätere Updates: siehe [Updates](#updates).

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

## Tagesziele und strenger Blick (ab 1.3)

Am Edge 40 unten auf **Ziele** tippen:

- **Wasser:** Jeder Tipp zählt ein Glas.
- **Dehnen** und **Lesen:** Antippen startet die Zeit. **Fertig** zählt auch vorher, **Abbruch** zählt nicht.
- Vertippt? Lange auf die Zeile drücken nimmt eins zurück.
- Die Flamme zeigt, wie viele Tage du in Folge geschafft hast. Ein Tag geht bis 4 Uhr morgens.

Die Ziele änderst du unter **Mehr > Tagesziele ändern**.

Ist das POCO 20 Minuten am Stück in der Hand, schaut Echo streng, danach alle fünf Minuten wieder. Während der Fokuszeit reichen drei Minuten, nachts bleibt Echo still. Gezählt wird, solange der Bildschirm an und entsperrt ist, also auch bei Navigation oder Videos. Grenze ändern oder abschalten: **Mehr > Strenger Blick**. Eine zusätzliche Berechtigung ist nicht nötig.

## Unterwegs: Hotspot vom POCO

1. Am POCO **Einstellungen > Mobiler Hotspot** einschalten.
2. Das Edge 40 mit diesem WLAN verbinden. Beim nächsten Mal verbindet es sich von selbst.
3. Echo am Edge 40 öffnen. Nach spätestens einer Minute steht am POCO **Verbunden (Hotspot)**. Schneller geht es mit **Testnachricht an Echo**.

Die Kopplung bleibt dieselbe, ein neuer Code ist nicht nötig. Ab Version 1.2.1 ruft Echo im Hotspot zusätzlich selbst beim POCO an; dafür brauchen **beide** Handys diese Version. Klappt es trotzdem nicht, das VPN am POCO testweise ausschalten. Andere Geräte im Hotspot verbrauchen dein Datenvolumen, Echo selbst fast nichts.

## Updates

Beide Apps schauen höchstens einmal am Tag auf GitHub nach und melden eine neue Version. Von Hand geht es am POCO ganz unten mit **Nach Updates suchen**, am Edge 40 unter **Mehr > Nach Updates suchen**. Kopplung und Einstellungen bleiben erhalten.

**Edge 40:** Im Hinweis **Herunterladen** antippen, die Datei öffnen, **Aktualisieren**.

**POCO:** vom PC aus, weil Play Protect die App aus dem Browser sperrt. Es geht per WLAN mit QR-Code oder per Kabel.

*Per WLAN mit QR-Code:*

1. POCO und PC ins selbe WLAN, am POCO das VPN ausschalten.
2. Am POCO in den **Entwickleroptionen** **Über USB installieren** und **Debugging über WLAN** einschalten. **Debugging über WLAN** antippen und die Seite offen lassen.
3. Am PC PowerShell öffnen und eingeben:

```
irm https://raw.githubusercontent.com/EchoWP-Design/echowp-begleiter/main/tool/poco-update.ps1 | iex
```

4. Enter drücken. Erscheint ein QR-Code, am POCO **Gerät mit QR-Code koppeln** antippen und ihn scannen. Beim nächsten Mal ist das meist nicht mehr nötig.
5. Fragt das POCO nach, sofort **Installieren** antippen. Am Ende steht „Fertig“ mit der neuen Version. Danach die Schalter wieder ausschalten.

*Per Kabel:* **USB-Debugging** und **Über USB installieren** einschalten, PowerShell öffnen und nacheinander eingeben:

```
Invoke-WebRequest "https://github.com/EchoWP-Design/echowp-begleiter/releases/latest/download/Echo-Begleiter.apk" -OutFile "$env:USERPROFILE\Downloads\Echo-Begleiter.apk"
```

```
$neu = (Get-ChildItem "$env:LOCALAPPDATA\Microsoft\WinGet\Packages\Google.PlatformTools*" -Recurse -Filter adb.exe | Select-Object -First 1).FullName
```

```
& $neu wait-for-device install -r "$env:USERPROFILE\Downloads\Echo-Begleiter.apk"
```

Dann das POCO entsperren und per USB anschließen. Am Ende steht `Success`. Danach beide Schalter wieder ausschalten.

## Wenn etwas nicht klappt

| Anzeige am POCO | Lösung |
| --- | --- |
| Echo-Anzeige nicht erreichbar | Ist Echo am Edge 40 offen? Selbes WLAN? Sonst die Adresse, die am Edge 40 unter dem Code steht (später unter **Mehr > Kopplungscode zeigen**), am POCO unter **Code eingeben** bzw. **Ändern** mit eintragen. Die ersten drei Zahlen müssen bei beiden Handys gleich sein, sonst sind sie in verschiedenen Netzen. |
| Kopplungscode passt nicht | Code neu eingeben. |
| Echo-Anzeige nicht erreichbar, VPN ist an | VPN am POCO testweise ausschalten. Manche VPN-Apps sperren den Zugriff auf das Heimnetz. |
| Kein WLAN und kein Hotspot | WLAN oder Hotspot am POCO einschalten. |
