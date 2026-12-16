"""Check the companion toolchain against the pinned SDK without overwriting files."""
import os
from pathlib import Path
import re
import subprocess
import tomllib
from sdk_revision import read_revision

ROOT = Path(__file__).resolve().parents[1]
SDK = Path(os.environ.get("ESSENTIALS_DIR", ROOT.parent / "essentials"))
pin = read_revision()
actual = subprocess.check_output(["git", "-C", str(SDK), "rev-parse", "HEAD"], text=True).strip()
if actual != pin:
    raise SystemExit(f"SDK revision {actual} differs from reviewed pin {pin}")
local = tomllib.loads((ROOT / "gradle/libs.versions.toml").read_text())["versions"]
remote = tomllib.loads((SDK / "gradle/libs.versions.toml").read_text())["versions"]
differences = [f"{key}: {local.get(key)} != {remote.get(key)}"
               for key in ("agp", "kotlin", "composeBom", "activityCompose", "junit", "gson")
               if local.get(key) != remote.get(key)]
for key in ("compileSdk", "compileSdkMinor"):
    values = [re.search(rf"^\s*{key}\s*=\s*(\d+)\s*$", path.read_text(), re.M)
              for path in (ROOT / "app/build.gradle.kts", SDK / "island-sdk/build.gradle.kts",
                           SDK / "island-sdk-compose/build.gradle.kts")]
    if not all(values) or len({match[1] for match in values}) != 1:
        differences.append(f"{key} missing or inconsistent across app and SDK modules")
wrappers = [(path / "gradle/wrapper/gradle-wrapper.properties").read_text() for path in (ROOT, SDK)]
for key in ("distributionUrl", "distributionSha256Sum"):
    values = [re.search(rf"^{key}=(.+)$", wrapper, re.M) for wrapper in wrappers]
    if not all(values) or values[0][1] != values[1][1]:
        differences.append(f"Gradle {key} missing or inconsistent")
if differences:
    raise SystemExit("\n".join(differences))
print(f"Toolchain matches pinned SDK {pin}; no files changed")
