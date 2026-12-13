# Build KEYDOCK APK with GitHub Actions

This project includes `.github/workflows/android-debug-apk.yml` and targets release candidate `0.8.0` (version code 8). It builds a **debug APK** on a GitHub-hosted Ubuntu runner and uploads the APK as a workflow artifact. The workflow does not need your GitHub personal access token, Render API key, or any KEYDOCK credentials.

## 1. Create a private repository

Create a new empty **private** repository in your GitHub account. Do not add any provider tokens, signing passwords, or other secrets to the repository.

## 2. Upload the project files

Extract `KEYDOCK-ANDROID-SOURCE.zip`. Open the extracted `KEYDOCK-ANDROID` folder and upload/push the *contents of that folder* to the root of your new repository. The `.github/workflows/android-debug-apk.yml` file must end up at the repository path:

```text
.github/workflows/android-debug-apk.yml
```

The `app/`, `docs/`, `tools/`, `build.gradle.kts`, and `settings.gradle.kts` paths must also be at repository root.

### Optional: publish the extracted project from Termux

From inside the extracted `KEYDOCK-ANDROID` folder, after confirming `gh auth status` shows your intended personal account, run:

```bash
./publish-private.sh
```

The helper checks for common secret/configuration files, refuses to overwrite an existing repository or an existing `origin` remote, and requires you to type `YES`. It creates a **new private** repository named `keydock-android` under the account currently authenticated in GitHub CLI and pushes the project source. It does not need your provider tokens. If you prefer not to publish source to GitHub, use Android Studio on a computer with the Android SDK instead.

## 3. Start the build

A push to `main` or `master` starts the workflow automatically. You can also open the repository's **Actions** tab, choose **KEYDOCK Android Debug APK**, select **Run workflow**, and start it manually.

## 4. Download the APK

When the workflow finishes successfully:

1. Open the completed workflow run in the **Actions** tab.
2. Find **Artifacts** near the bottom of the run summary.
3. Download `KEYDOCK-debug-apk`.
4. Extract it to get `app-debug.apk`, `BUILD-METADATA.txt`, and `SHA256SUMS.txt`.

Only install the APK when the workflow reports success. A debug APK is intended for personal testing and is not a production/release-signed build.

## 5. Important security notes

- The workflow compiles the app only; it does not connect to GitHub API or Render API using your personal credentials.
- Never put GitHub PATs, Render API keys, vault exports, Android signing keys, or signing passwords into source files, workflow YAML, commits, or build logs.
- KEYDOCK provider credentials should be entered locally in the installed app.
- The build artifact is retained for 14 days by the workflow configuration.

## Toolchain used

- JDK 17
- Android Gradle Plugin 9.4.1
- Gradle 9.6.0
- Android SDK Platform 37
- Android SDK Build Tools 36.0.0

AGP 9.4 requires Gradle 9.6.0 or newer in its supported pairing and supports API 37. Confirm current compatibility in the official Android Gradle Plugin release documentation when upgrading this project.


## Release gate

The `tools/verify_apk.sh` script is run after `assembleDebug`. It fails the workflow if the application ID, version code/name, minSdk, targetSdk, ZIP alignment, or APK signature do not match the project configuration. It writes `BUILD-METADATA.txt` and `SHA256SUMS.txt` into the artifact directory. A successful release-gate check is not a substitute for installing the APK on a real device.

## Final device check

After downloading the artifact, connect an authorized Android device with ADB available and run `./tools/device-smoke-test.sh app/build/outputs/apk/debug/app-debug.apk` from the project root. Then complete the manual checklist in `docs/PHASE8-ACCEPTANCE.md`.
