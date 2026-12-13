# Building KEYDOCK from Termux

KEYDOCK is an Android Gradle project. A debug APK can be produced after installing a compatible JDK, Gradle and Android SDK. Building locally may require substantial free storage and memory.

## Required versions

- JDK 17 or newer
- Gradle 9.6.0
- Android SDK Platform 37
- Android SDK Build Tools 36.0.0
- Android Gradle Plugin 9.4.1 (downloaded by Gradle during sync/build)

## Recommended route

Open the `KEYDOCK-ANDROID` project folder in Android Studio, install the SDK Platform 37 and Build Tools 36.0.0 through SDK Manager, sync Gradle, then select **Build > Build Bundle(s) / APK(s) > Build APK(s)**.

## Command-line route

1. Install a JDK 17+ and Gradle 9.6.0.
2. Install Android command-line tools and SDK Platform 37 / Build Tools 36.0.0.
3. Set `ANDROID_HOME` or `ANDROID_SDK_ROOT` to the SDK directory.
4. Accept Android SDK licenses.
5. From the project directory run:

```bash
./build-debug.sh
```

The script checks its prerequisites, generates the Gradle wrapper, assembles the debug APK and verifies the APK signature when `apksigner` is available.

Expected output:

```text
app/build/outputs/apk/debug/app-debug.apk
```

On Android phones running Termux, a complete local Android SDK toolchain may not be supported by every device/OS build. The GitHub Actions route is the recommended build method when local Gradle/SDK binaries cannot run.

A debug APK is for personal testing. A separately signed release build should use a keystore that the owner controls and keeps private. Never put a signing keystore or its passwords in the source ZIP or chat.
