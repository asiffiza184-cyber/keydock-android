# KEYDOCK — Phase 8 final acceptance

## Release candidate identity

- Application ID: `com.keydock.app`
- Version name: `0.8.0`
- Version code: `8`
- Minimum Android: API 27 (Android 8.1)
- Target Android: API 36
- Compile SDK: 37
- Build Tools: 36.0.0

## Hosted build

1. Extract the source and inspect the target GitHub account shown by `gh auth status`.
2. Run `./publish-private.sh` only after confirming it targets the intended account and a new private repository.
3. Open the repository Actions page and run **KEYDOCK Android Debug APK**.
4. Require a green workflow, not merely an uploaded artifact.
5. Download `KEYDOCK-debug-apk` and verify `BUILD-METADATA.txt` and `SHA256SUMS.txt` match the APK.

The workflow compiles the app but does not require or receive GitHub PATs or Render API keys. The workflow uses checkout v7, setup-java v6, setup-android v4, setup-gradle v6 and upload-artifact v7.

## Device installation

With Android Debug Bridge available and an authorized device connected:

```bash
./tools/device-smoke-test.sh app/build/outputs/apk/debug/app-debug.apk
```

The script installs and launches the APK. That confirms installation/launch only; it does not replace manual UI and functional testing.

## Manual acceptance checklist

- [ ] App launches on Android 8.1 (API 27) and a newer Android version.
- [ ] All eight main sections open and back navigation works.
- [ ] Add a GitHub credential, verify it, close/reopen the app, and confirm it remains saved.
- [ ] Confirm accessible GitHub repositories and profile details are shown accurately.
- [ ] Add a Render API key, verify authenticated user/workspace details, and confirm accessible resources.
- [ ] Confirm permission-limited responses are clearly marked rather than shown as empty success.
- [ ] Exercise search, pagination, refresh and JSON response viewing.
- [ ] Confirm response secrets and authorization headers remain masked.
- [ ] Confirm no provider credentials appear in logs, exports, crash reports or source files.
- [ ] Confirm the app remains usable offline with cached/local vault data.
- [ ] Confirm delete-from-vault does not claim to revoke the provider credential.
- [ ] Check clipboard behavior and screenshot blocking on the target device.

## Current workspace result

Offline source/resource checks and release-gate mock tests pass. A real Gradle build, real APK signature/metadata verification, physical-device installation and live provider credential testing are not executed in this workspace because Android SDK/Gradle are not installed and external package-host DNS resolution is unavailable. The connected GitHub integration account differs from the Termux CLI account previously shown, so no repository was created or pushed from this workspace.

**Release status: NOT YET ACCEPTED.** Mark Phase 8 complete only after the hosted build and device checklist pass.
