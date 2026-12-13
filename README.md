# KEYDOCK Android — Phase 8 release-candidate source

KEYDOCK is a standalone Android app for managing personal GitHub tokens and Render API keys, browsing resources exposed by those credentials, and inspecting read-only API responses.

## Phase 8 release-candidate source

This archive contains the Phase 1 foundation, Phase 2 account connections, Phase 3 resource explorer / API Lab, Phase 4 release-readiness hardening, Phase 5 hosted build automation, Phase 6 CI workflow repair, and Phase 7 APK release-gate checks and Phase 8 final acceptance preparation:
- Kotlin + Jetpack Compose UI with Dashboard, Connections, Token Vault, Explorer, API Lab, Activity, Analytics and Settings.
- Multiple GitHub tokens and Render API keys stored in an AES-256-GCM encrypted local vault. The encryption key is held by Android Keystore.
- GitHub account verification, accessible repository and organization counts, classic OAuth scope header (when supplied), and core rate-limit information.
- Render authenticated-user information, accessible workspaces, services and projects with cursor pagination and permission-aware status.
- GitHub resource explorer: repositories, organizations, gists, user events, repository details, branches, commits, issues, pull requests, releases, deployments, Actions workflows/runs, tags, contributors and language totals.
- Render resource explorer: workspaces, services, projects, PostgreSQL, Key Value, environment-group metadata, workflows, service details, deployments, events, instances, custom domains, logs, CPU/memory/disk/HTTP metrics, workspace audit logs and maintenance records.
- Search within returned results, item detail expansion, formatted JSON, response-header summaries, response timing, cursor / Link pagination and CSV-to-clipboard export.
- API Lab custom GET requests. Custom requests are restricted to relative paths on the selected provider's official API host.
- Activity records for API requests and token checks during the current app session. Analytics reports only observed session requests and never invents provider totals.
- Known sensitive response fields are redacted in the response viewer. Render environment-variable endpoints are not included in the curated catalogue; custom responses mask variable values when they appear inside environment-variable objects.
- Original KEYDOCK vector branding and adaptive launcher icon.

**Important:** Phase 1–7 source and pipeline work is included, but no real user tokens were supplied to this build workspace and no full Android APK build/device test has been run. The app only reports resources that the selected credential can access. Some endpoints may return 403/404 or require additional scopes/workspace access. Explorer and API Lab issue GET requests only; write operations are not implemented in this phase.

## Phase 4 hardening

- Verification responses are capped at 2 MiB per request.
- GitHub pagination URLs are restricted to HTTPS on the official GitHub API host and default HTTPS port.
- Known credential, access-key, signing-key and secret JSON fields are masked.
- Non-JSON response bodies are hidden in the viewer.
- Screenshots and screen recording are blocked while KEYDOCK is open.
- Credential clipboard content is marked sensitive on Android 13+ and is cleared on a best-effort basis after 45 seconds.
- App version is `0.8.0` / version code `8` (Phase 8 release candidate).

## Project configuration

- Package: `com.keydock.app`
- Minimum Android: API 27 (Android 8.1)
- Compile SDK: 37
- Target SDK: 36
- JDK: 17 or newer
- Android Gradle Plugin: 9.4.1
- Gradle distribution: 9.6.0
- Kotlin Compose compiler plugin: 2.5.0
- Compose BOM: 2026.12.00

The project uses pinned dependency versions rather than dynamic `+` versions. AGP 9.4.1 requires Gradle 9.6.0 and supports API 37; Build Tools 36.0.0 is the matching AGP 9.4 default.

## Publish privately and build with GitHub Actions

From the extracted `KEYDOCK-ANDROID` directory, you may run `./publish-private.sh` to create a **new private** repository named `keydock-android` under the account currently authenticated in GitHub CLI. The script refuses to push if the repository already exists, an `origin` remote is present, or common secret/configuration files are detected. It asks you to type `YES` before creating the repository. It never asks for or embeds a GitHub PAT or Render API key.

After the push, inspect the run with `gh run list --repo YOUR_ACCOUNT/keydock-android`. Download the artifact after a successful build using `gh run download RUN_ID --repo YOUR_ACCOUNT/keydock-android -n KEYDOCK-debug-apk`.

## Build in Android Studio

1. Install a compatible Android Studio version and Android SDK Platform 37 / Build Tools.
2. Open the `KEYDOCK-ANDROID` folder as an existing project.
3. Let Gradle sync and download the pinned dependencies.
4. Select the `app` run configuration and build the debug APK.

APK output, after a successful build:

`app/build/outputs/apk/debug/app-debug.apk`

