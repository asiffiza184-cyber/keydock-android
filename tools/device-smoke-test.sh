#!/usr/bin/env bash
set -euo pipefail

PROJECT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
APK_PATH="${1:-$PROJECT_DIR/app/build/outputs/apk/debug/app-debug.apk}"
PACKAGE_ID="com.keydock.app"

if ! command -v adb >/dev/null 2>&1; then
  echo "ERROR: adb is not installed or not on PATH." >&2
  exit 1
fi
if [[ ! -s "$APK_PATH" ]]; then
  echo "ERROR: APK not found or empty: $APK_PATH" >&2
  exit 1
fi

DEVICE_COUNT="$(adb devices | awk 'NR > 1 && $2 == "device" { count++ } END { print count + 0 }')"
if [[ "$DEVICE_COUNT" -lt 1 ]]; then
  echo "ERROR: No authorized Android device is connected to adb." >&2
  echo "Connect an Android device and authorize this computer, then retry." >&2
  exit 1
fi

echo "Installing KEYDOCK on the connected device..."
adb install -r "$APK_PATH"
echo "Checking installed package..."
adb shell pm path "$PACKAGE_ID"
echo "Launching KEYDOCK..."
adb shell monkey -p "$PACKAGE_ID" -c android.intent.category.LAUNCHER 1

echo
echo "Install and launch command completed."
echo "Manual checks still required: navigation, vault save/reopen, copy behavior,"
echo "GitHub verification, Render verification, pagination, errors and offline cache."
