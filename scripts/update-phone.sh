#!/usr/bin/env bash
# Hot-update the phone in place: build the debug APK, back up the app's data,
# then install with `adb install -r`, which keeps files, SharedPreferences, and
# the saved server address. Never `adb uninstall` or `pm clear` — that wipes
# everything, and the outbox can hold changes the server has not seen yet.
#
# Usage: ./scripts/update-phone.sh [host:port]
#   defaults to $TASKO_DEVICE, then 192.168.4.57:45119
#
# Restore a backup (app force-stopped, same package installed):
#   adb push backups/tasko-phone-<stamp>.tar /data/local/tmp/tasko-restore.tar
#   adb shell am force-stop app.tasko
#   adb shell run-as app.tasko tar -xf /data/local/tmp/tasko-restore.tar
set -euo pipefail
root="$(cd "$(dirname "$0")/.." && pwd)"
device="${1:-${TASKO_DEVICE:-192.168.4.57:45119}}"
apk="$root/android/app/build/outputs/apk/debug/app-debug.apk"

adb connect "$device" >/dev/null
adb -s "$device" wait-for-device

if adb -s "$device" shell run-as app.tasko ls files >/dev/null 2>&1; then
  mkdir -p "$root/backups"
  out="$root/backups/tasko-phone-$(date +%Y%m%d-%H%M%S).tar"
  adb -s "$device" exec-out run-as app.tasko tar -cf - files shared_prefs >"$out"
  tar -tf "$out" >/dev/null
  echo "Backed up app data to $out"
fi

"$root/scripts/build-debug-apk.sh" >/dev/null
adb -s "$device" install -r "$apk"
adb -s "$device" shell dumpsys package app.tasko |
  grep -E "versionCode|versionName" | head -2
