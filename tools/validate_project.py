#!/usr/bin/env python3
"""Offline source/resource checks for KEYDOCK. Does not replace an Android build."""
from pathlib import Path
import re
import sys
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / "app"
JAVA = APP / "src/main/java/com/keydock/app"
checks: list[tuple[str, bool, str]] = []

def record(name: str, ok: bool, detail: str = "") -> None:
    checks.append((name, ok, detail))

manifest_path = APP / "src/main/AndroidManifest.xml"
try:
    manifest = ET.parse(manifest_path).getroot()
    android_ns = "{http://schemas.android.com/apk/res/android}"
    app = manifest.find("application")
    record("Android manifest XML", True)
    record("Backup disabled", app is not None and app.get(android_ns + "allowBackup") == "false")
    record("Cleartext traffic disabled", app is not None and app.get(android_ns + "usesCleartextTraffic") == "false")
    record("Internet permission present", any(node.get(android_ns + "name") == "android.permission.INTERNET" for node in manifest.findall("uses-permission")))
except Exception as exc:
    record("Android manifest XML", False, str(exc))

xml_files = list((APP / "src/main/res").rglob("*.xml"))
xml_ok = True
xml_error = ""
for path in xml_files:
    try:
        ET.parse(path)
    except Exception as exc:
        xml_ok = False
        xml_error = f"{path.relative_to(ROOT)}: {exc}"
        break
record(f"Android XML resources ({len(xml_files)})", xml_ok, xml_error)

svg_files = list((ROOT / "assets").rglob("*.svg"))
svg_ok = True
svg_error = ""
for path in svg_files:
    try:
        ET.parse(path)
    except Exception as exc:
        svg_ok = False
        svg_error = f"{path.relative_to(ROOT)}: {exc}"
        break
record(f"SVG assets ({len(svg_files)})", svg_ok, svg_error)

provider = (JAVA / "api/ProviderApiClient.kt").read_text()
explorer = (JAVA / "api/ApiExplorerClient.kt").read_text()
vault = (JAVA / "data/SecureVaultStore.kt").read_text()
main = (JAVA / "MainActivity.kt").read_text()
all_api = provider + "\n" + explorer
record("Provider API requests are GET-only", bool(re.search(r'requestMethod\s*=\s*"GET"', all_api)) and not re.search(r'requestMethod\s*=\s*"(?:POST|PUT|PATCH|DELETE)"', all_api))
record("Provider verification response cap", "MAX_BODY_BYTES = 2 * 1024 * 1024" in provider)
record("Explorer response cap", "MAX_BODY_BYTES = 2 * 1024 * 1024" in explorer)
record("Official API hosts pinned", "api.github.com" in explorer and "api.render.com/v1" in explorer)
record("Redirect following disabled", all_api.count("instanceFollowRedirects = false") >= 2)
record("Custom requests reject absolute URLs", 'path.startsWith("//")' in explorer and 'path.contains("://")' in explorer)
record("Non-JSON response hidden", "Non-JSON response hidden for safety" in explorer)
record("AES-GCM vault", 'Cipher.getInstance("AES/GCM/NoPadding")' in vault)
record("Android Keystore-backed key", 'KeyStore.getInstance("AndroidKeyStore")' in vault)
record("Screenshot protection", "FLAG_SECURE" in main)
record("Sensitive clipboard metadata", "EXTRA_IS_SENSITIVE" in main)
record("No Android Log calls in source", not any(re.search(r'\bLog\.[dv iwe]\s*\(', p.read_text()) for p in JAVA.rglob("*.kt")))

build = (APP / "build.gradle.kts").read_text()
record("Phase 8 release candidate version", 'versionCode = 8' in build and 'versionName = "0.8.0"' in build)
record("Android 8.1 minimum", "minSdk = 27" in build)

endpoints = len(re.findall(r'^\s*ApiEndpoint\(\"', explorer, re.MULTILINE))
record(f"Endpoint catalogue entries ({endpoints})", endpoints == 38)

