#!/bin/bash
# Builds the APK and installs it on the connected phone.
#   bash build.sh            debug APK + install
#   bash build.sh release    release APK (debug-signed, for sideloading) + install
set -euo pipefail
cd "$(dirname "$0")"
export ANDROID_HOME="${ANDROID_HOME:-$HOME/Android/Sdk}"
GRADLE=$(ls -d "$HOME"/.gradle/wrapper/dists/gradle-9.7.1-bin/*/gradle-9.7.1 | head -1)/bin/gradle
TASK=assembleDebug; KIND=debug
[ "${1:-}" = release ] && TASK=assembleRelease && KIND=release
bash "$GRADLE" --no-daemon -q "$TASK"
APK="$HOME/.cache/istanbultrafik/app/outputs/apk/$KIND/app-$KIND.apk"
echo "$APK"
if adb get-state >/dev/null 2>&1; then adb install -r "$APK"; fi
