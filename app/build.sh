#!/bin/bash
# Echo Begleiter bauen, ohne Gradle (Muster EchoWP-Newsflash und EchoWP-Notes).
# Braucht: aapt dalvik-exchange zipalign apksigner (Ubuntu-Pakete), zip und android.jar (API 34).
#   ANDROID_JAR=/pfad/android.jar KEYSTORE=/pfad/key.jks KEYSTORE_PASS=... ./build.sh
# Es entstehen zwei APKs mit gleichem Code und gleicher Signatur:
#   Echo-Begleiter.apk  beide Rollen, liest Benachrichtigungen (Play Protect sperrt sie bei Installation aus Browser/Dateien)
#   Echo-Anzeige.apk    nur die Echo-Anzeige, ohne Benachrichtigungszugriff
# Ohne KEYSTORE entsteht ein Wegwerf-Schlüssel: gut zum Prüfen, aber nicht als Update installierbar.
set -euo pipefail
cd "$(dirname "$0")"
VERSION_NAME=$(sed -n 's/^VERSION_NAME=//p' version.txt)
VERSION_CODE=$(sed -n 's/^VERSION_CODE=//p' version.txt)
AJ=${ANDROID_JAR:-/tmp/aj/android-34.jar}
OUT=build
rm -rf "$OUT" && mkdir -p "$OUT/gen" "$OUT/obj"

aapt package -f -m -J "$OUT/gen" -M AndroidManifest.xml -S res -A assets -I "$AJ" -F "$OUT/res.apk" \
  --min-sdk-version 26 --target-sdk-version 34 --version-code "$VERSION_CODE" --version-name "$VERSION_NAME"
javac -nowarn -Xlint:-options -encoding UTF-8 -source 8 -target 8 -bootclasspath "$AJ" -d "$OUT/obj" \
  $(find src "$OUT/gen" -name '*.java')
(cd "$OUT/obj" && zip -q -r ../app.jar .)
# Manifest der Anzeige: alles zwischen den Marken HAUPTHANDY fällt weg
sed '/HAUPTHANDY-ANFANG/,/HAUPTHANDY-ENDE/d' AndroidManifest.xml > "$OUT/AndroidManifest.xml"
if grep -q 'NOTIFICATION_LISTENER\|MitleserService' "$OUT/AndroidManifest.xml"; then echo "Anzeige enthält noch Mitleser"; exit 1; fi
aapt package -f -M "$OUT/AndroidManifest.xml" -S res -A assets -I "$AJ" -F "$OUT/res-anzeige.apk" \
  --min-sdk-version 26 --target-sdk-version 34 --version-code "$VERSION_CODE" --version-name "$VERSION_NAME"
dalvik-exchange --dex --min-sdk-version=26 --output="$OUT/classes.dex" "$OUT/obj"
if [ -z "${KEYSTORE:-}" ]; then
  KEYSTORE=$OUT/wegwerf.jks KEYSTORE_PASS=wegwerf
  keytool -genkeypair -keystore "$KEYSTORE" -storepass "$KEYSTORE_PASS" -alias test -keyalg RSA -keysize 2048 \
    -validity 30 -dname "CN=Test" 2>/dev/null
fi
export KEYSTORE_PASS
packen() {
  cp "$OUT/$1" "$OUT/unsigned.apk"
  (cd "$OUT" && zip -q -j unsigned.apk classes.dex)
  zipalign -f 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"
  apksigner sign --ks "$KEYSTORE" --ks-pass env:KEYSTORE_PASS --out "$OUT/$2" "$OUT/aligned.apk"
  apksigner verify --min-sdk-version 26 "$OUT/$2"
  echo "Fertig: app/$OUT/$2 ($VERSION_NAME, Build $VERSION_CODE)"
}
packen res.apk Echo-Begleiter.apk
packen res-anzeige.apk Echo-Anzeige.apk
