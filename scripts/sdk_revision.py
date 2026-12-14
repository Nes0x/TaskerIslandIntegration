"""Read the canonical, reviewed SDK pin without changing any checkout."""
from pathlib import Path
import re
import tomllib

ROOT = Path(__file__).resolve().parents[1]


def read_revision():
    data = tomllib.loads((ROOT / "config/essentials-sdk.toml").read_text())
    revision = data.get("revision", "")
    if data.get("repository") != "Nes0x/essentials" or not re.fullmatch(r"[a-f0-9]{40}", revision):
        raise SystemExit("Invalid Essentials SDK configuration")
    return revision


if __name__ == "__main__":
    print(read_revision())
