"""Skip a second SDK build only when both relevant Git trees match."""
from pathlib import Path
import subprocess
import sys

# Tasker includes these module directories, not the companion's Android app.
# Include companion toolchain inputs as a conservative extra check.
SDK_PATHS = (
    "island-sdk", "island-sdk-compose", "gradle", "gradle.properties",
    "settings.gradle", "settings.gradle.kts", "build.gradle", "build.gradle.kts",
    "buildSrc", "build-logic", "gradlew", "gradlew.bat",
)


def sdk_inputs_match(checkout, pinned, candidate="HEAD"):
    def git(*args):
        return subprocess.check_output(
            ["git", "-C", str(checkout), *args], stderr=subprocess.DEVNULL,
        )

    try:
        # Require both modules and known toolchain metadata at both revisions.
        for revision in (pinned, candidate):
            for path, kind in (
                ("island-sdk", b"tree"), ("island-sdk-compose", b"tree"),
                ("gradle/libs.versions.toml", b"blob"),
            ):
                if git("cat-file", "-t", f"{revision}:{path}").strip() != kind:
                    return False
        # A symlink/gitlink could pull build inputs from outside the compared paths.
        contents = [git("ls-tree", "-r", "-z", revision, "--", *SDK_PATHS)
                    for revision in (pinned, candidate)]
        return (contents[0] == contents[1] and
                not any(entry.startswith((b"120000 ", b"160000 ")) for entry in contents[0].split(b"\0")))
    except subprocess.CalledProcessError:
        # An unknown comparison must run the full compatibility checks.
        return False


if __name__ == "__main__":
    print(str(sdk_inputs_match(Path(sys.argv[1]), sys.argv[2])).lower())
