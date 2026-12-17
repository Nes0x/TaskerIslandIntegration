#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/.."
fail() { printf 'ERROR: %s\n' "$*" >&2; exit 1; }

mode="${1:-full}"
if (( $# > 0 )); then shift; fi
case "$mode" in static|tests|full|--prepare-sdk) ;; *) fail "Usage: bash scripts/verify.sh [static|tests|full|--prepare-sdk] [Gradle options]";; esac
prepare_sdk() {
    # Use the canonical SDK revision; never change a user's checkout.
    pin=$(python3 scripts/sdk_revision.py)
    sdk_dir="${ESSENTIALS_DIR:-../essentials}"
    if [[ ! -e "$sdk_dir" ]] && [[ "$mode" == "--prepare-sdk" ]]; then
        git clone --no-checkout https://github.com/Nes0x/essentials.git "$sdk_dir"
        git -C "$sdk_dir" checkout --detach "$pin"
    fi
    [[ -d "$sdk_dir/island-sdk" && -d "$sdk_dir/island-sdk-compose" ]] ||
        fail "Missing SDK modules in $sdk_dir. Run bash scripts/setup.sh or set ESSENTIALS_DIR."
    actual=$(git -C "$sdk_dir" rev-parse HEAD)
    [[ "$actual" == "$pin" ]] ||
        fail "SDK checkout $sdk_dir is at $actual; expected $pin. Use a separate pinned checkout (ESSENTIALS_DIR); no existing checkout was modified."
    [[ -z "$(git -C "$sdk_dir" status --porcelain -- island-sdk island-sdk-compose)" ]] ||
        fail "SDK modules contain local changes; use an unmodified pinned checkout."
    sdk_dir=$(cd "$sdk_dir" && pwd -P)
}
if [[ "$mode" == "--prepare-sdk" ]]; then
    source scripts/codex-env.sh
    prepare_sdk
    exit 0
fi
git diff --check
git diff --cached --check
python3 scripts/check_project.py
python3 scripts/check_release_hygiene.py
python3 -B -m unittest discover -s scripts
python3 -B -m unittest discover -s .github/scripts
[[ "$mode" != "static" ]] || exit 0
source scripts/codex-env.sh
prepare_sdk
ESSENTIALS_DIR="$sdk_dir" python3 scripts/sync_essentials.py
tasks=(:app:testDebugUnitTest)
[[ "$mode" != "full" ]] || tasks+=(:app:assembleDebug)
# Robolectric downloads Android artifacts in a separate JVM during tests.
if [[ -n "${CODEX_TEST_JAVA_OPTS:-}" && "${JAVA_TOOL_OPTIONS:-}" != *https.proxyHost=* ]]; then
    export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:-} $CODEX_TEST_JAVA_OPTS"
fi
bash gradlew --no-daemon "-PessentialsDir=$sdk_dir" "${tasks[@]}" "$@"
