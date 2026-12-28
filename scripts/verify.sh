#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/.."
fail() { printf 'ERROR: %s\n' "$*" >&2; exit 1; }

mode="${1:-full}"
if (( $# > 0 )); then shift; fi
case "$mode" in static|tests|full|--check-kit) ;; *) fail "Usage: bash scripts/verify.sh [static|tests|full|--check-kit] [Gradle options]";; esac
check_kit() {
    kit_dir="${ISLAND_KIT_DIR:-../nesland-island-kit}"
    [[ -d "$kit_dir/island-sdk" && -d "$kit_dir/island-sdk-compose" && -d "$kit_dir/island-cards-core" ]] ||
        fail "Missing sibling Island Kit checkout at $kit_dir. Set ISLAND_KIT_DIR; no repository will be cloned or modified."
    kit_dir=$(cd "$kit_dir" && pwd -P)
    ISLAND_KIT_DIR="$kit_dir" python3 scripts/sync_island_kit.py
}
if [[ "$mode" == "--check-kit" ]]; then
    source scripts/codex-env.sh
    check_kit
    exit 0
fi
git diff --check
git diff --cached --check
if [[ "$mode" == static ]]; then python3 scripts/check_project.py --app-only; else python3 scripts/check_project.py; fi
python3 scripts/check_release_hygiene.py
python3 -B -m unittest discover -s scripts
python3 -B -m unittest discover -s .github/scripts
[[ "$mode" != "static" ]] || exit 0
source scripts/codex-env.sh
check_kit
tasks=(:app:testDebugUnitTest)
[[ "$mode" != "full" ]] || tasks+=(:app:assembleDebug)
# Robolectric downloads Android artifacts in a separate JVM during tests.
if [[ -n "${CODEX_TEST_JAVA_OPTS:-}" && "${JAVA_TOOL_OPTIONS:-}" != *https.proxyHost=* ]]; then
    export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:-} $CODEX_TEST_JAVA_OPTS"
fi
bash gradlew --build-cache "-PislandKitDir=$kit_dir" "${tasks[@]}" "$@"
