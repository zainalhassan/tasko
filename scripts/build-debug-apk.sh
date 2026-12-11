#!/usr/bin/env bash
# Build the Tasko debug APK. Requires an Android SDK with platform android-35.
set -euo pipefail
root="$(cd "$(dirname "$0")/.." && pwd)"
sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
if [[ -z "$sdk" && -d "$HOME/Android/Sdk" ]]; then
  sdk="$HOME/Android/Sdk"
fi
if [[ -z "$sdk" || ! -d "$sdk" ]]; then
  echo "Android SDK not found. Install the command-line tools, then set ANDROID_HOME to the SDK root (platforms;android-35 and build-tools)." >&2
  exit 1
fi
printf 'sdk.dir=%s\n' "$sdk" > "$root/android/local.properties"
chmod +x "$root/android/gradlew"
(cd "$root/android" && ./gradlew assembleDebug)
echo "APK: $root/android/app/build/outputs/apk/debug/app-debug.apk"
