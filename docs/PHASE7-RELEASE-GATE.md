# KEYDOCK — Phase 7 release gate

## Purpose

Phase 7 strengthens the hosted build pipeline so a green Gradle task alone is not treated as an APK release. The CI run must also verify the produced APK's identity and install-time metadata.

## Added checks

- Confirm the APK exists and is non-empty.
- Verify package ID `com.keydock.app`.
- At Phase 7, verify version code `4` and version name `0.4.0-phase4`; Phase 8 now advances the release candidate to version code `8` and version name `0.8.0`.
- Verify minimum SDK API 27 (Android 8.1) and target SDK API 36.
- Run ZIP alignment verification with the pinned Android Build Tools.
- Verify APK signature with `apksigner`.
- Generate `BUILD-METADATA.txt` including byte size and SHA-256.
- Upload APK, metadata and checksum as the same GitHub Actions artifact.

## Validation performed in the source workspace

- Project/resource validation.
- Workflow YAML parse.
- Bash syntax validation for all build/publish/verification scripts.
- Release-gate script mock test against controlled fake Android SDK tools.
- ZIP archive integrity and SHA-256 calculation.

## Still outstanding

This workspace does not have Android SDK Platform 37, Android Build Tools 36.0.0, Gradle 9.6.0, or network DNS access for installing them. Therefore no real Gradle build, APK signature verification, emulator/device installation, or live GitHub/Render credential test has been performed here.

The GitHub connector visible in the assistant workspace is authenticated to a different account from the Termux account the user showed. The assistant has not created a repository or pushed source to either account. The user can run the included private-publish helper from their own Termux session after reviewing its target account and confirmation prompt.
