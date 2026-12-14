#!/bin/sh
# Build app + instrumentation APK offline with JBR 17 and install both on emulator-5554.
set -e
cd "$(dirname "$0")/.."
export JAVA_HOME="C:/Users/KEVIN/.jdks/jbr-17.0.14"
./android/gradlew.bat -p android :pure:assembleDebug :pure:assembleDebugAndroidTest --offline --quiet 2>&1 | grep -v "SDK XML" || true
test -f android/pure/build/outputs/apk/debug/pure-debug.apk
ADB="$LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe"
"$ADB" -s emulator-5554 install -r -g android/pure/build/outputs/apk/debug/pure-debug.apk
"$ADB" -s emulator-5554 install -r -g android/pure/build/outputs/apk/androidTest/debug/pure-debug-androidTest.apk
sha256sum android/pure/build/outputs/apk/debug/pure-debug.apk
