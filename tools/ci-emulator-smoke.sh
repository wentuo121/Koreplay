#!/bin/bash
# 草稿：推到仓库 tools/ci-emulator-smoke.sh（等 Koh 点头）
set -x
mkdir -p ci-screenshots
APK=$(find app-mobile/build/outputs/apk -name '*.apk' | head -1)
adb install -r "$APK"
adb shell screenrecord --time-limit 55 /sdcard/feiplay-emulator.mp4 &
REC=$!
adb shell monkey -p com.koreplay.mobile.debug -c android.intent.category.LAUNCHER 1
sleep 15
shot() { adb exec-out screencap -p > "ci-screenshots/$1.png"; }
key() { adb shell input keyevent "$1"; sleep 2; }
# 遥控键码: UP=19 DOWN=20 LEFT=21 RIGHT=22 CENTER=23 BACK=4 MENU=82
shot 01-home
key 20; shot 02-down
key 22; shot 03-right
key 23; shot 04-center
key 4;  shot 05-back
key 82; shot 06-menu
sleep 3; adb shell pkill -INT screenrecord || true; sleep 3; adb pull /sdcard/feiplay-emulator.mp4 feiplay-emulator.mp4 || true
adb logcat -d > ci-logcat.txt
adb shell pidof com.koreplay.mobile.debug || echo "APP NOT RUNNING (crashed?)"
