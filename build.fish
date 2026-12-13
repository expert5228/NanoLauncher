#!/usr/bin/env fish

set -l PROJ_DIR /home/expert5/Projects/NanoLauncher
set -l SDK_DIR /home/expert5/android-sdk
cd $PROJ_DIR

set -l ANDROID_JAR (find "$SDK_DIR/platforms" -name "android.jar" 2>/dev/null | sort -V | tail -n 1)
set -l AAPT_BIN (find "$SDK_DIR/build-tools" -name "aapt" 2>/dev/null | sort -V | tail -n 1)
set -l BUILD_TOOLS (dirname "$AAPT_BIN")

if test -z "$ANDROID_JAR" -o -z "$BUILD_TOOLS"
    echo "❌ Не найден android.jar или build-tools внутри $SDK_DIR"
    exit 1
end

echo "✅ SDK: $ANDROID_JAR"
echo "✅ Build-Tools: $BUILD_TOOLS"

rm -rf build
mkdir -p build/classes build/dex build/gen

if test -d res
    "$BUILD_TOOLS/aapt" package -f -m -J build/gen -M AndroidManifest.xml -S res -I "$ANDROID_JAR"
    or exit 1
    javac -source 1.8 -target 1.8 -bootclasspath "$ANDROID_JAR" -d build/classes build/gen/org/expert5/nanolauncher/R.java src/org/expert5/nanolauncher/MainActivity.java
    or exit 1
else
    javac -source 1.8 -target 1.8 -bootclasspath "$ANDROID_JAR" -d build/classes src/org/expert5/nanolauncher/MainActivity.java
    or exit 1
end

if test -x "$BUILD_TOOLS/dx"
    "$BUILD_TOOLS/dx" --dex --output=build/dex/classes.dex build/classes
else
    "$BUILD_TOOLS/d8" --min-api 1 --output build/dex (find build/classes -name "*.class")
end
or exit 1

if test -d res
    "$BUILD_TOOLS/aapt" package -f -M AndroidManifest.xml -S res -I "$ANDROID_JAR" -F build/NanoLauncher.unaligned.apk
else
    "$BUILD_TOOLS/aapt" package -f -M AndroidManifest.xml -I "$ANDROID_JAR" -F build/NanoLauncher.unaligned.apk
end
or exit 1

cd build/dex
"$BUILD_TOOLS/aapt" add ../NanoLauncher.unaligned.apk classes.dex
cd $PROJ_DIR

"$BUILD_TOOLS/zipalign" -f 4 build/NanoLauncher.unaligned.apk build/NanoLauncher.aligned.apk

if not test -f debug.keystore
    keytool -genkeypair -v -keystore debug.keystore -storepass android -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US"
end

"$BUILD_TOOLS/apksigner" sign --ks debug.keystore --ks-pass pass:android --v1-signing-enabled true --v2-signing-enabled false --out build/NanoLauncher.apk build/NanoLauncher.aligned.apk
or exit 1

echo "🎉 Готово! Вес APK: "(du -h build/NanoLauncher.apk | cut -f1)
