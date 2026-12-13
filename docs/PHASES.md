# KEYDOCK development phases

## Phase 1 — Foundation
- Native Kotlin / Jetpack Compose app shell, dark visual system and brand assets.
- Dashboard, Connections, Vault, Explorer, API Lab, Activity, Analytics and Settings navigation.
- AES-GCM encrypted local credential vault backed by Android Keystore.

## Phase 2 — Provider connections
- Multiple GitHub credentials and Render API keys.
- Real account / user verification through official APIs.
- Accessible repository, organization, workspace, service and project summaries.
- Verification status, permission hints and rate-limit details.

## Phase 3 — Resource Explorer and API Lab
- GitHub and Render read-only resource catalogues.
- Search, details, response JSON, bounded responses and pagination.
- Custom GET requests restricted to official provider API hosts.
- Session-based activity and analytics.

## Phase 4 — Release-readiness hardening
- Bounded API responses and sensitive-field redaction.
- Screenshot protection and sensitive clipboard metadata.
- Build script and Termux / Android Studio documentation.

## Phase 5 — Hosted build automation
- GitHub Actions debug APK workflow.
- SDK / JDK / Gradle provisioning.
- APK artifact and checksum upload.

## Phase 6 — CI workflow repair
- Corrected SDK package installation command.
- Added CI configuration, shell and YAML validation.

## Phase 7 — APK release gate
- Verifies package ID, version code/name, minSdk and targetSdk from the actual APK.
- Verifies ZIP alignment and APK signature using pinned Android Build Tools.
- Generates build metadata and SHA-256 for the downloaded artifact.

## Phase 8 — Final device acceptance (current release phase)
- Build release candidate `0.8.0` (version code 8) through the owner's private GitHub repository and download the verified APK artifact.
- Install on a real Android device and check launch, navigation, credential vault and permissions.
- Test GitHub and Render connections with the user's own credentials entered locally.
- Fix device/build/API issues and package final source, assets, verified APK and release notes.

## Release status

Phases 1–7 are source/configuration work and offline checks. Phase 8 source preparation is complete, but the app is not yet a verified APK release. Phase 8 still requires a real Android build runner and device test. No provider tokens are required by the build workflow, and none should be committed or supplied to the assistant.

## Non-goals for this version
- No backend, token relay or account synchronization service.
- No non-GET API operations (creating, updating, deploying, deleting, suspending or revoking).
- No automatic display of secret environment-variable values.
- No fictitious data or simulated connection states.
