#!/usr/bin/env bash
set -euo pipefail

PROJECT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$PROJECT_DIR"

GRADLE_VERSION="9.6.0"
SDK_ROOT="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
APK_PATH="$PROJECT_DIR/app/build/outputs/apk/debug/app-debug.apk"

if ! command -v java >/dev/null 2>&1; then
  echo "ERROR: Java 17+ is required. Install a JDK and set JAVA_HOME."
  exit 1
fi
JAVA_MAJOR="$(java -version 2>&1 | awk -F'[".]' '/version/ { print $2; exit }')"
if [[ -z "$JAVA_MAJOR" || "$JAVA_MAJOR" -lt 17 ]]; then
  echo "ERROR: Java 17 or newer is required. Detected: ${JAVA_MAJOR:-unknown}"
  exit 1
fi

if ! command -v gradle >/dev/null 2>&1; then
  echo "ERROR: System Gradle ${GRADLE_VERSION} is required to bootstrap the wrapper."
  echo "Open the project in a compatible Android Studio installation, or install Gradle ${GRADLE_VERSION}."
  exit 1
fi

if [[ -z "$SDK_ROOT" || ! -d "$SDK_ROOT" ]]; then
  echo "ERROR: Android SDK not found. Set ANDROID_HOME or ANDROID_SDK_ROOT."
  exit 1
fi
if [[ ! -d "$SDK_ROOT/platforms/android-37" ]]; then
  echo "ERROR: Android SDK Platform 37 is missing. Install it using SDK Manager."
  exit 1
fi
if [[ ! -d "$SDK_ROOT/build-tools/36.0.0" ]]; then
  echo "ERROR: Android Build Tools 36.0.0 are missing. Install them using SDK Manager."
  exit 1
fi

# Generate the wrapper from the pinned compatible Gradle distribution.
gradle --no-daemon wrapper --gradle-version "$GRADLE_VERSION" --distribution-type bin
chmod +x ./gradlew
./gradlew --no-daemon --stacktrace :app:assembleDebug

if [[ ! -s "$APK_PATH" ]]; then
  echo "ERROR: Gradle reported success but the expected APK was not found."
  exit 1
fi

if command -v apksigner >/dev/null 2>&1; then
  apksigner verify --verbose "$APK_PATH"
else
  echo "NOTE: apksigner was not found; APK signature verification was skipped."
fi

echo
echo "BUILD SUCCESSFUL"
echo "APK: $APK_PATH"
