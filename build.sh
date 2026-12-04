#!/usr/bin/env bash
# Build without Gradle: aapt2 + javac + d8 + apksigner.
# Needs: JDK 8+ on PATH, an Android SDK ($ANDROID_HOME) with platforms/android-28 and build-tools ($BUILD_TOOLS, default 34.0.0).
set -euo pipefail
cd "$(dirname "$0")"
: "${ANDROID_HOME:?set ANDROID_HOME to an Android SDK with platforms/android-28 and build-tools/${BUILD_TOOLS:-34.0.0}}"
BT="$ANDROID_HOME/build-tools/${BUILD_TOOLS:-34.0.0}"; AJ="$ANDROID_HOME/platforms/android-28/android.jar"
[ -x "$BT/aapt2" ] && [ -f "$AJ" ] || { echo "missing $BT/aapt2 or $AJ"; exit 1; }
rm -rf out && mkdir -p out/cls out/gen .build
"$BT/aapt2" compile --dir res -o out/res.zip
"$BT/aapt2" link -o out/base.apk -I "$AJ" --manifest AndroidManifest.xml --java out/gen out/res.zip
javac -encoding UTF-8 -source 8 -target 8 -cp "$AJ" -d out/cls $(find src out/gen -name '*.java') 2>&1 | grep -v '^warning\|^Note\|^[0-9]* warning' || true
"$BT/d8" --min-api 21 --lib "$AJ" --output out $(find out/cls -name '*.class')
cp out/base.apk out/app.apk && (cd out && zip -q app.apk classes.dex)
# Debug signing key, generated once and kept out of git (.build/). Not for distribution.
KS=".build/debug.keystore"
[ -f "$KS" ] || keytool -genkeypair -keystore "$KS" -storepass android -keypass android -alias k -dname "CN=adbwifi debug" -keyalg RSA -keysize 2048 -validity 9125 >/dev/null 2>&1
"$BT/apksigner" sign --ks "$KS" --ks-pass pass:android --out adbwifi-control.apk out/app.apk
echo "OK: $PWD/adbwifi-control.apk"
