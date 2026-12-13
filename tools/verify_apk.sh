#!/usr/bin/env bash
set -euo pipefail

PROJECT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
APK_PATH="${1:-$PROJECT_DIR/app/build/outputs/apk/debug/app-debug.apk}"
SDK_ROOT="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}"
BUILD_TOOLS_VERSION="36.0.0"
EXPECTED_APPLICATION_ID="com.keydock.app"
EXPECTED_VERSION_CODE="8"
EXPECTED_VERSION_NAME="0.8.0"
EXPECTED_MIN_SDK="27"
EXPECTED_TARGET_SDK="36"

if [[ ! -s "$APK_PATH" ]]; then
  echo "ERROR: APK not found or empty: $APK_PATH" >&2
  exit 1
fi
if [[ -z "$SDK_ROOT" || ! -d "$SDK_ROOT" ]]; then
  echo "ERROR: ANDROID_SDK_ROOT or ANDROID_HOME must point to the Android SDK." >&2
  exit 1
fi

TOOLS_DIR="$SDK_ROOT/build-tools/$BUILD_TOOLS_VERSION"
AAPT="$TOOLS_DIR/aapt"
APKSIGNER="$TOOLS_DIR/apksigner"
ZIPALIGN="$TOOLS_DIR/zipalign"
for tool in "$AAPT" "$APKSIGNER" "$ZIPALIGN"; do
  if [[ ! -x "$tool" ]]; then
    echo "ERROR: Required Android build tool is missing or not executable: $tool" >&2
    exit 1
  fi
done

BADGING="$("$AAPT" dump badging "$APK_PATH")"
EXPECTED_PACKAGE_LINE="package: name='$EXPECTED_APPLICATION_ID' versionCode='$EXPECTED_VERSION_CODE' versionName='$EXPECTED_VERSION_NAME'"
if ! grep -Fq "$EXPECTED_PACKAGE_LINE" <<<"$BADGING"; then
  echo "ERROR: APK package/version metadata does not match KEYDOCK configuration." >&2
  grep '^package:' <<<"$BADGING" >&2 || true
  exit 1
fi
if ! grep -Fq "sdkVersion:'$EXPECTED_MIN_SDK'" <<<"$BADGING"; then
  echo "ERROR: APK minimum SDK is not $EXPECTED_MIN_SDK." >&2
  exit 1
fi
if ! grep -Fq "targetSdkVersion:'$EXPECTED_TARGET_SDK'" <<<"$BADGING"; then
  echo "ERROR: APK target SDK is not $EXPECTED_TARGET_SDK." >&2
  exit 1
fi

"$ZIPALIGN" -c -v 4 "$APK_PATH"
"$APKSIGNER" verify --verbose "$APK_PATH"

OUTPUT_DIR="$(dirname "$APK_PATH")"
APK_BYTES="$(wc -c < "$APK_PATH" | tr -d '[:space:]')"
APK_SHA256="$(sha256sum "$APK_PATH" | awk '{print $1}')"
BUILD_METADATA="$OUTPUT_DIR/BUILD-METADATA.txt"
{
  echo "KEYDOCK APK verification: PASS"
  echo "Application ID: $EXPECTED_APPLICATION_ID"
  echo "Version code: $EXPECTED_VERSION_CODE"
  echo "Version name: $EXPECTED_VERSION_NAME"
  echo "Minimum Android API: $EXPECTED_MIN_SDK"
  echo "Target Android API: $EXPECTED_TARGET_SDK"
  echo "Build Tools: $BUILD_TOOLS_VERSION"
  echo "APK bytes: $APK_BYTES"
  echo "APK SHA-256: $APK_SHA256"
  echo "APK path: $(basename "$APK_PATH")"
  echo "Signature verification: PASS"
  echo "ZIP alignment verification: PASS"
} | tee "$BUILD_METADATA"
sha256sum "$APK_PATH" > "$OUTPUT_DIR/SHA256SUMS.txt"
echo "Verified APK: $APK_PATH"
