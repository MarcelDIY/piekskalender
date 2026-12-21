#!/usr/bin/env bash
# Einrichtung der Android-Werkzeugkette – nur im Nutzerverzeichnis, idempotent.
#   JDK 21 (Temurin)      → ~/Android/jdk
#   Android cmdline-tools → ~/Android/Sdk/cmdline-tools/latest
#   SDK-Pakete            → ~/Android/Sdk
#   Gradle (nur zum Erzeugen des Wrappers) → ~/Android/gradle/gradle-<v>
# Fasst keine Shell-Dateien und nichts systemweit an.
set -euo pipefail

HIER="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ANDROID_WURZEL="$HOME/Android"
JDK="$ANDROID_WURZEL/jdk"
SDK="$ANDROID_WURZEL/Sdk"
DL="$HOME/.cache/medi-tagebuch/downloads"
GRADLE_VERSION="9.9.4"
SDK_PAKETE=("platform-tools" "build-tools;37.0.0" "platforms;android-37.2")

mkdir -p "$ANDROID_WURZEL" "$SDK" "$DL"
laden() { python3 "$HIER/laden.py" "$@"; }

# --- JDK 21 ---
if [[ -x "$JDK/bin/java" ]]; then
  echo "JDK vorhanden: $("$JDK/bin/java" -version 2>&1 | head -1)"
else
  read -r url sha < <(laden jdk-info 21)
  laden holen "$url" "$DL/jdk21.tar.gz" "$sha"
  mkdir -p "$JDK"
  tar -xzf "$DL/jdk21.tar.gz" -C "$JDK" --strip-components=1
  "$JDK/bin/java" -version
fi
export JAVA_HOME="$JDK"
export PATH="$JDK/bin:$PATH"

# --- cmdline-tools ---
if [[ -x "$SDK/cmdline-tools/latest/bin/sdkmanager" ]]; then
  echo "cmdline-tools vorhanden"
else
  read -r url sha < <(laden cmdline-info)
  laden holen "$url" "$DL/cmdline-tools.zip" "sha1:$sha"
  tmp="$DL/cmdline-entpackt"
  mkdir -p "$tmp"
  unzip -q -o "$DL/cmdline-tools.zip" -d "$tmp"
  mkdir -p "$SDK/cmdline-tools"
  mv "$tmp/cmdline-tools" "$SDK/cmdline-tools/latest"
  rmdir "$tmp"
fi
export ANDROID_HOME="$SDK"
# Android-Werkzeuge schreiben sonst nach ~/.android – hierher umlenken
export ANDROID_USER_HOME="$ANDROID_WURZEL/user-home"
mkdir -p "$ANDROID_USER_HOME"
SDKM="$SDK/cmdline-tools/latest/bin/sdkmanager"

# --- Lizenzen + Pakete: mit dem Aufruf dieses Skripts akzeptierst du die Android-SDK-Lizenzen ---
if [[ -d "$SDK/platforms/android-37.2" && -d "$SDK/build-tools/37.0.0" && -d "$SDK/platform-tools" ]]; then
  echo "SDK-Pakete vorhanden"
else
  yes | "$SDKM" --sdk_root="$SDK" --licenses > "$DL/lizenzen.log" 2>&1 || true
  "$SDKM" --sdk_root="$SDK" "${SDK_PAKETE[@]}"
fi
echo "Lizenzen: $(ls "$SDK/licenses" | tr '\n' ' ')"

# --- Gradle-Distribution (nur für 'gradle wrapper') ---
GRADLE_DIR="$ANDROID_WURZEL/gradle/gradle-$GRADLE_VERSION"
if [[ -x "$GRADLE_DIR/bin/gradle" ]]; then
  echo "Gradle $GRADLE_VERSION vorhanden"
else
  read -r url sha < <(laden gradle-info "$GRADLE_VERSION")
  laden holen "$url" "$DL/gradle-$GRADLE_VERSION-bin.zip" "$sha"
  mkdir -p "$ANDROID_WURZEL/gradle"
  unzip -q -o "$DL/gradle-$GRADLE_VERSION-bin.zip" -d "$ANDROID_WURZEL/gradle"
fi

# --- Keystore (außerhalb des Projektordners; Inhaber-Angabe über KS_DN, z. B. KS_DN="CN=Mein Name") ---
# Ein vorhandener Keystore wird nie überschrieben.
KS_DIR="$ANDROID_WURZEL/keystores"
KS="$KS_DIR/medi-tagebuch.jks"
KS_PROPS="$KS_DIR/medi-tagebuch.properties"
if [[ -f "$KS" && -f "$KS_PROPS" ]]; then
  echo "Keystore vorhanden: $KS"
else
  [[ -e "$KS" ]] && { echo "FEHLER: $KS existiert ohne Properties – nicht überschreiben, bitte prüfen."; exit 1; }
  mkdir -p "$KS_DIR"
  chmod 700 "$KS_DIR"
  MEDI_KS_PW="$(head -c 30 /dev/urandom | base64 | tr -d '/+=' | head -c 32)"
  export MEDI_KS_PW
  "$JDK/bin/keytool" -genkeypair -keystore "$KS" -storetype PKCS12 -alias medi-tagebuch \
    -keyalg RSA -keysize 4096 -validity 10000 -storepass:env MEDI_KS_PW -keypass:env MEDI_KS_PW \
    -dname "${KS_DN:-CN=Piekskalender}"
  umask 077
  printf 'storeFile=%s\nstorePassword=%s\nkeyAlias=medi-tagebuch\nkeyPassword=%s\n' "$KS" "$MEDI_KS_PW" "$MEDI_KS_PW" > "$KS_PROPS"
  chmod 600 "$KS" "$KS_PROPS"
  unset MEDI_KS_PW
  echo "Keystore angelegt: $KS (Zweitkopie sichern!)"
fi

echo "--- Einrichtung fertig ---"
ls "$SDK/platforms" "$SDK/build-tools"
