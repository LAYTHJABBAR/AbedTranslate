#!/usr/bin/env bash
# Manual Android build with ML Kit Translate (offline models).
# Gradle daemon cannot run in this sandbox (loopback blocked), so:
# AARs in libs/ (from Google Maven/Maven Central, see libs/deps.json)
# are extracted, manifests merged, resources linked with aapt2
# --extra-packages, classes dexed with d8, native .so packaged.
set -euo pipefail

APP_DIR="$(cd "$(dirname "$0")" && pwd)"
BUILD_ROOT="$HOME/workspace/android-build"
export JAVA_HOME="$BUILD_ROOT/jdk-17.0.21.1+2"
export PATH="$JAVA_HOME/bin:$PATH"
export JAVA_TOOL_OPTIONS="-Xmx768m"

SDK="$BUILD_ROOT/sdk"
BT="$SDK/build-tools/36.0.0"
ANDROID_JAR="$SDK/platforms/android-36/android.jar"
WORK="$APP_DIR/build"
OUT_APK="$APP_DIR/AbedTranslate.apk"
KEYSTORE="$APP_DIR/debug.keystore"
LIBS="$APP_DIR/libs"

rm -rf "$WORK"
mkdir -p "$WORK/classes" "$WORK/dex" "$WORK/gen" "$WORK/aar" "$WORK/assets" "$WORK/reszips"

echo "== extract AARs =="
AAR_DIRS=()
JARS=()
for aar in "$LIBS"/*.aar; do
    name="$(basename "$aar" .aar)"
    dir="$WORK/aar/$name"
    mkdir -p "$dir"
    (cd "$dir" && unzip -q -o "$aar")
    AAR_DIRS+=("$dir")
    [ -f "$dir/classes.jar" ] && JARS+=("$dir/classes.jar")
    for j in "$dir"/libs/*.jar; do [ -f "$j" ] && JARS+=("$j"); done
    if [ -d "$dir/assets" ]; then cp -r "$dir/assets/." "$WORK/assets/" 2>/dev/null || true; fi
done
for jar in "$LIBS"/*.jar; do JARS+=("$jar"); done
cp -r "$APP_DIR/assets/." "$WORK/assets/" 2>/dev/null || true
echo "jars: ${#JARS[@]}"

echo "== merge manifests =="
EXTRA_PKGS="$(python3 "$APP_DIR/merge_manifests.py" \
    "$APP_DIR/AndroidManifest.xml" "$WORK/AndroidManifest.xml" "${AAR_DIRS[@]}" \
    | sed 's/^extra-packages: //')"
echo "extra packages: $EXTRA_PKGS"

echo "== aapt2 compile =="
"$BT/aapt2" compile --dir "$APP_DIR/res" -o "$WORK/reszips/app.zip"
RES_ZIPS=("$WORK/reszips/app.zip")
for dir in "${AAR_DIRS[@]}"; do
    if [ -d "$dir/res" ] && [ -n "$(ls -A "$dir/res" 2>/dev/null)" ]; then
        z="$WORK/reszips/$(basename "$dir").zip"
        "$BT/aapt2" compile --dir "$dir/res" -o "$z"
        RES_ZIPS+=("$z")
    fi
done

echo "== aapt2 link =="
"$BT/aapt2" link -o "$WORK/unsigned.apk" \
    -I "$ANDROID_JAR" \
    --manifest "$WORK/AndroidManifest.xml" \
    --min-sdk-version 26 \
    --target-sdk-version 36 \
    --version-code 4 \
    --version-name "1.3" \
    --java "$WORK/gen" \
    --extra-packages "$EXTRA_PKGS" \
    --auto-add-overlay \
    -A "$WORK/assets" \
    "${RES_ZIPS[@]}"

echo "== javac =="
CP="$ANDROID_JAR"
for j in "${JARS[@]}"; do CP="$CP:$j"; done
find "$APP_DIR/src" "$WORK/gen" -name "*.java" > "$WORK/sources.txt"
javac -source 8 -target 8 -encoding UTF-8 \
    -classpath "$CP" \
    -d "$WORK/classes" \
    @"$WORK/sources.txt"

echo "== d8 =="
find "$WORK/classes" -name "*.class" > "$WORK/classes.txt"
"$BT/d8" --lib "$ANDROID_JAR" --min-api 26 \
    --output "$WORK/dex" \
    @"$WORK/classes.txt" "${JARS[@]}"
ls -la "$WORK/dex"

echo "== package =="
cp "$WORK/unsigned.apk" "$WORK/with-dex.apk"
(cd "$WORK/dex" && zip -q "$WORK/with-dex.apk" classes*.dex)
# native libs: arm only (Fold7 is arm64), stored uncompressed
mkdir -p "$WORK/native/lib"
for dir in "${AAR_DIRS[@]}"; do
    for abi in arm64-v8a; do
        if [ -d "$dir/jni/$abi" ]; then
            mkdir -p "$WORK/native/lib/$abi"
            cp "$dir/jni/$abi"/*.so "$WORK/native/lib/$abi/" 2>/dev/null || true
        fi
    done
done
# whisper.cpp offline speech JNI (prebuilt arm64, see native/CMakeLists.txt)
mkdir -p "$WORK/native/lib/arm64-v8a"
cp "$APP_DIR/native/prebuilt/arm64-v8a/libwhisper_jni.so" "$WORK/native/lib/arm64-v8a/"
(cd "$WORK/native" && zip -q -0 -r "$WORK/with-dex.apk" lib)

echo "== zipalign =="
"$BT/zipalign" -f -p 4 "$WORK/with-dex.apk" "$WORK/aligned.apk"

echo "== sign (same keystore as v1.0) =="
"$BT/apksigner" sign --ks "$KEYSTORE" --ks-pass pass:android \
    --key-pass pass:android --ks-key-alias androiddebugkey \
    --out "$OUT_APK" "$WORK/aligned.apk"

echo "== verify =="
"$BT/apksigner" verify --verbose "$OUT_APK"
"$BT/aapt2" dump badging "$OUT_APK" > "$WORK/badging.txt"
head -8 "$WORK/badging.txt"
ls -la "$OUT_APK"
mkdir -p "$HOME/workspace/your_files"
cp "$OUT_APK" "$HOME/workspace/your_files/AbedTranslate.apk"
ls -la "$HOME/workspace/your_files/AbedTranslate.apk"
echo "BUILD OK: $OUT_APK"
