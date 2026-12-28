"""Read the canonical Island Kit pin without changing any checkout."""
from pathlib import Path
import re
import tomllib

ROOT = Path(__file__).resolve().parents[1]


def read_revision():
    data = tomllib.loads((ROOT / "config/island-kit.toml").read_text())
    revision = data.get("revision", "")
    if data.get("repository") != "Nes0x/nesland-island-kit" or not re.fullmatch(r"[a-f0-9]{40}", revision):
        raise SystemExit("Invalid Island Kit configuration")
    return revision


if __name__ == "__main__":
    print(read_revision())