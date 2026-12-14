#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/.."
fail() { printf 'ERROR: %s\n' "$*" >&2; exit 1; }

mode="${1:-full}"
if (( $# > 0 )); then shift; fi
case "$mode" in static|tests|full|--prepare-sdk) ;; *) fail "Usage: bash scripts/verify.sh [static|tests|full] [Gradle options]";; esac
if [[ "$mode" == "--prepare-sdk" ]]; then

# Read the same pinned revision as the documented build; never change a user's checkout.
pin=$(sed -nE 's/^git -C \.\.\/essentials checkout --detach ([0-9a-f]{40})[[:space:]]*$/\1/p' README.md)
[[ "$pin" =~ ^[0-9a-f]{40}$ ]] || fail "Could not read one SDK commit from README.md."
sdk_dir="${ESSENTIALS_DIR:-../essentials}"
if [[ ! -e "$sdk_dir" ]] && [[ "${1:-}" == "--prepare-sdk" ]]; then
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
    exit 0
fi
git diff --check
git diff --cached --check
python3 scripts/check_project.py
[[ "$mode" != "static" ]] || exit 0

# Read the same pinned revision as the documented build; never change a user's checkout.
pin=$(sed -nE 's/^git -C \.\.\/essentials checkout --detach ([0-9a-f]{40})[[:space:]]*$/\1/p' README.md)
[[ "$pin" =~ ^[0-9a-f]{40}$ ]] || fail "Could not read one SDK commit from README.md."
sdk_dir="${ESSENTIALS_DIR:-../essentials}"
if [[ ! -e "$sdk_dir" ]] && [[ "${1:-}" == "--prepare-sdk" ]]; then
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
export ANDROID_HOME="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}}"
export ANDROID_SDK_ROOT="$ANDROID_HOME"
tasks=(:app:testDebugUnitTest)
[[ "$mode" != "full" ]] || tasks+=(:app:assembleDebug)
bash gradlew --no-daemon "-PessentialsDir=$sdk_dir" "${tasks[@]}" "$@"
