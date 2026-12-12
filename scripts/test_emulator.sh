#!/usr/bin/env bash
# Run only on a disposable Android emulator with the debug build installed.
set -euo pipefail
pkg=pl.nes0x.taskerislandintergration
[[ "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" == 1 ]]
assert_screen() {
    local expected=$1
    for attempt in 1 2 3; do
        adb shell uiautomator dump /sdcard/screen.xml >/dev/null
        if adb exec-out cat /sdcard/screen.xml | grep -F "$expected" >/dev/null; then return; fi
        sleep 1
    done
    adb shell dumpsys activity activities | grep mResumedActivity || true
    adb logcat -d -b crash
    return 1
}
start_editor() {
    adb shell am start -W -n "$pkg/.Edit$1" -a "$2"
    assert_screen "$3"
}
for pair in com.twofortyfouram.locale.intent.action.EDIT_SETTING:17 \
            net.dinglisch.android.tasker.ACTION_EDIT_EVENT:12 \
            com.twofortyfouram.locale.intent.action.EDIT_CONDITION:4; do
    editors=$(adb shell cmd package query-activities --components -a "${pair%:*}" -p "$pkg")
    echo "$editors"
    [[ $(grep -c '/.*Edit' <<<"$editors") == "${pair#*:}" ]]
done
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
start_editor Pill com.twofortyfouram.locale.intent.action.EDIT_SETTING 'Next: options'
start_editor Button net.dinglisch.android.tasker.ACTION_EDIT_EVENT '%ti_gesture'
start_editor ActiveState com.twofortyfouram.locale.intent.action.EDIT_CONDITION '%ti_active'
adb shell am broadcast -n "$pkg/.SendReceiver" -a "$pkg.SEND" --es key emulator --es text SmokeTest
adb shell am start -W -n "$pkg/.MainActivity"
assert_screen SmokeTest
adb shell am broadcast -n "$pkg/.SendReceiver" -a "$pkg.SEND" --es key emulator --es action remove
adb shell am start -W -n "$pkg/.MainActivity"
assert_screen 'Saved items (0)'
