#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/.."
fail() { printf 'ERROR: %s\n' "$*" >&2; exit 1; }

source scripts/codex-env.sh
command -v python3 >/dev/null || fail "Install Python 3."
command -v git >/dev/null || fail "Install Git."
command -v java >/dev/null || fail "Install JDK 21 and set JAVA_HOME/PATH."
command -v javac >/dev/null || fail "Install JDK 21, not just a JRE."
java_version=$(javac -version 2>&1)
[[ "$java_version" =~ ^javac[[:space:]]21([.]|$) ]] || fail "JDK 21 required; found $java_version."
if [[ -n "${JAVA_HOME:-}" ]]; then
    [[ -x "$JAVA_HOME/bin/javac" ]] || fail "JAVA_HOME does not point to a JDK."
    home_version=$("$JAVA_HOME/bin/javac" -version 2>&1)
    [[ "$home_version" =~ ^javac[[:space:]]21([.]|$) ]] || fail "JAVA_HOME must point to JDK 21."
fi

bash scripts/verify.sh --check-kit
# Derive the compile platform from the app and sibling Island Kit sources.
platforms=$(python3 - <<'PY'
import re
from pathlib import Path
import os
kit = Path(os.environ.get("ISLAND_KIT_DIR", "../nesland-island-kit"))
platforms = set()
for file in (Path("app/build.gradle.kts"), kit / "island-sdk/build.gradle.kts", kit / "island-sdk-compose/build.gradle.kts", kit / "island-cards-core/build.gradle.kts"):
    text = file.read_text()
    major = re.search(r"^\s*compileSdk\s*=\s*(\d+)\s*$", text, re.M)
    minor = re.search(r"^\s*compileSdkMinor\s*=\s*(\d+)\s*$", text, re.M)
    if not major:
        raise SystemExit(f"Cannot determine compileSdk in {file}")
    version = major[1]
    if minor or int(version) >= 37:
        version += "." + (minor[1] if minor else "0")
    platforms.add(version)
print(*sorted(platforms))
PY
)
build_tools="${CODEX_ANDROID_BUILD_TOOLS:-36.0.0}"
packages=()
[[ -x "$ANDROID_HOME/platform-tools/adb" ]] || packages+=("platform-tools")
for platform in $platforms; do
    [[ -f "$ANDROID_HOME/platforms/android-$platform/android.jar" ]] || packages+=("platforms;android-$platform")
done
[[ -x "$ANDROID_HOME/build-tools/$build_tools/aapt2" ]] || packages+=("build-tools;$build_tools")
if (("${#packages[@]}" > 0)); then
    sdkmanager="${SDKMANAGER:-$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager}"
    if [[ -n "${SDKMANAGER:-}" && ! -x "$SDKMANAGER" ]]; then
        fail "SDKMANAGER must point to an executable Android SDK manager."
    fi
    if [[ ! -x "$sdkmanager" ]]; then
        sdkmanager=$(command -v sdkmanager) || fail "Install Android command-line tools."
    fi
    # Do not silently accept SDK licenses on behalf of the owner.
    "$sdkmanager" --sdk_root="$ANDROID_HOME" --install "${packages[@]}"
fi
[[ -f gradle/wrapper/gradle-wrapper.jar ]] || fail "Gradle wrapper JAR missing; restore it using the repository's documented CI procedure."
printf 'JDK: %s\nSDK: %s\nGradle cache: %s\n' "$java_version" "$ANDROID_HOME" "${GRADLE_USER_HOME:-$HOME/.gradle}"
printf 'Setup complete. Run phase-end verification only after the whole phase is implemented.\n'
