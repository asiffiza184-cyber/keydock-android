# KEYDOCK — Phase 6 CI workflow repair

## Repair completed

The Android SDK installation step in the GitHub Actions workflow previously used doubled shell line-continuation backslashes. Bash treated those as escaped literal backslashes rather than line continuations, so the `sdkmanager --install` invocation could fail. The workflow now uses one single-line `sdkmanager --install` command, avoiding shell continuation parsing altogether.

## Toolchain compatibility

- Android Gradle Plugin: 9.4.1
- Gradle: 9.6.0
- Compile SDK / platform: 37
- Android SDK Build Tools: 36.0.0
- JDK: 17
- Kotlin Compose compiler plugin: 2.5.0

The versions are pinned. The validation script checks that the local build script, CI workflow, and `compileSdk` agree.

## Verification performed here

- Offline project validation.
- Workflow structure and shell continuation checks.
- YAML parsing (when PyYAML is available in the build workspace).
- `bash -n` validation of the local build script.
- ZIP archive integrity.
- Optional private-publish helper refuses existing repositories/remotes and scans for common secret/configuration files before asking for explicit confirmation.

## Still required

This workspace has no Android SDK or Gradle installation, so no Android APK build or phone installation test has been performed. A successful GitHub Actions run is still required to produce a real APK artifact.
