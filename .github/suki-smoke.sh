#!/bin/bash
# Suki: opens an APK on the emulator and keeps what it logged, first as an update over the old release, then as a clean install.
pkg=com.sumizuri.app
open_app() {
  adb logcat -c
  adb shell monkey -p "$pkg" -c android.intent.category.LAUNCHER 1 > /dev/null
  sleep 40
  adb shell pidof "$pkg" > /dev/null && echo "RUNNING" || echo "NOT RUNNING"
  adb logcat -d -b crash
  adb logcat -d | grep -E "AndroidRuntime|FATAL|Sumizuri|sumizuri|E/" | tail -400
}
adb install old.apk
open_app > smoke-1-old.txt 2>&1
adb install -r new.apk
open_app > smoke-2-update.txt 2>&1
adb shell am force-stop "$pkg"
open_app > smoke-3-update-again.txt 2>&1
adb uninstall "$pkg"
adb install new.apk
open_app > smoke-4-clean.txt 2>&1
head -c 3000 smoke-2-update.txt
exit 0
