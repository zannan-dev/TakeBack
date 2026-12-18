#!/usr/bin/env bash
# Build TakeBack APK: aapt2 -> javac -> d8 -> zipalign -> apksigner.
# Env overrides: JAVA_HOME, ANDROID_HOME, OUT, KEYSTORE.
set -euo pipefail
PROJECT="$(cd "$(dirname "$0")" && pwd)"
TOOLS="${TOOLS:-$HOME/workspace/tools}"
export JAVA_HOME="${JAVA_HOME:-$TOOLS/jdk}"
export PATH="$JAVA_HOME/bin:$PATH"
SDK="${ANDROID_HOME:-$TOOLS/android-sdk}"
BT="$SDK/build-tools/34.0.0"
ANDROID_JAR="$SDK/platforms/android-34/android.jar"
BUILD="$PROJECT/build"
OUT="${OUT:-$BUILD/TakeBack.apk}"
VERSION_CODE=24
VERSION_NAME=1.4.19
rm -rf "$BUILD/gen" "$BUILD/classes" "$BUILD/dex"
mkdir -p "$BUILD/gen" "$BUILD/classes" "$BUILD/dex" "$(dirname "$OUT")"
"$BT/aapt2" compile --dir "$PROJECT/res" -o "$BUILD/compiled.zip"
"$BT/aapt2" link -o "$BUILD/unsigned.apk" -I "$ANDROID_JAR" \
  --manifest "$PROJECT/AndroidManifest.xml" --java "$BUILD/gen" \
  --min-sdk-version 26 --target-sdk-version 34 \
  --version-code "$VERSION_CODE" --version-name "$VERSION_NAME" \
  "$BUILD/compiled.zip"
find "$PROJECT/src" "$BUILD/gen" -name '*.java' > "$BUILD/sources.txt"
javac -encoding UTF-8 -source 8 -target 8 -bootclasspath "$ANDROID_JAR" \
  -d "$BUILD/classes" @"$BUILD/sources.txt"
"$BT/d8" --lib "$ANDROID_JAR" --min-api 26 --output "$BUILD/dex" \
  $(find "$BUILD/classes" -name '*.class')
cp "$BUILD/unsigned.apk" "$BUILD/with-dex.apk"
(cd "$BUILD/dex" && zip -q "$BUILD/with-dex.apk" classes.dex)
"$BT/zipalign" -p -f 4 "$BUILD/with-dex.apk" "$BUILD/aligned.apk"
KEYSTORE="${KEYSTORE:-$HOME/workspace/android-todo/debug.keystore}"
if [ ! -f "$KEYSTORE" ]; then
  KEYSTORE="$BUILD/debug.keystore"
  keytool -genkeypair -keystore "$KEYSTORE" -storepass android \
    -keypass android -alias androiddebugkey -keyalg RSA -keysize 2048 \
    -validity 10000 -dname "CN=Android Debug,O=Android,C=US" >/dev/null 2>&1
fi
"$BT/apksigner" sign --ks "$KEYSTORE" --ks-pass pass:android \
  --key-pass pass:android --out "$OUT" "$BUILD/aligned.apk"
echo "=== Verify signature ==="
"$BT/apksigner" verify --verbose "$OUT"
echo "=== Package info ==="
"$BT/aapt2" dump badging "$OUT" | head -5
echo "=== APK ==="
ls -lh "$OUT"
