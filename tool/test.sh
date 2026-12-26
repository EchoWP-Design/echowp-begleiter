#!/bin/bash
# Logik-Tests ohne Handy (braucht das Ubuntu-Paket libandroid-json-java).
set -euo pipefail
cd "$(dirname "$0")/../app"
JSON=${JSON_JAR:-/usr/share/java/com.android.json.jar}
T=$(mktemp -d); trap 'rm -rf "$T"' EXIT
P=src/de/echowp/begleiter
javac -nowarn -encoding UTF-8 -cp "$JSON" -d "$T" $P/{Schluessel,Kanal,Nachricht,Filter,Anzeige,Gewohnheit,Handyzeit,Suche,Releases,Netz}.java test/de/echowp/begleiter/LogikTest.java
java -cp "$T:$JSON" de.echowp.begleiter.LogikTest
