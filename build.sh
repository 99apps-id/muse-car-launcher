#!/usr/bin/env bash
# Membangun MuseCarLauncher.apk tanpa Gradle:
# aapt2 (sumber daya) -> javac -> d8 (dex) -> zipalign -> apksigner.
set -euo pipefail
cd "$(dirname "$0")"

TOOLS="${ANDROID_TOOLS:-$HOME/android-tools}"
export JAVA_HOME="$TOOLS/jdk"
export PATH="$JAVA_HOME/bin:$PATH"
BT="$TOOLS/sdk/build-tools/34.0.0"
AJAR="$TOOLS/sdk/platforms/android-29/android.jar"
KS="${KEYSTORE:-$HOME/nesa-dev.keystore}"
KSPASS="${KEYSTORE_PASS:-change-me}"

mkdir -p build/gen build/classes build/dex

echo "[1/6] aapt2 compile"
"$BT/aapt2" compile --dir res -o build/res.zip

echo "[2/6] aapt2 link"
"$BT/aapt2" link -o build/app-unsigned.apk -I "$AJAR" \
  --manifest AndroidManifest.xml --java build/gen build/res.zip

echo "[3/6] javac"
find src build/gen -name '*.java' > build/sources.txt
javac -encoding UTF-8 -source 8 -target 8 -bootclasspath "$AJAR" -d build/classes @build/sources.txt

echo "[4/6] d8"
(cd build/classes && jar cf ../classes.jar .)
"$BT/d8" --min-api 26 --output build/dex build/classes.jar

echo "[5/6] kemas + zipalign"
cp build/app-unsigned.apk build/app.apk
(cd build/dex && zip -q ../app.apk classes.dex)
"$BT/zipalign" -f 4 build/app.apk build/app-aligned.apk

echo "[6/6] tanda tangan"
if [ ! -f "$KS" ]; then
  keytool -genkeypair -keystore "$KS" -alias muse -keyalg RSA -keysize 2048 \
    -validity 10000 -storepass "$KSPASS" -keypass "$KSPASS" \
    -dname "CN=Muse Dev, O=Naracitra, C=ID"
fi
"$BT/apksigner" sign --ks "$KS" --ks-pass "pass:$KSPASS" --key-pass "pass:$KSPASS" \
  --out build/MuseCarLauncher.apk build/app-aligned.apk
"$BT/apksigner" verify build/MuseCarLauncher.apk
ls -la build/MuseCarLauncher.apk
echo "BUILD_OK"
