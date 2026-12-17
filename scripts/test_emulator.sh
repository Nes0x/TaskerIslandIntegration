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
# CI uses the emulator's default English locale. Read the labels from the
# same plural resource as MainActivity so copy changes do not break this test.
saved_items_label() {
    python3 - "$(dirname "${BASH_SOURCE[0]}")/../app/src/main/res/values/strings.xml" "$1" <<'PY'
import sys
import xml.etree.ElementTree as ET

count = int(sys.argv[2])
quantity = "one" if count == 1 else "other"
label = ET.parse(sys.argv[1]).find(
    f"./plurals[@name='saved_items_count']/item[@quantity='{quantity}']"
).text
print(label.replace("%1$d", str(count)))
PY
}
empty_items_label=$(saved_items_label 0)
one_item_label=$(saved_items_label 1)
event_label=$(python3 - "$(dirname "${BASH_SOURCE[0]}")/../app/src/main/res/values/strings.xml" <<'PY'
import sys
import xml.etree.ElementTree as ET
from xml.sax.saxutils import quoteattr

label = ET.parse(sys.argv[1]).findtext("./string[@name='plugin_event_type']")
if not label:
    sys.exit("Missing plugin_event_type")
print("text=" + quoteattr(label))
PY
)
start_editor() {
    adb shell am start -W -n "$pkg/.Edit$1" -a "$2"
    assert_screen "$3"
}
for pair in com.twofortyfouram.locale.intent.action.EDIT_SETTING:19 \
            net.dinglisch.android.tasker.ACTION_EDIT_EVENT:12 \
            com.twofortyfouram.locale.intent.action.EDIT_CONDITION:4; do
    editors=$(adb shell cmd package query-activities --components -a "${pair%:*}" -p "$pkg")
    echo "$editors"
    [[ $(grep -c '/.*Edit' <<<"$editors") == "${pair#*:}" ]]
    if [[ "${pair%:*}" == com.twofortyfouram.locale.intent.action.EDIT_SETTING ]]; then
        grep -Fx "$pkg/.EditIslandAction" <<<"$editors"
        grep -Fx "$pkg/.EditIslandQuery" <<<"$editors"
    fi
done
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
start_editor IslandAction com.twofortyfouram.locale.intent.action.EDIT_SETTING 'Next: options'
start_editor IslandQuery com.twofortyfouram.locale.intent.action.EDIT_SETTING 'What would you like to check?'
start_editor AnyEvent net.dinglisch.android.tasker.ACTION_EDIT_EVENT "$event_label"
start_editor Pill com.twofortyfouram.locale.intent.action.EDIT_SETTING 'Next: options'
start_editor Button net.dinglisch.android.tasker.ACTION_EDIT_EVENT '%ti_gesture'
start_editor ActiveState com.twofortyfouram.locale.intent.action.EDIT_CONDITION '%ti_active'
adb shell am broadcast -n "$pkg/.SendReceiver" -a "$pkg.SEND" --es key emulator --es text UnauthorizedSmokeTest
adb shell am start -W -n "$pkg/.MainActivity"
assert_screen "$empty_items_label"
# The rejected request initializes the token. run-as is available only in the debug APK.
token=$(adb exec-out run-as "$pkg" cat shared_prefs/island.xml | python3 -c 'import sys, xml.etree.ElementTree as ET; print(ET.parse(sys.stdin).find("./string[@name=\"token\"]").text)')
[[ "$token" =~ ^[A-Za-z0-9_-]{43}$ ]]
adb shell am broadcast -n "$pkg/.SendReceiver" -a "$pkg.SEND" --es token "$token" --es key emulator --es text SmokeTest
adb shell am start -W -n "$pkg/.MainActivity"
assert_screen "$one_item_label"
assert_screen SmokeTest
adb shell am broadcast -n "$pkg/.SendReceiver" -a "$pkg.SEND" --es token "$token" --es key emulator --es action remove
unset token
adb shell am start -W -n "$pkg/.MainActivity"
assert_screen "$empty_items_label"
