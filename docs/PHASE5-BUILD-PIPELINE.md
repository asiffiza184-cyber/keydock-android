# KEYDOCK — Build pipeline preparation

## What was added

- A GitHub Actions workflow at `.github/workflows/android-debug-apk.yml`.
- A hosted build guide at `docs/BUILD-VIA-GITHUB-ACTIONS.md`.
- Automatic source/resource validation before compilation.
- A debug APK build using the project's pinned Gradle and Android SDK toolchain.
- APK existence/signature checks and a SHA-256 checksum.
- Artifact upload with a 14-day retention period.

## Why this route

The current creation workspace contains JDK 21, but it has no Android SDK, no system Gradle, and no Gradle wrapper JAR. DNS resolution for the official Gradle distribution and Android SDK hosts also failed during this session. Therefore an actual APK cannot be produced or verified here.

The workflow moves the *build only* to a GitHub-hosted runner. It does not receive the app's GitHub PATs, Render API keys, or encrypted vault contents. Provider credentials must be added locally after installing the APK.

## What remains unverified

- Workflow has not yet been run on GitHub Actions.
- No APK exists in this delivery.
- No install/device test has been performed.
- No live provider token has been used for integration tests.

A green GitHub Actions run is required before calling the debug APK build successful. A separate device smoke test is still required after installation.
