#!/usr/bin/env python3
"""Exercise the APK verification script with controlled mock Android tools."""
from pathlib import Path
import os
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[1]
SCRIPT = ROOT / "tools" / "verify_apk.sh"


def write_executable(path: Path, content: str) -> None:
    path.write_text("#!/usr/bin/env bash\nset -euo pipefail\n" + content)
    path.chmod(0o755)


def main() -> int:
    with tempfile.TemporaryDirectory(prefix="keydock-release-gate-") as temp:
        root = Path(temp)
        sdk = root / "sdk"
        tools = sdk / "build-tools" / "36.0.0"
        tools.mkdir(parents=True)
        apk = root / "app-debug.apk"
        apk.write_bytes(b"KEYDOCK-MOCK-APK")

        write_executable(
            tools / "aapt",
            """if [[ \"$1 $2\" != \"dump badging\" ]]; then exit 2; fi
cat <<'BADGING'
package: name='com.keydock.app' versionCode='8' versionName='0.8.0' platformBuildVersionName='16' platformBuildVersionCode='36'
sdkVersion:'27'
targetSdkVersion:'36'
BADGING
""",
        )
        write_executable(tools / "zipalign", "echo 'Verification successful' >&2\n")
        write_executable(tools / "apksigner", "echo 'Verifies' >&2\n")

        env = os.environ.copy()
        env["ANDROID_SDK_ROOT"] = str(sdk)
        result = subprocess.run(
            ["bash", str(SCRIPT), str(apk)],
            env=env,
            text=True,
            capture_output=True,
            check=False,
        )
        if result.returncode != 0:
            print(result.stdout)
            print(result.stderr)
            raise SystemExit("FAIL: valid mocked APK was rejected")
        metadata = apk.parent / "BUILD-METADATA.txt"
        checksum = apk.parent / "SHA256SUMS.txt"
        if not metadata.is_file() or not checksum.is_file():
            raise SystemExit("FAIL: metadata/checksum output was not created")
        if "Application ID: com.keydock.app" not in metadata.read_text():
            raise SystemExit("FAIL: metadata is missing the application ID")
        if "APK SHA-256:" not in metadata.read_text():
            raise SystemExit("FAIL: metadata is missing the APK checksum")
        print("PASS: valid APK metadata, signature and alignment accepted with mock tools")
        print("PASS: build metadata and SHA-256 checksum generated")

        bad_aapt = tools / "aapt"
        bad_aapt.write_text(
            "#!/usr/bin/env bash\ncat <<'BADGING'\n"
            "package: name='wrong.package' versionCode='1' versionName='wrong'\n"
            "sdkVersion:'21'\ntargetSdkVersion:'21'\nBADGING\n"
        )
        bad_aapt.chmod(0o755)
        rejected = subprocess.run(
            ["bash", str(SCRIPT), str(apk)],
            env=env,
            text=True,
            capture_output=True,
            check=False,
        )
        if rejected.returncode == 0:
            raise SystemExit("FAIL: invalid package metadata was accepted")
        print("PASS: invalid package metadata rejected")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
