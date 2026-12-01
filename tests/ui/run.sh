#!/bin/bash
set -euo pipefail
mkdir -p proof
adb install -r app/out/app.apk
for config in phone tablet-portrait tablet-landscape; do
 case "$config" in
 phone) adb shell wm size 822x1782; adb shell wm density 320;;
 tablet-portrait) adb shell wm size 1600x2560; adb shell wm density 320;;
 tablet-landscape) adb shell wm size 2560x1600; adb shell wm density 320;;
 esac
 for lang in ar en; do
  adb shell am force-stop com.temzit.adan
  adb shell am instrument -w -e language "$lang" -e config "$config" com.temzit.adan/.UiProbe | tee "proof/$config-$lang.txt"
  grep -q 'PASS ' "proof/$config-$lang.txt"
 done
done
adb pull /sdcard/Android/data/com.temzit.adan/files/proof/ proof/screenshots
adb logcat -d -s AndroidRuntime:E > proof/crashes.txt
if grep -q 'FATAL EXCEPTION' proof/crashes.txt; then exit 1; fi
