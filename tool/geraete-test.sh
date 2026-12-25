#!/bin/bash
# Beide Rollen im simulierten Android (Robolectric). Erst app/build.sh laufen lassen.
#   ANDROID_JAR=/pfad/android.jar tool/geraete-test.sh      Bilder: app/test/geraete/target/bild
set -euo pipefail
cd "$(dirname "$0")/../app/test/geraete"
: "${ANDROID_JAR:?ANDROID_JAR fehlt}"
rm -rf target
# Ein hängender Download wartet sonst 30 Minuten.
NETZ="-Daether.connector.requestTimeout=60000 -Daether.connector.http.retryHandler.count=3"
# Robolectric braucht Teile von androidx.test, die es nur als .aar gibt. Maven nimmt .aar nicht in
# den Klassenpfad auf, deshalb die Klassen daraus vorher auspacken.
mvn -q $NETZ -B dependency:copy-dependencies -DincludeTypes=aar -DoutputDirectory=target/aar
mkdir -p target/aar-klassen
for a in target/aar/*.aar; do
  unzip -q -o "$a" classes.jar -d target/aar
  unzip -q -o target/aar/classes.jar -d target/aar-klassen
done
mvn -q $NETZ -B test
