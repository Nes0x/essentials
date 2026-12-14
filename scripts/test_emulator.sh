#!/usr/bin/env bash
set -euo pipefail
sudo chown "$(id -un)" /dev/kvm
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$PATH"
image='system-images;android-34;default;x86_64'
sdkmanager 'emulator' "$image"
export ANDROID_AVD_HOME="$HOME/.android/avd"
mkdir -p "$ANDROID_AVD_HOME"
avdmanager create avd --force -n integration -k "$image" --device pixel_5 --path "$ANDROID_AVD_HOME/integration.avd"
sed -i "/^disk.dataPartition.size/d" "$ANDROID_AVD_HOME/integration.avd/config.ini"
echo "disk.dataPartition.size=2048M" >> "$ANDROID_AVD_HOME/integration.avd/config.ini"
emulator -list-avds | grep -Fx integration
emulator -avd integration -partition-size 2048 -memory 4096 -cores 4 -no-window -no-snapshot -no-boot-anim -no-audio -gpu off -feature -Vulkan > /tmp/emulator.log 2>&1 &
emulator_pid=$!
cleanup_emulator() {
  if [[ "$?" != 0 ]]; then
    timeout 5 adb devices -l || true
    tail -40 /tmp/emulator.log
    grep -E 'ActivityTaskManager|AndroidRuntime|ActivityManager|MainActivity|FATAL|Fatal signal' /tmp/launch.log | tail -100 || true
  fi
  timeout 5 adb emu kill || true
}
trap cleanup_emulator EXIT
timeout 180 adb wait-for-device
for attempt in {1..60}; do
  kill -0 "$emulator_pid"
  if timeout 5 adb shell getprop sys.boot_completed | grep -q 1; then break; fi
  sleep 3
done
timeout 5 adb shell getprop sys.boot_completed | grep -q 1
timeout 10 adb shell input keyevent KEYCODE_WAKEUP
timeout 10 adb shell wm dismiss-keyguard
# Reduce software rendering load while preserving the phone layout.
timeout 10 adb shell wm size 720x1560
timeout 10 adb shell wm density 280
timeout 60 adb install dist/app-debug.apk
timeout 180 adb shell cmd package compile -m speed -f com.sameerasw.essentials | grep -F Success
sleep 15
timeout 10 adb logcat -c
timeout 240 adb shell logcat -b system -b main -b crash -b events > /tmp/launch.log &
logger_pid=$!
timeout 20 adb shell am start -n com.sameerasw.essentials/.MainActivity
failure='Process: com[.]sameerasw[.]essentials,|ANR in .*com[.]sameerasw[.]essentials|am_anr.*com[.]sameerasw[.]essentials,'
# The notification permission dialog can take focus before Android
# reports MainActivity as displayed. Dismiss it on this fresh AVD.
pkg=com.sameerasw.essentials
focus='mCurrentFocus=.*com[.]sameerasw[.]essentials/.*MainActivity'
for attempt in {1..30}; do
  kill -0 "$emulator_pid" "$logger_pid"
  if grep -Eq "$failure" /tmp/launch.log; then exit 1; fi
  if grep -q 'Displayed .*GrantPermissionsActivity' /tmp/launch.log; then
    timeout 15 adb shell dumpsys window > /tmp/windows.txt
    if grep -E 'mCurrentFocus=.*GrantPermissionsActivity' /tmp/windows.txt; then
      timeout 10 adb shell input keyevent KEYCODE_BACK
    fi
    break
  fi
  sleep 1
done
# Compose animations can keep UI Automator waiting for idle. Require
# a resumed app window and a frame rendered after the prompt instead.
timeout 20 adb shell dumpsys gfxinfo "$pkg" reset > /dev/null
timeout 15 adb shell wm size 720x1540
sleep 5
kill -0 "$logger_pid"
timeout 10 adb shell pidof "$pkg"
timeout 20 adb shell dumpsys window > /tmp/windows.txt
grep -E "$focus" /tmp/windows.txt
timeout 20 adb shell dumpsys gfxinfo "$pkg" > /tmp/frames.txt
grep -E 'Total frames rendered: [1-9][0-9]*' /tmp/frames.txt
if grep -E "$failure" /tmp/launch.log; then exit 1; fi
