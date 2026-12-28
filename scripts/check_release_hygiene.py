"""Check the Gradle distribution pin and scan source files for credentials.

This is a pattern-based scan of source files, not a proof of absence of secrets.
Only filenames and rule names are printed, never matching secret values.
"""
from pathlib import Path
import re
import subprocess
import sys

root = Path(__file__).resolve().parents[1]
wrapper = (root / "gradle/wrapper/gradle-wrapper.properties").read_text()
if not (re.search(r"^distributionUrl=https\\?://\S+$", wrapper, re.M)
        and re.search(r"^distributionSha256Sum=[a-f0-9]{64}$", wrapper, re.M)):
    sys.exit("Gradle wrapper requires an HTTPS distribution URL and SHA-256")

paths = subprocess.check_output(["git", "ls-files", "--cached", "--others", "--exclude-standard", "-z"], cwd=root).decode().split("\0")
patterns = {
    "private key PEM": rb"-----BEGIN (?:RSA |EC |OPENSSH |ENCRYPTED |DSA )?PRIVATE KEY-----",
    "GitHub token": rb"(?:gh[pousr]_[A-Za-z0-9]{30,}|github_pat_[A-Za-z0-9_]{40,})",
    "AWS access key": rb"(?:AKIA|ASIA)[A-Z0-9]{16}",
    "Google API key": rb"AIza[0-9A-Za-z_-]{35}",
}
blocked = {".jks", ".keystore", ".p12", ".pfx", ".pem", ".key"}
errors = []
for name in filter(None, paths):
    path = root / name
    if not path.is_file():
        continue
    if path.suffix.lower() in blocked or path.name in {
        "ANDROID_RELEASE_KEYSTORE_BASE64.txt", "ANDROID_RELEASE_KEYSTORE_PASSWORD.txt",
        "ESSENTIALS_RELEASE_KEYSTORE_BASE64.txt", "ESSENTIALS_RELEASE_KEYSTORE_PASSWORD.txt", ".env"
    }:
        errors.append((name, "private credential file"))
        continue
    if path.resolve() == Path(__file__).resolve():
        continue
    with path.open("rb") as stream:
        head = stream.read(4096)
        if b"\x00" in head:
            continue
        data = head + stream.read()
    for label, pattern in patterns.items():
        if re.search(pattern, data):
            errors.append((name, label))
if errors:
    for name, label in errors:
        print(f"{label}: {name}", file=sys.stderr)
    sys.exit(1)
print(f"Pattern-based credential scan passed for {len(list(filter(None, paths)))} source paths")
