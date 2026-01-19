---
description: Build and install the app on a connected Android device
---

Build the debug APK and install it on the connected Android device using adb.

Steps to execute:
1. Run `./gradlew assembleDebug` to build the debug APK
2. Run `~/Library/Android/sdk/platform-tools/adb install -r app/build/outputs/apk/debug/app-debug.apk` to install on the connected device

If the build fails, report the error. If adb fails (no device connected), suggest the user connect their phone with USB debugging enabled.
