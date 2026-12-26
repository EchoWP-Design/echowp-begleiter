#!/bin/bash
# Testet tool/poco-update.ps1 mit einem nachgemachten adb: QR-Code lesbar, Koppeln, Verbinden, Installieren.
# Braucht pwsh und zbarimg (Ubuntu-Paket zbar-tools). Zwischendateien bleiben im Temp-Ordner.
set -euo pipefail
cd "$(dirname "$0")"
ORDNER=$(mktemp -d)

for text in "WIFI:T:ADB;S:echo-abc234;P:k7m2p9x4q8wz;;" "WIFI:T:ADB;S:echo-zzzzzz;P:222222222222;;"; do
  TEXT=$text ECHO_NUR_LADEN=1 pwsh -NoProfile -Command '. ./poco-update.ps1; New-EchoQr $env:TEXT' > "$ORDNER/qr"
  # Als Bild mit Rand und zehnfacher Größe
  awk 'BEGIN{n=37;s=10;print "P1";print n*s,n*s} {z[NR]=$0} END{for(r=0;r<n;r++){l="";for(c=0;c<n;c++){v=(r>3&&r<33&&c>3&&c<33)?substr(z[r-3],c-3,1):0;for(k=0;k<s;k++)l=l v " "}for(k=0;k<s;k++)print l}}' "$ORDNER/qr" > "$ORDNER/qr.pbm"
  [ "$(zbarimg -q --raw "$ORDNER/qr.pbm")" = "$text" ] || { echo "FAIL  QR-Code nicht lesbar"; exit 1; }
done
echo "ok    QR-Code lesbar"

# Falsches adb: Das Edge 40 hängt schon dran, das POCO kommt erst nach dem Koppeln dazu.
cat > "$ORDNER/adb" <<'A'
#!/bin/bash
echo "$*" >> "$LAUF/ablauf"
case "$*" in
  devices) printf 'List of devices attached\nedge\tdevice\n'; if [ -f "$LAUF/da" ]; then printf '192.168.1.9:4000\tdevice\n'; fi ;;
  "-s edge shell getprop"*) echo motorola ;;
  *"shell getprop"*) echo Xiaomi ;;
  "mdns services")
    echo "List of discovered mdns services"
    if [ -f "$LAUF/gekoppelt" ]; then printf 'adb-X\t_adb-tls-connect._tcp\t192.168.1.9:4000\n'
    elif [ -f "$LAUF/name" ]; then printf 'fremd-1\t_adb-tls-pairing._tcp\t192.168.1.7:1\n%s\t_adb-tls-pairing._tcp\t192.168.1.9:3000\n' "$(cat "$LAUF/name")"; fi ;;
  "pair 192.168.1.9:3000 "*) touch "$LAUF/gekoppelt"; echo "Successfully paired to 192.168.1.9:3000" ;;
  "connect 192.168.1.9:4000") touch "$LAUF/da" ;;
  "-s 192.168.1.9:4000 install --no-streaming -r "*) echo "Performing Push Install"; echo "${ERGEBNIS:-Success}" ;;
  *"dumpsys package"*) echo "    versionName=9.9.9" ;;
esac
A
chmod +x "$ORDNER/adb"
lauf() {
  export LAUF="$ORDNER/$1"
  mkdir "$LAUF"
  ECHO_NUR_LADEN=1 ECHO_ADB="$ORDNER/adb" pwsh -NoProfile -Command '. ./poco-update.ps1
    function Read-Host { "" }
    function Invoke-WebRequest { param($Uri, $OutFile, [switch]$UseBasicParsing) Set-Content $OutFile apk }
    $script:echt = ${function:New-EchoQr}
    function New-EchoQr([string]$Text) { if ($Text -match "S:([^;]+);") { Set-Content "$env:LAUF/name" $Matches[1] -NoNewline }; & $script:echt $Text }
    Update-EchoPoco' > "$LAUF/aus"
}
lauf gut
grep -q "Version 9.9.9" "$LAUF/aus" || { cat "$LAUF/aus" "$LAUF/ablauf"; echo "FAIL  Ablauf"; exit 1; }
if grep -q "s edge install\|pair 192.168.1.7" "$LAUF/ablauf"; then echo "FAIL  falsches Gerät"; exit 1; fi
echo "ok    Koppeln, Verbinden, Installieren"
ERGEBNIS="Failure [INSTALL_FAILED_USER_RESTRICTED]" lauf abgelehnt
grep -q "Nicht geklappt" "$LAUF/aus" && grep -q "USER_RESTRICTED" "$LAUF/aus" || { cat "$LAUF/aus"; echo "FAIL  Fehler wird nicht gemeldet"; exit 1; }
echo "ok    Fehler wird gemeldet"