## Build with GitHub Actions (recommended when local Android SDK is unavailable)

The project includes `.github/workflows/android-debug-apk.yml`, which builds a debug APK and then verifies its package metadata, SDK levels, ZIP alignment and signature using `tools/verify_apk.sh`. Upload the contents of this project folder to the root of a private GitHub repository. Push to `main` / `master`, or run **Actions → KEYDOCK Android Debug APK → Run workflow**. On success, download the `KEYDOCK-debug-apk` artifact from the workflow run. CI compiles and verifies the APK but does not use or receive your GitHub PAT or Render API key. Full instructions: `docs/BUILD-VIA-GITHUB-ACTIONS.md`.

## Build from Termux or another shell

Install a JDK 17+ and Gradle 9.6.0 or a compatible Gradle installation. Install the Android SDK command-line tools and platform/build tools, then set `ANDROID_HOME` (or `ANDROID_SDK_ROOT`). Accept the SDK licenses.

From the project directory, use the checked-in prerequisite script:

```bash
./build-debug.sh
```

The script checks Java, Gradle, SDK Platform 37 and Build Tools 36.0.0, generates the Gradle wrapper, assembles the debug APK and verifies its signature when `apksigner` is available. See `docs/BUILD-ON-TERMUX.md` for details and `docs/BUILD-VIA-GITHUB-ACTIONS.md` for the hosted build route.

If using system Gradle directly:

```bash
gradle :app:assembleDebug
```

The wrapper is generated using the installed Gradle distribution; the checked-in wrapper properties pin the intended distribution. This source archive intentionally does not include a prebuilt APK because the creation workspace does not have an Android SDK or Gradle installation.

## Security notes

- Credentials are encrypted before being written to the app-private vault file.
- The AES key is generated inside Android Keystore and is not stored beside the encrypted vault.
- No KEYDOCK backend is used.
- Provider credentials are sent only in Authorization headers to the selected provider's official HTTPS API host.
- Provider requests use GET only, automatic redirects are disabled, cleartext traffic is disabled, and app backups are disabled.
- Custom API Lab requests accept relative paths only and are pinned to `api.github.com` or `api.render.com`; arbitrary external hosts are rejected.
- API response bodies are capped at 2 MB for display. Known credential fields and environment-variable values are redacted in the viewer.
- The curated catalogue intentionally does not include Render environment-variable retrieval endpoints.
- Copying a credential places it on the Android clipboard, marks the clip sensitive on Android 13+, and KEYDOCK attempts to clear it after 45 seconds. Android clipboard behavior may prevent clearing in some states, so this is best-effort.
- Android secure-window protection is enabled app-wide. Screenshots and screen recordings are blocked while KEYDOCK is open.
- Removing an entry from KEYDOCK does not revoke the remote credential.
- Activity history is session-only and never records secrets or Authorization headers.
- Device compromise, debugging/root access, compromised OS components, and clipboard consumers remain outside the guarantee of local encryption.

## Validation report

See `docs/PHASE4-RELEASE-REPORT.md`, `docs/PHASE6-CI-WORKFLOW-REPAIR.md`, `docs/PHASE7-RELEASE-GATE.md`, and `docs/PHASE8-ACCEPTANCE.md` for completed checks and remaining acceptance tests. The current Phase 8 workspace did not produce an APK: Gradle and Android SDK are unavailable here, and external package-host DNS resolution failed during the build attempt.

## Source layout

```text
KEYDOCK-ANDROID/
├── app/
│   └── src/main/
│       ├── java/com/keydock/app/
│       │   ├── MainActivity.kt
│       │   ├── ExplorerScreens.kt
│       │   ├── api/
│       │   │   ├── ProviderApiClient.kt
│       │   │   └── ApiExplorerClient.kt
│       │   └── data/
│       │       ├── Credential.kt
│       │       └── SecureVaultStore.kt
│       └── res/
├── assets/
│   ├── brand/
│   └── icons/
├── docs/
├── build.gradle.kts
└── settings.gradle.kts
```


## Phase 7 APK release gate

After Gradle assembles the APK, CI runs `tools/verify_apk.sh`. This checks package ID, version, minSdk, targetSdk, ZIP alignment and APK signature, then writes `BUILD-METADATA.txt` with file size and SHA-256. See `docs/PHASE7-RELEASE-GATE.md`.

## Phase 8 acceptance status

The Phase 8 release candidate is prepared, but is not a verified APK release. A hosted build must still run under the owner's GitHub account, the resulting APK must pass the real metadata/signature/alignment gate, and the app must be installed and tested on an Android device. GitHub and Render credentials must be entered locally by the owner; do not send them in chat or commit them to source control.
