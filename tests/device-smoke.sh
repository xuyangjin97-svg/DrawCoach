#!/usr/bin/env bash
set -euo pipefail
mkdir -p device-evidence
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb logcat -c
adb shell am start -W -n com.drawcoach.coach/.MainActivity | tee device-evidence/launch.txt
grep -q 'Status: ok' device-evidence/launch.txt
adb shell uiautomator dump /sdcard/drawcoach-ui.xml
adb pull /sdcard/drawcoach-ui.xml device-evidence/ui.xml
grep -q 'DrawCoach' device-evidence/ui.xml
adb shell pidof com.drawcoach.coach | tee device-evidence/pid.txt
adb shell screencap -p /sdcard/drawcoach.png
adb pull /sdcard/drawcoach.png device-evidence/launcher.png
adb logcat -d -b crash > device-evidence/crash.txt
if grep -q 'com.drawcoach.coach' device-evidence/crash.txt; then cat device-evidence/crash.txt; exit 1; fi
adb shell am force-stop com.drawcoach.coach
printf 'PASS APK installation and launcher smoke test on emulator\n'
