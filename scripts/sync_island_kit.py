"""Verify the local Island Kit checkout against the reviewed source pin."""
import os
from pathlib import Path
import subprocess

from island_kit_revision import read_revision

ROOT = Path(__file__).resolve().parents[1]
KIT = Path(os.environ.get("ISLAND_KIT_DIR", ROOT.parent / "nesland-island-kit")).resolve()
pin = read_revision()
if not (KIT / ".git").exists() and not (KIT / ".git").is_file():
    raise SystemExit(f"Missing Island Kit Git checkout: {KIT}")
actual = subprocess.check_output(["git", "-C", str(KIT), "rev-parse", "HEAD"], text=True).strip()
if os.environ.get("ISLAND_KIT_REQUIRE_PIN") == "1":
    if actual != pin:
        raise SystemExit(f"Island Kit revision {actual} differs from reviewed pin {pin}")
    if subprocess.check_output(["git", "-C", str(KIT), "status", "--porcelain"], text=True).strip():
        raise SystemExit("Island Kit checkout has local changes; use the reviewed clean revision")
root_build = (KIT / "build.gradle.kts").read_text()
if 'val kitGroup = "pl.nes0x.islandkit"' not in root_build:
    raise SystemExit("Island Kit Maven group is not pl.nes0x.islandkit")
if 'val kitVersion = "1.0.0"' not in root_build:
    raise SystemExit("Pin the reviewed Island Kit 1.0.0 commit before building a release")
if not all((KIT / module).is_dir() for module in (
    "island-sdk", "island-sdk-compose", "island-cards-core", "island-cards-ui", "island-tasker-plugin",
)):
    raise SystemExit("Island Kit modules are incomplete")
print(f"Island Kit checkout {actual} verified at {KIT} (CI pin: {pin})")