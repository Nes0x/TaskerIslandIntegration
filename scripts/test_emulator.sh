#!/usr/bin/env bash
# Run only on a disposable Android emulator with the debug build installed.
set -euo pipefail
# Do not trace the disposable emulator's API token, even when invoked with bash -x.
set +x
pkg=pl.nes0x.taskerislandintergration
[[ "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" == 1 ]]
assert_screen() {
    local expected=$1
    for attempt in 1 2 3; do
        adb shell uiautomator dump /sdcard/screen.xml >/dev/null
        if adb exec-out cat /sdcard/screen.xml | grep -F "$expected" >/dev/null; then return; fi
        sleep 1
    done
    printf 'Expected screen text not found: %s\n' "$expected" >&2
    adb shell dumpsys activity activities | grep mResumedActivity || true
    adb logcat -d -b crash
    return 1
}
# Match the English UI on the default CI emulator, including the empty list.
screen_label() {
    python3 "$(dirname "${BASH_SOURCE[0]}")/emulator_ui_label.py" "$1"
}
empty_items_label=$(screen_label main_saved_items_empty)
one_item_label=$(screen_label saved_items_count)
event_label=$(screen_label plugin_event_type)
variables_label=$(screen_label plugin_task_variables)
start_editor() {
    adb shell am start -W -n "$pkg/.Edit$1" -a "$2"
    assert_screen "$3"
}
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
send_action=pl.nes0x.taskerislandintegration.SEND
initial_action=$send_action
# Only a pre-1.4.1 baseline needs the retired spelling to seed its saved entry.
if [[ -n "${1:-}" ]] && ! adb shell dumpsys package "$pkg" | grep -F "$send_action" >/dev/null; then
    initial_action="$pkg.SEND"
fi
adb shell am broadcast -n "$pkg/.SendReceiver" -a "$initial_action" --es key emulator --es text UnauthorizedSmokeTest
adb shell am start -W -n "$pkg/.MainActivity"
assert_screen "$empty_items_label"
# The rejected request initializes the token. run-as is available only in the debug APK.
token=$(adb exec-out run-as "$pkg" cat shared_prefs/island.xml | python3 -c 'import sys, xml.etree.ElementTree as ET; print(ET.parse(sys.stdin).find("./string[@name=\"token\"]").text)')
[[ "$token" =~ ^[A-Za-z0-9_-]{43}$ ]]
adb shell am broadcast -n "$pkg/.SendReceiver" -a "$initial_action" --es token "$token" --es key emulator --es text SmokeTest
adb shell am start -W -n "$pkg/.MainActivity"
assert_screen "$one_item_label"
assert_screen SmokeTest
# Optionally upgrade the installed baseline with a debug APK signed by the same key.
if [[ -n "${1:-}" ]]; then
    installed_version() {
        adb shell dumpsys package "$pkg" | awk -F= '/^[[:space:]]*versionName=/ && !seen++ { print $2 }' | tr -d '\r'
    }
    highlights_file="$(dirname "${BASH_SOURCE[0]}")/../app/src/main/java/pl/nes0x/taskerislandintegration/ui/WhatsNewState.kt"
    highlights_version=$(sed -nE 's/.*FIRST_NOTES_NAME = "([^"]+)".*/\1/p' "$highlights_file")
    before_version=$(installed_version)
    adb install -r "$1"
    adb shell am start -W -n "$pkg/.MainActivity"
    after_version=$(installed_version)
    if [[ "$after_version" == "$highlights_version" && "$after_version" != "$before_version" ]]; then
        assert_screen "$(screen_label whats_new_title)"
        adb shell input keyevent KEYCODE_BACK
    fi
    assert_screen SmokeTest
fi
adb shell am broadcast -n "$pkg/.SendReceiver" -a "$send_action" --es token "$token" --es key emulator --es action remove
unset token
adb shell am start -W -n "$pkg/.MainActivity"
assert_screen "$empty_items_label"

assert_editors() {
    local action=$1
    shift
    local found expected editor
    found=$(adb shell cmd package query-activities --components -a "$action" -p "$pkg" | tr -d '\r' | grep -F "$pkg/.Edit" | sort)
    expected=$(for editor in "$@"; do printf '%s/.Edit%s\n' "$pkg" "$editor"; done | sort)
    if [[ "$found" != "$expected" ]]; then
        printf 'Unexpected editors for %s\nExpected:\n%s\nFound:\n%s\n' "$action" "$expected" "$found" >&2
        return 1
    fi
    printf '%s\n' "$found"
}
assert_editors com.twofortyfouram.locale.intent.action.EDIT_SETTING IslandAction IslandQuery Json
assert_editors net.dinglisch.android.tasker.ACTION_EDIT_EVENT AnyEvent
assert_editors com.twofortyfouram.locale.intent.action.EDIT_CONDITION InstalledState ConnectedState ActiveState
# The retired ForkState remains explicitly addressable by old profiles, but is no longer discoverable.
start_editor ForkState com.twofortyfouram.locale.intent.action.EDIT_CONDITION "$(screen_label plugin_forkstate)"
start_editor IslandAction com.twofortyfouram.locale.intent.action.EDIT_SETTING "$(screen_label builder_next)"
start_editor IslandQuery com.twofortyfouram.locale.intent.action.EDIT_SETTING "$(screen_label plugin_query_prompt)"
start_editor AnyEvent net.dinglisch.android.tasker.ACTION_EDIT_EVENT "$event_label"
assert_screen "$variables_label"
start_editor ActiveState com.twofortyfouram.locale.intent.action.EDIT_CONDITION '%ti_active'
