# KEYDOCK Phase 4 — Release-readiness report

## Changes made

- Updated application version to `0.4.0-phase4` / version code `4`.
- Added a 2 MiB cap to provider verification responses to bound memory use.
- Restricted GitHub pagination links to HTTPS on `api.github.com` and the default HTTPS port.
- Expanded JSON response redaction to cover credential, access-key, signing-key, client-key and secret field names.
- Non-JSON response bodies are no longer displayed in the API viewer; safe status and response-header summaries remain visible.
- Enabled Android secure-window protection to block screenshots and screen recording while KEYDOCK is open.
- Marked copied credentials as sensitive on Android 13+ and retained best-effort clipboard clearing after 45 seconds.
- Added `adjustResize` to improve forms when the on-screen keyboard is open.
- Reworked the debug build script with explicit Java, Gradle, SDK Platform, Build Tools and APK checks.
- Added a repeatable offline source/resource validator and updated build / security documentation.

## Validation performed

- Offline source/resource validator: **21/21 checks passed**.
- `ProviderApiClient.kt`, `ApiExplorerClient.kt`, and `Credential.kt` compiled with Kotlin 1.9 against lightweight `org.json` API stubs: **PASS**. This validates syntax and the exercised stub signatures, not real Android runtime behavior or JSON parsing.
- `SecureVaultStore.kt` and `Credential.kt` compiled with Kotlin 1.9 against lightweight Android / JSON API stubs: **PASS**. This is not a substitute for the Android SDK build.
- Main Compose source checked for Kotlin parser diagnostics. No parser diagnostics were emitted; full symbol resolution was not possible without Android / Compose dependencies.
- Android XML resources and manifest parsed with an XML parser: **PASS**.
- SVG assets parsed with an XML parser: **PASS**.
- Static security checks for cleartext traffic, backup disablement, GET-only API methods, fixed provider origins, redirects disabled, response-size bounds and absence of token logging: **PASS by source inspection**.
- ZIP archive integrity: **PASS**.

## Not completed / not claimed

- Full Android Gradle build: **NOT RUN**. This workspace has no installed Gradle and no Android SDK. The build script stopped at its missing-Gradle prerequisite. A network probe for the official Gradle distribution also failed DNS resolution, so build tools could not be bootstrapped here.
- APK creation and APK signature verification: **NOT RUN**.
- Installation and runtime checks on a physical Android device: **NOT RUN**.
- Live GitHub and Render requests with the user's credentials: **NOT RUN**. No user secrets were supplied to this build workspace.
- Complete endpoint-by-endpoint integration testing: **NOT RUN**.

## Important security notes

- Keep credentials private. Never send a GitHub token or Render API key in chat or paste one into public issue logs.
- KEYDOCK uses local encryption, but a compromised/rooted device or a malicious clipboard consumer can still expose data.
- Screenshot protection applies to all app screens, not just the vault.
- Removing a saved credential from KEYDOCK does not revoke the credential at GitHub or Render.
- API Explorer and API Lab remain GET-only in this release candidate.

## Build automation added after Phase 4

- Added `.github/workflows/android-debug-apk.yml` to validate and compile a debug APK on a GitHub-hosted runner.
- Workflow uses JDK 17, Android SDK Platform 37, Build Tools 36.0.0 and Gradle 9.6.0.
- The workflow does not require provider credentials and uploads the APK plus SHA-256 checksum as a 14-day artifact.
- The workflow file is prepared but has not been executed from this workspace; therefore it does not mean an APK has already been built.
