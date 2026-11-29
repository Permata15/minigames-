#!/bin/bash
# Putar 1 video per channel di emulator dan catat hasilnya dari log aplikasi.
adb logcat -c
mapfile -t LINES < vids.txt
for line in "${LINES[@]}"; do
  vid=${line%% *}
  case "$vid" in \#*|"") continue;; esac
  adb shell am start -n com.nschalzi.kids/.MainActivity --es open "player.html?v=$vid" </dev/null >/dev/null
  # Tunggu sampai video diputar (maks 45 detik) supaya cara cadangan sempat dicoba.
  for s in $(seq 1 45); do
    sleep 1
    if adb logcat -d -s NSK:I </dev/null | grep -q -E "playing vid=$vid|error code=web vid=$vid"; then break; fi
  done
done
adb exec-out screencap -p > play-last.png </dev/null
adb logcat -d -s NSK:I </dev/null > nsk.log
echo "===== HASIL PEMUTARAN ====="
ok=0; total=0
for line in "${LINES[@]}"; do
  vid=${line%% *}; name=${line#* }
  case "$vid" in \#*|"") continue;; esac
  total=$((total+1))
  ev=$(grep "vid=$vid" nsk.log | sed 's/.*NSK_EVT //' | tr '\n' ';')
  if grep -q "playing vid=$vid" nsk.log; then
    ok=$((ok+1)); echo "OK    $name ($vid) :: $ev"
  else
    echo "GAGAL $name ($vid) :: $ev"
  fi
done
echo "TOTAL: $ok / $total video berhasil diputar"
