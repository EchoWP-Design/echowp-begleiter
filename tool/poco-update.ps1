# Echo Begleiter auf dem POCO aktualisieren, per WLAN und QR-Code statt Kabel.
# Aufruf in PowerShell:
#   irm https://raw.githubusercontent.com/EchoWP-Design/echowp-begleiter/main/tool/poco-update.ps1 | iex
# Läuft mit Windows PowerShell 5.1. Kein "exit" verwenden: Über iex würde das Fenster zugehen.

$EchoApk = 'https://github.com/EchoWP-Design/echowp-begleiter/releases/latest/download/Echo-Begleiter.apk'
$EchoPaket = 'de.echowp.begleiter'

# QR-Code Version 3, Fehlerkorrektur L, Maske 0: reicht für 53 Zeichen. Ergebnis: Zeilen aus 0 und 1.
function New-EchoQr([string]$Text) {
    $daten = [Text.Encoding]::ASCII.GetBytes($Text)
    if ($daten.Length -gt 53) { throw 'Text zu lang für den QR-Code' }
    $n = 29
    $bits = '0100' + [Convert]::ToString($daten.Length, 2).PadLeft(8, '0')
    foreach ($b in $daten) { $bits += [Convert]::ToString($b, 2).PadLeft(8, '0') }
    $bits += '0000'
    $worte = New-Object 'System.Collections.Generic.List[int]'
    for ($i = 0; $i -lt $bits.Length; $i += 8) { $worte.Add([Convert]::ToInt32($bits.Substring($i, 8), 2)) }
    $fuell = 0xEC
    while ($worte.Count -lt 55) { $worte.Add($fuell); $fuell = $fuell -bxor 0xEC -bxor 0x11 }

    # Reed-Solomon mit 15 Prüfworten
    $exp = New-Object 'int[]' 512; $log = New-Object 'int[]' 256
    $x = 1
    for ($i = 0; $i -lt 255; $i++) { $exp[$i] = $x; $exp[$i + 255] = $x; $log[$x] = $i; $x = $x * 2; if ($x -gt 255) { $x = $x -bxor 0x11D } }
    $gen = @(1)
    for ($i = 0; $i -lt 15; $i++) {
        $g = New-Object 'int[]' ($gen.Count + 1)
        for ($j = 0; $j -lt $gen.Count; $j++) {
            $g[$j] = $g[$j] -bxor $gen[$j]
            $g[$j + 1] = $g[$j + 1] -bxor $exp[$log[$gen[$j]] + $i]
        }
        $gen = $g
    }
    $rest = New-Object 'int[]' 70
    for ($i = 0; $i -lt 55; $i++) { $rest[$i] = $worte[$i] }
    for ($i = 0; $i -lt 55; $i++) {
        $f = $rest[$i]
        if ($f -ne 0) { for ($j = 0; $j -le 15; $j++) { $rest[$i + $j] = $rest[$i + $j] -bxor $exp[$log[$gen[$j]] + $log[$f]] } }
    }
    for ($i = 55; $i -lt 70; $i++) { $worte.Add($rest[$i]) }
    $strom = ''
    foreach ($w in $worte) { $strom += [Convert]::ToString($w, 2).PadLeft(8, '0') }

    # Feste Muster; -1 heißt noch frei
    $m = New-Object 'int[,]' $n, $n
    for ($r = 0; $r -lt $n; $r++) { for ($c = 0; $c -lt $n; $c++) { $m[$r, $c] = -1 } }
    foreach ($ecke in @(@(0, 0), @(0, 22), @(22, 0))) {
        for ($r = -1; $r -le 7; $r++) { for ($c = -1; $c -le 7; $c++) {
            $y = $ecke[0] + $r; $z = $ecke[1] + $c
            if ($y -lt 0 -or $z -lt 0 -or $y -ge $n -or $z -ge $n) { continue }
            $ring = [Math]::Max([Math]::Abs($r - 3), [Math]::Abs($c - 3))
            $m[$y, $z] = [int]($ring -ne 2 -and $ring -ne 4)
        } }
    }
    for ($r = -2; $r -le 2; $r++) { for ($c = -2; $c -le 2; $c++) {
        $m[(22 + $r), (22 + $c)] = [int]([Math]::Max([Math]::Abs($r), [Math]::Abs($c)) -ne 1)
    } }
    for ($i = 8; $i -lt $n - 8; $i++) { $m[6, $i] = 1 - $i % 2; $m[$i, 6] = 1 - $i % 2 }
    $m[21, 8] = 1
    $format = '111011111000100'
    for ($i = 0; $i -lt 15; $i++) {
        $b = [int]($format[$i] -eq '1')
        if ($i -lt 6) { $m[8, $i] = $b } elseif ($i -eq 6) { $m[8, 7] = $b } elseif ($i -eq 7) { $m[8, 8] = $b } elseif ($i -eq 8) { $m[7, 8] = $b } else { $m[(14 - $i), 8] = $b }
        if ($i -lt 7) { $m[($n - 1 - $i), 8] = $b } else { $m[8, ($n - 15 + $i)] = $b }
    }

    # Daten im Zickzack von rechts unten
    $p = 0; $hoch = $true
    for ($s = $n - 1; $s -gt 0; $s -= 2) {
        if ($s -eq 6) { $s = 5 }
        for ($k = 0; $k -lt $n; $k++) {
            if ($hoch) { $r = $n - 1 - $k } else { $r = $k }
            foreach ($c in @($s, ($s - 1))) {
                if ($m[$r, $c] -ne -1) { continue }
                $b = 0
                if ($p -lt $strom.Length) { $b = [int]($strom[$p] -eq '1') }
                $p++
                if (($r + $c) % 2 -eq 0) { $b = 1 - $b }
                $m[$r, $c] = $b
            }
        }
        $hoch = -not $hoch
    }
    for ($r = 0; $r -lt $n; $r++) { $zeile = ''; for ($c = 0; $c -lt $n; $c++) { $zeile += $m[$r, $c] }; $zeile }
}

