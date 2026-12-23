#!/data/data/ai.antigem/files/usr/bin/bash
set -e

PROJ="$(cd "$(dirname "$0")/.." && pwd)"
APP="$PROJ/standalone-apk"
SDK="$HOME/.android-sdk/platforms/android-34"
BUILD="$APP/build-manual"
KSTD="$PREFIX/opt/kotlin/lib/kotlin-stdlib.jar"
OUT_DIR="$PROJ/releases"
OUT="$OUT_DIR/LyiriChord.apk"

echo "==> clean"
rm -rf "$BUILD"
mkdir -p "$BUILD/classes" "$BUILD/dex" "$OUT_DIR"

echo "==> compile resources"
aapt2 compile --dir "$APP/res" -o "$BUILD/res.zip"

echo "==> link resources + assets (ChakmaTypo font + 12 offline songs + 190 manifest)"
aapt2 link -o "$BUILD/base.apk" \
    -I "$SDK/android.jar" \
    --manifest "$APP/AndroidManifest.xml" \
    -A "$PROJ/app/src/main/assets" \
    -R "$BUILD/res.zip" --auto-add-overlay \
    --min-sdk-version 26 --target-sdk-version 34 \
    --version-code 1 --version-name 1.0.0

echo "==> compile kotlin"
JAVA_OPTS="-Xmx768m -XX:+UseSerialGC" \
    kotlinc -classpath "$SDK/android.jar" -d "$BUILD/classes" "$APP/src/app/lyirichord"/*.kt

echo "==> dex"
jar cf "$BUILD/classes.jar" -C "$BUILD/classes" .
JAVA_TOOL_OPTIONS="-Xmx1100m -XX:+UseSerialGC" \
    d8 --release --lib "$SDK/android.jar" --min-api 26 --thread-count 2 \
    --output "$BUILD/dex" "$BUILD/classes.jar" "$KSTD"

echo "==> package classes.dex"
cd "$BUILD"
zip -j base.apk dex/classes.dex >/dev/null

echo "==> sign"
if [ ! -f "$APP/debug.keystore" ]; then
    keytool -genkeypair -keystore "$APP/debug.keystore" \
        -alias androiddebugkey -storepass android -keypass android \
        -dname "CN=LyiriChord Debug,O=LyiriChord,C=BD" \
        -keyalg RSA -keysize 2048 -validity 10000 -noprompt
fi

apksigner sign --ks "$APP/debug.keystore" \
    --ks-pass pass:android --key-pass pass:android \
    --out "$OUT" "$BUILD/base.apk"

echo "==> verify"
apksigner verify --print-certs "$OUT"
ls -lh "$OUT"
echo "DONE: $OUT"
