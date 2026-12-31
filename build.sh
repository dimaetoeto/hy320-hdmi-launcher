#!/bin/bash
# Builds HDMI.apk without Gradle: aapt2, javac, d8, zipalign, apksigner.
# Needs JDK 17 and the Android SDK with platforms;android-30 and build-tools;34.0.0.
set -euo pipefail
cd "$(dirname "$0")"

SDK="${ANDROID_HOME:-/opt/homebrew/share/android-commandlinetools}"
if [ -z "${JAVA_HOME:-}" ] && [ -d /opt/homebrew/opt/openjdk@17 ]; then
  export JAVA_HOME=/opt/homebrew/opt/openjdk@17
fi
[ -n "${JAVA_HOME:-}" ] && export PATH="$JAVA_HOME/bin:$PATH"
BT="$SDK/build-tools/${BUILD_TOOLS:-34.0.0}"
JAR="$SDK/platforms/android-30/android.jar"
[ -f "$JAR" ] || { echo "android.jar not found: $JAR. Set ANDROID_HOME and install platforms;android-30" >&2; exit 1; }

rm -rf build && mkdir -p build/classes build/dex build/gen
"$BT/aapt2" compile --dir res -o build/res.zip
"$BT/aapt2" link -I "$JAR" --manifest AndroidManifest.xml --java build/gen -o build/unsigned.apk build/res.zip
javac -nowarn --release 8 -classpath "$JAR" -d build/classes src/local/hdmi/launch/*.java build/gen/local/hdmi/launch/R.java
"$BT/d8" --lib "$JAR" --min-api 21 --output build/dex build/classes/local/hdmi/launch/*.class
(cd build/dex && zip -q ../unsigned.apk classes.dex)
"$BT/zipalign" -f 4 build/unsigned.apk build/aligned.apk

# Your own signing key is created on the first build and stays on your machine (see .gitignore).
KEYSTORE="${KEYSTORE:-hdmi.keystore}"
PASS="${KEYSTORE_PASS:-hdmi-local}"
[ -f "$KEYSTORE" ] || keytool -genkeypair -keystore "$KEYSTORE" -alias hdmi -keyalg RSA -keysize 2048 \
  -validity 10000 -storepass "$PASS" -keypass "$PASS" -dname "CN=HDMI local" >/dev/null 2>&1
"$BT/apksigner" sign --ks "$KEYSTORE" --ks-pass "pass:$PASS" --out HDMI.apk build/aligned.apk
"$BT/apksigner" verify HDMI.apk && ls -l HDMI.apk