# Zwei Reihen je Textzeile, damit der Code ins Fenster passt; ringsum vier Felder heller Rand.
function Show-EchoQr([string[]]$Qr) {
    $leer = '0' * 37
    $alle = @($leer) * 4 + @($Qr | ForEach-Object { '0000' + $_ + '0000' }) + @($leer) * 5
    $halb = [string][char]0x2580
    $farbe = @('White', 'Black')
    for ($r = 0; $r + 1 -lt $alle.Count; $r += 2) {
        Write-Host '  ' -NoNewline
        for ($c = 0; $c -lt 37; $c++) {
            Write-Host $halb -NoNewline -ForegroundColor $farbe[[int]($alle[$r][$c] -eq '1')] -BackgroundColor $farbe[[int]($alle[$r + 1][$c] -eq '1')]
        }
        Write-Host ''
    }
}

function New-EchoZufall([int]$Laenge) {
    $b = New-Object 'byte[]' $Laenge
    $z = [Security.Cryptography.RandomNumberGenerator]::Create()
    $z.GetBytes($b); $z.Dispose()
    -join ($b | ForEach-Object { 'abcdefghijkmnpqrstuvwxyz23456789'[$_ % 32] })
}

function Find-EchoAdb {
    if ($env:ECHO_ADB) { return $env:ECHO_ADB }
    $a = Get-ChildItem "$env:LOCALAPPDATA\Microsoft\WinGet\Packages\Google.PlatformTools*" -Recurse -Filter adb.exe -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($a) { return $a.FullName }
    throw 'adb fehlt. Bitte einmal eingeben:  winget install Google.PlatformTools'
}

function Invoke-EchoAdb { (& $script:EchoAdb @args 2>&1 | ForEach-Object { "$_" }) -join "`n" }

# Nur das Xiaomi-Handy zählt: Auf dem Edge 40 läuft die andere App-Fassung.
function Find-EchoHandy([int]$Sekunden) {
    $ende = (Get-Date).AddSeconds($Sekunden)
    do {
        foreach ($z in (Invoke-EchoAdb devices) -split "`n") {
            if ($z -match '^(.+?)\s+device\s*$') {
                $s = $Matches[1]
                if ((Invoke-EchoAdb -s $s shell getprop ro.product.manufacturer) -match 'xiaomi') { return $s }
            }
        }
        foreach ($z in (Invoke-EchoAdb mdns services) -split "`n") {
            if ($z -match '_adb-tls-connect\._tcp\.?\s+(\S+:\d+)') { $null = Invoke-EchoAdb connect $Matches[1] }
        }
        Start-Sleep -Milliseconds 1000
    } while ((Get-Date) -lt $ende)
}

