#!/usr/bin/env bash
# Bau, Tests und Bereitstellung der App.
#   bash werkzeug/bauen.sh test          – Unit-Tests (JVM)
#   bash werkzeug/bauen.sh apk           – signierte Release-APK bauen und prüfen
#   bash werkzeug/bauen.sh lint          – Android-Lint (Release), Bericht im Cache
#   bash werkzeug/bauen.sh bereitstellen – test + apk + Kopie nach ../output/ (versionCode muss steigen)
#   bash werkzeug/bauen.sh liefern       – bereitstellen + per KDE Connect ans Handy schicken
#                                          (Gerätename aus LIEFER_GERAET oder ~/Android/liefer-geraet.txt)
# Alle Caches und Build-Ausgaben landen in ~/.cache/medi-tagebuch, nicht im Projektordner
# (wichtig, wenn der Projektordner synchronisiert wird).
set -euo pipefail

HIER="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJEKT="$(dirname "$HIER")"            # Gradle-Projekt
OUTPUT="$(dirname "$PROJEKT")/output"   # Ablage der fertigen APK neben dem Gradle-Projekt
CACHE="$HOME/.cache/medi-tagebuch"
ABLAGE="${MEDI_ABLAGE:-$CACHE}"         # Build-Ausgaben; eigener Wert z. B. für eine zweite Arbeitskopie
GRADLE_VERSION="9.9.4"

export JAVA_HOME="$HOME/Android/jdk"
export ANDROID_HOME="$HOME/Android/Sdk"
export ANDROID_USER_HOME="$HOME/Android/user-home"
export GRADLE_USER_HOME="$CACHE/gradle-home"
export BUILD_WURZEL="$ABLAGE/build"
# Signatur: Properties-Datei mit storeFile, storePassword, keyAlias, keyPassword (legt einrichten.sh an)
export MEDI_KEYSTORE_PROPS="${MEDI_KEYSTORE_PROPS:-$HOME/Android/keystores/medi-tagebuch.properties}"
export PATH="$JAVA_HOME/bin:$PATH"
BT="$ANDROID_HOME/build-tools/37.0.0"
APK_BAU="$BUILD_WURZEL/app/outputs/apk/release/app-release.apk"
APK_NAME="medi-tagebuch.apk"

[[ -x "$JAVA_HOME/bin/java" ]] || { echo "JDK fehlt – erst werkzeug/einrichten.sh ausführen."; exit 1; }
[[ -f "$MEDI_KEYSTORE_PROPS" ]] || { echo "Signatur fehlt ($MEDI_KEYSTORE_PROPS) – erst werkzeug/einrichten.sh ausführen."; exit 1; }
mkdir -p "$CACHE" "$ABLAGE" "$ANDROID_USER_HOME"
cd "$PROJEKT"

GRADLE_ARGS=(--project-cache-dir "$ABLAGE/project-cache" "-Pkotlin.project.persistent.dir=$ABLAGE/kotlin" --console=plain)

# Wrapper einmalig erzeugen (mit der Gradle-Distribution aus einrichten.sh)
if [[ ! -x ./gradlew ]]; then
  sha="$(python3 "$HIER/laden.py" gradle-info "$GRADLE_VERSION" | cut -d' ' -f2)"
  "$HOME/Android/gradle/gradle-$GRADLE_VERSION/bin/gradle" "${GRADLE_ARGS[@]}" wrapper \
    --gradle-version "$GRADLE_VERSION" --distribution-type bin --gradle-distribution-sha256-sum "$sha"
fi

gradle() { ./gradlew "${GRADLE_ARGS[@]}" "$@"; }

zeit() { local s=$SECONDS; "$@"; echo "Dauer: $((SECONDS - s)) s"; }

sync_sauber() {
  local funde
  funde="$(find "$PROJEKT" \( -name build -o -name .gradle -o -name .kotlin -o -name .idea -o -name local.properties \) -print)"
  if [[ -n "$funde" ]]; then echo "WARNUNG Build-Reste im Projektordner:"; echo "$funde"; return 1; fi
  echo "Projektordner sauber (kein build/.gradle/.kotlin)."
}

tests() {
  zeit gradle :app:testReleaseUnitTest
  python3 "$HIER/testbericht.py" "$BUILD_WURZEL/app/test-results"
}

apk() {
  zeit gradle :app:assembleRelease
  "$BT/apksigner" verify --verbose --print-certs "$APK_BAU" | grep -E 'Verified using v2|certificate DN|certificate SHA-256'
  "$BT/aapt2" dump badging "$APK_BAU" | grep -E "^package:|sdkVersion|targetSdk|uses-permission|application-label:" || true
  sync_sauber
}

lint() {
  zeit gradle :app:lintRelease
  ls "$BUILD_WURZEL"/app/reports/lint-results-release.* 2>/dev/null || true
}

version_von() { "$BT/aapt2" dump badging "$1" | sed -n "s/.*versionCode='\([0-9]*\)'.*/\1/p" | head -1; }

bereitstellen() {
  tests
  apk
  mkdir -p "$OUTPUT"
  local neu alt=0
  neu="$(version_von "$APK_BAU")"
  [[ -f "$OUTPUT/$APK_NAME" ]] && alt="$(version_von "$OUTPUT/$APK_NAME")"
  if (( neu <= alt )); then
    echo "STOPP: versionCode $neu ist nicht höher als bereitgestellte $alt – in app/build.gradle.kts erhöhen."
    exit 1
  fi
  cp "$APK_BAU" "$OUTPUT/$APK_NAME"
  echo "APK: $OUTPUT/$APK_NAME (versionCode $neu)"
  if [[ ! -f "$HOME/Android/keystores/ZWEITKOPIE-BESTAETIGT" ]]; then
    echo "WARNUNG: Keystore-Zweitkopie nicht bestätigt! Ohne Kopie von ~/Android/keystores/ keine Updates nach Verlust."
    echo "         Nach dem Sichern: touch ~/Android/keystores/ZWEITKOPIE-BESTAETIGT"
  fi
}

liefern() {
  bereitstellen
  local geraet="${LIEFER_GERAET:-}"
  [[ -z "$geraet" && -f "$HOME/Android/liefer-geraet.txt" ]] && geraet="$(head -1 "$HOME/Android/liefer-geraet.txt")"
  if [[ -z "$geraet" ]]; then
    echo "Kein Zielgerät gesetzt (LIEFER_GERAET oder ~/Android/liefer-geraet.txt). APK liegt in output/."
    exit 2
  fi
  if kdeconnect-cli -a | grep -q "$geraet"; then
    kdeconnect-cli -n "$geraet" --share "$OUTPUT/$APK_NAME"
    echo "An $geraet geschickt."
  else
    echo "FEHLER: $geraet nicht erreichbar (kdeconnect-cli -a). APK liegt in output/."
    exit 2
  fi
}

case "${1:-}" in
  test) tests ;;
  apk) apk ;;
  lint) lint ;;
  bereitstellen) bereitstellen ;;
  liefern) liefern ;;
  *) echo "Aufruf: bash $0 test|apk|lint|bereitstellen|liefern"; exit 1 ;;
esac