workflow_path = ROOT / ".github/workflows/android-debug-apk.yml"
workflow = workflow_path.read_text(encoding="utf-8") if workflow_path.is_file() else ""
record("GitHub Actions build workflow", "assembleDebug" in workflow and "upload-artifact@v7" in workflow)
record("Current CI action versions", all(item in workflow for item in ("actions/checkout@v7", "actions/setup-java@v6", "android-actions/setup-android@v4", "gradle/actions/setup-gradle@v6")))
record("CI build does not require provider secrets", "GH_TOKEN" not in workflow and "RENDER_API_KEY" not in workflow)
record("Hosted build guide", (ROOT / "docs/BUILD-VIA-GITHUB-ACTIONS.md").is_file())
record("Build pipeline status documentation", (ROOT / "docs/PHASE5-BUILD-PIPELINE.md").is_file())
record("CI workflow repair documentation", (ROOT / "docs/PHASE6-CI-WORKFLOW-REPAIR.md").is_file())

# Keep SDK package installation on one line to avoid shell continuation errors.
install_line = next((line.strip() for line in workflow.splitlines() if "sdkmanager --install" in line), "")
record("CI SDK install command is a single valid line", install_line == 'sdkmanager --install "platform-tools" "platforms;android-37" "build-tools;36.0.0"')
record("CI installs SDK 37 and Build Tools 36", "platforms;android-37" in workflow and "build-tools;36.0.0" in workflow)

build_script = (ROOT / "build-debug.sh").read_text(encoding="utf-8")
record("Build Tools version aligned across local and CI", "build-tools/36.0.0" in build_script and "build-tools;36.0.0" in workflow)
record("Compile SDK matches installed platform", "compileSdk = 37" in build and "platforms;android-37" in workflow)
root_build = (ROOT / "build.gradle.kts").read_text(encoding="utf-8")
wrapper = (ROOT / "gradle/wrapper/gradle-wrapper.properties").read_text(encoding="utf-8")
record("Pinned AGP / Compose compiler versions", 'version "9.4.1"' in root_build and 'version "2.5.0"' in root_build)
record("Pinned compatible Gradle wrapper distribution", "gradle-9.6.0-bin.zip" in wrapper)
record("Pinned current Compose BOM", 'compose-bom:2026.12.00' in (ROOT / "app/build.gradle.kts").read_text(encoding="utf-8"))
record("CI JDK 17 setup", "java-version: '17'" in workflow)

release_gate = (ROOT / "tools/verify_apk.sh").read_text(encoding="utf-8")
record("APK release gate exists", (ROOT / "tools/verify_apk.sh").is_file())
record("APK release gate verifies package/version", all(token in release_gate for token in ("EXPECTED_APPLICATION_ID=\"com.keydock.app\"", "EXPECTED_VERSION_CODE=\"8\"", "EXPECTED_VERSION_NAME=\"0.8.0\"")))
record("APK release gate verifies SDK levels", "EXPECTED_MIN_SDK=\"27\"" in release_gate and "EXPECTED_TARGET_SDK=\"36\"" in release_gate)
record("APK release gate verifies alignment and signature", '"$ZIPALIGN" -c -v 4' in release_gate and '"$APKSIGNER" verify --verbose' in release_gate)
record("APK release gate writes metadata and checksum", 'BUILD-METADATA.txt' in release_gate and 'SHA256SUMS.txt' in release_gate)
record("CI runs release-gate mock tests", "tools/test_release_gate.py" in workflow)
record("CI uploads APK verification metadata", "BUILD-METADATA.txt" in workflow and "SHA256SUMS.txt" in workflow)
record("Release gate mock-test harness exists", (ROOT / "tools/test_release_gate.py").is_file())
record("Build instructions describe verified artifact", "BUILD-METADATA.txt" in (ROOT / "docs/BUILD-VIA-GITHUB-ACTIONS.md").read_text(encoding="utf-8"))
record("Phase 8 acceptance plan documented", "Phase 8 — Final device acceptance" in (ROOT / "docs/PHASES.md").read_text() and (ROOT / "docs/PHASE8-ACCEPTANCE.md").is_file())
record("Device install/launch smoke-test helper exists", (ROOT / "tools/device-smoke-test.sh").is_file() and "adb install -r" in (ROOT / "tools/device-smoke-test.sh").read_text())
record("Phase 8 version checked by APK release gate", 'EXPECTED_VERSION_CODE="8"' in release_gate and 'EXPECTED_VERSION_NAME="0.8.0"' in release_gate)

failed = [item for item in checks if not item[1]]
for name, ok, detail in checks:
    print(f"{'PASS' if ok else 'FAIL'}  {name}" + (f" — {detail}" if detail else ""))
print(f"\n{len(checks) - len(failed)}/{len(checks)} checks passed")
if failed:
    sys.exit(1)
