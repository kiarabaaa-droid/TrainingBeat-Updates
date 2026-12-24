#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
SDK="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}"
[[ -n "$SDK" ]] || { echo "Set ANDROID_SDK_ROOT"; exit 1; }
BT=${ANDROID_BUILD_TOOLS:-$(find "$SDK/build-tools" -mindepth 1 -maxdepth 1 -type d | sort -V | tail -1)}
JAR="$SDK/platforms/android-35/android.jar"
: "${KEYSTORE:?Set KEYSTORE to your Android signing keystore}"
: "${KEY_ALIAS:?Set KEY_ALIAS}"
: "${KEYSTORE_PASS:?Set KEYSTORE_PASS}"
KEY_PASS=${KEY_PASS:-$KEYSTORE_PASS}
export KEYSTORE_PASS KEY_PASS
VERSION=$(sed -n 's/.*android:versionName="\([^"]*\)".*/\1/p' app/src/main/AndroidManifest.xml | head -1)
[[ -n "$VERSION" ]] || { echo "Missing versionName"; exit 1; }
rm -rf build
mkdir -p build/{gen,classes,dex}
"$BT/aapt2" compile --dir app/src/main/res -o build/res.zip
"$BT/aapt2" link -o build/base.apk -I "$JAR" --manifest app/src/main/AndroidManifest.xml --java build/gen build/res.zip
find app/src/main/java build/gen -name '*.java' > build/sources.txt
if command -v javac >/dev/null; then JAVAC=(javac); else JAVAC=(java -m jdk.compiler/com.sun.tools.javac.Main); fi
"${JAVAC[@]}" -encoding UTF-8 -source 8 -target 8 -bootclasspath "$BT/core-lambda-stubs.jar:$JAR" -d build/classes @build/sources.txt
(cd build/classes && zip -q -r ../classes.jar .)
"$BT/d8" --lib "$JAR" --min-api 26 --output build/dex build/classes.jar
cp build/base.apk build/unsigned.apk
(cd build/dex && zip -q ../unsigned.apk classes.dex)
"$BT/zipalign" -f -p 4 build/unsigned.apk build/aligned.apk
"$BT/apksigner" sign --ks "$KEYSTORE" --ks-key-alias "$KEY_ALIAS" --ks-pass env:KEYSTORE_PASS --key-pass env:KEY_PASS --out "build/TrainingBeat-v$VERSION.apk" build/aligned.apk
"$BT/apksigner" verify --verbose "build/TrainingBeat-v$VERSION.apk"
