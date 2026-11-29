#!/bin/bash
# Putar 1 video per channel di emulator dan catat hasilnya dari log aplikasi.
adb logcat -c
while read -r vid name; do
  case "$vid" in \#*|"") continue;; esac
  adb shell am start -n com.nschalzi.kids/.MainActivity --es open "player.html?v=$vid" >/dev/null
  sleep 22
done < vids.txt
adb exec-out screencap -p > play-last.png
adb logcat -d -s NSK:I > nsk.log
echo "===== HASIL PEMUTARAN ====="
while read -r vid name; do
  case "$vid" in \#*|"") continue;; esac
  if grep -q "playing vid=$vid" nsk.log; then
    h=$(grep "playing vid=$vid" nsk.log | head -1 | sed 's/.*host=//')
    echo "OK    $name ($vid) host=$h"
  else
    e=$(grep "vid=$vid" nsk.log | grep -E "error|stall" | tr '\n' ' ' | sed 's/.*NSK_EVT//')
    echo "GAGAL $name ($vid) $e"
  fi
done < vids.txt
