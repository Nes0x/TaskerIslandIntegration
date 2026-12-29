#!/usr/bin/env bash
# Manual release gate. Run on a disposable GitHub runner only.
set -euo pipefail
pkg=$1
activity=$2
sdkmanager="$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager"
avdmanager="$ANDROID_HOME/cmdline-tools/latest/bin/avdmanager"
export PATH="$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$PATH"
sudo chown "$(id -un)" /dev/kvm
image='system-images;android-34;google_apis;x86_64'
"$sdkmanager" 'emulator' "$image"
export ANDROID_AVD_HOME="$HOME/.android/avd"
mkdir -p "$ANDROID_AVD_HOME"
printf 'no\n' | "$avdmanager" create avd --force -n release-smoke -k "$image" --device pixel_5 --path "$ANDROID_AVD_HOME/release-smoke.avd"
sed -i "/^disk.dataPartition.size/d" "$ANDROID_AVD_HOME/release-smoke.avd/config.ini"
echo "disk.dataPartition.size=2048M" >> "$ANDROID_AVD_HOME/release-smoke.avd/config.ini"
emulator -avd release-smoke -partition-size 2048 -no-window -no-snapshot -no-boot-anim -no-audio -gpu swiftshader_indirect > /tmp/release-emulator.log 2>&1 &
emulator_pid=$!
trap 'adb emu kill || true; tail -30 /tmp/release-emulator.log' EXIT
timeout 240 adb wait-for-device
for attempt in {1..80}; do
    kill -0 "$emulator_pid"
    if timeout 5 adb shell getprop sys.boot_completed | grep -q 1; then break; fi
    sleep 3
done
timeout 5 adb shell getprop sys.boot_completed | grep -q 1
[[ "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" == 1 ]]
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
adb install app/build/outputs/apk/debug/app-debug.apk
if [[ "$pkg" == 'pl.nes0x.taskerislandintergration' ]]; then
    bash scripts/test_emulator.sh
else
    adb logcat -c
    launch=$(timeout 60 adb shell am start -W -n "$pkg/$activity")
    printf '%s\n' "$launch"
    grep -Eq '^Status: ok[[:space:]]*$' <<< "$launch"
    for attempt in {1..20}; do
        if adb shell pidof "$pkg" >/dev/null && adb shell dumpsys window | grep -F "$pkg" | grep -q 'mCurrentFocus'; then break; fi
        sleep 3
    done
    adb shell pidof "$pkg" >/dev/null
    adb shell dumpsys window > /tmp/release-windows.txt
    grep 'mCurrentFocus' /tmp/release-windows.txt | grep -F "$pkg"
    adb logcat -d -b crash > /tmp/release-crashes.txt
    if grep -F "Process: $pkg," /tmp/release-crashes.txt; then exit 1; fi
fi