function Connect-EchoQr {
    $name = 'echo-' + (New-EchoZufall 6); $wort = New-EchoZufall 12
    Write-Host ''
    Show-EchoQr (New-EchoQr "WIFI:T:ADB;S:$name;P:$wort;;")
    Write-Host ''
    Write-Host 'Am POCO auf der Seite "Debugging über WLAN": "Gerät mit QR-Code koppeln" antippen und den Code scannen.' -ForegroundColor Yellow
    Write-Host 'Ich warte bis zu zwei Minuten ...'
    $ende = (Get-Date).AddSeconds(120)
    while ((Get-Date) -lt $ende) {
        foreach ($z in (Invoke-EchoAdb mdns services) -split "`n") {
            if ($z -match ('^' + $name + '\s+_adb-tls-pairing\._tcp\.?\s+(\S+:\d+)')) {
                $a = Invoke-EchoAdb pair $Matches[1] $wort
                if ($a -match 'Successfully paired') { Write-Host 'Gekoppelt.' -ForegroundColor Green; return }
                throw "Koppeln fehlgeschlagen: $a"
            }
        }
        Start-Sleep -Milliseconds 700
    }
    Write-Host ''
    Write-Host 'Der PC hat das POCO nicht gefunden. Dann von Hand: am POCO "Gerät mit Kopplungscode koppeln" antippen.' -ForegroundColor Yellow
    $ort = (Read-Host 'IP-Adresse und Port aus diesem Fenster (leer = abbrechen)').Trim()
    if (-not $ort) { throw 'Abgebrochen.' }
    $code = (Read-Host 'Kopplungscode (6 Ziffern)').Trim()
    $a = Invoke-EchoAdb pair $ort $code
    if ($a -notmatch 'Successfully paired') { throw "Koppeln fehlgeschlagen: $a" }
}

function Update-EchoPoco {
    $ProgressPreference = 'SilentlyContinue'
    # Mit "Stop" gälte in Windows PowerShell 5.1 jede Meldung von adb als Abbruch.
    $ErrorActionPreference = 'Continue'
    try {
        $script:EchoAdb = Find-EchoAdb
        $null = Invoke-EchoAdb start-server

        Write-Host 'Echo Begleiter auf dem POCO aktualisieren' -ForegroundColor Yellow
        Write-Host 'POCO entsperren, ins selbe WLAN wie der PC, VPN aus. Dann in den Entwickleroptionen einschalten:'
        Write-Host '  - Über USB installieren'
        Write-Host '  - Debugging über WLAN (antippen, die Seite offen lassen)'
        $null = Read-Host 'Fertig? Enter drücken'

        Write-Host 'Suche das POCO ...'
        $handy = Find-EchoHandy 8
        if (-not $handy) {
            Connect-EchoQr
            $handy = Find-EchoHandy 20
        }
        if (-not $handy) {
            Write-Host 'Gekoppelt, aber noch nicht verbunden.' -ForegroundColor Yellow
            $ort = (Read-Host 'IP-Adresse und Port von der Seite "Debugging über WLAN" (leer = abbrechen)').Trim()
            if ($ort) { $null = Invoke-EchoAdb connect $ort; $handy = Find-EchoHandy 5 }
        }
        if (-not $handy) { throw 'Keine Verbindung zum POCO.' }

        Write-Host 'Lade die neue Version ...'
        $datei = Join-Path ([IO.Path]::GetTempPath()) 'Echo-Begleiter.apk'
        Invoke-WebRequest $EchoApk -OutFile $datei -UseBasicParsing -ErrorAction Stop
        Write-Host 'Installiere. Fragt das POCO nach, sofort "Installieren" antippen.' -ForegroundColor Yellow
        $a = Invoke-EchoAdb -s $handy install --no-streaming -r $datei
        if ($a -notmatch '(?m)^Success') { throw "Installation fehlgeschlagen: $a" }
        $version = ''
        if ((Invoke-EchoAdb -s $handy shell dumpsys package $EchoPaket) -match 'versionName=(\S+)') { $version = $Matches[1] }
        Write-Host "Fertig. Auf dem POCO läuft jetzt Version $version." -ForegroundColor Green
        Write-Host 'Bitte "Debugging über WLAN", "USB-Debugging" und "Über USB installieren" wieder ausschalten.'
    } catch {
        Write-Host "Nicht geklappt: $($_.Exception.Message)" -ForegroundColor Red
    }
}

if (-not $env:ECHO_NUR_LADEN) { Update-EchoPoco }
