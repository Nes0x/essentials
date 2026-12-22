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
    tail -40 /tmp/emulator.log || true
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
pkg=com.sameerasw.essentials
timeout 60 adb install dist/app-debug.apk
# The smoke test checks app startup, not the Android permission dialog.
# Resolve only this permission before launch to avoid a splash-screen handoff.
timeout 10 adb shell pm grant "$pkg" android.permission.POST_NOTIFICATIONS
timeout 180 adb shell cmd package compile -m speed -f "$pkg" | grep -F Success
timeout 10 adb logcat -c
timeout 360 adb shell logcat -b system -b main -b crash -b events > /tmp/launch.log &
logger_pid=$!
start_result=$(timeout 30 adb shell am start -W -n "$pkg/.MainActivity")
printf '%s\n' "$start_result"
grep -Eq '^Status: ok[[:space:]]*$' <<< "$start_result"

failure='Process: (com[.]sameerasw[.]essentials|com[.]android[.]systemui),|ANR in .*com[.]sameerasw[.]essentials|am_anr.*com[.]sameerasw[.]essentials,'
focus='mCurrentFocus=.*com[.]sameerasw[.]essentials/.*MainActivity'
frames='Total frames rendered: [1-9][0-9]*'
ready=0
deadline=$((SECONDS + 60))
# Wait for a live, focused window with rendered frames without changing
# display geometry mid-launch. Two consecutive samples reject transient focus.
while (( SECONDS < deadline )); do
  kill -0 "$emulator_pid" "$logger_pid"
  if grep -E "$failure" /tmp/launch.log; then exit 1; fi
  if timeout 5 adb shell pidof "$pkg" > /dev/null &&
     timeout 5 adb shell dumpsys window > /tmp/windows.txt &&
     grep -Eq "$focus" /tmp/windows.txt &&
     timeout 5 adb shell dumpsys gfxinfo "$pkg" > /tmp/frames.txt &&
     grep -Eq "$frames" /tmp/frames.txt; then
    ready=$((ready + 1))
    if (( ready == 2 )); then
      if grep -E "$failure" /tmp/launch.log; then exit 1; fi
      grep -E "$focus" /tmp/windows.txt
      grep -E "$frames" /tmp/frames.txt
      break
    fi
  else
    ready=0
  fi
  sleep 2
done
if (( ready != 2 )); then
  echo "Essentials did not reach a stable, rendered foreground window." >&2
  exit 1
fi

# Exercise the enabled Brief settings route, not merely app startup.
# Seed only this disposable debug install to skip onboarding and change notes.
timeout 10 adb shell am force-stop "$pkg"
# UIAutomator waits for accessibility idle; infinite decorative animations and
# the first-run tour can prevent that even when the screen is healthy.
timeout 10 adb shell settings put global window_animation_scale 0
timeout 10 adb shell settings put global transition_animation_scale 0
timeout 10 adb shell settings put global animator_duration_scale 0
timeout 10 adb shell "run-as $pkg mkdir -p shared_prefs"
timeout 10 adb shell "run-as $pkg rm -f shared_prefs/essentials_prefs.xml.bak"
cat <<'XML' | timeout 10 adb shell -T "run-as $pkg sh -c 'cat > shared_prefs/essentials_prefs.xml'"
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
  <boolean name="onboarding_completed" value="true" />
  <int name="whats_new_last_shown_counter" value="2147483647" />
  <string name="tour_seen_steps">TOOLBAR,FEATURE_ITEM,SEARCH_FAB,BUG_REPORT_FAB,HELP_FAB,DESIGN_SWITCH</string>
  <boolean name="new_feature_glow" value="false" />
  <boolean name="animated_new_feature_glow" value="false" />
  <boolean name="island_brief_enabled" value="true" />
  <boolean name="island_brief_show_alarm" value="true" />
  <string name="island_brief_section_order">battery,live,calendar</string>
</map>
XML
start_result=$(timeout 30 adb shell am start -W -n "$pkg/.MainActivity" --es deep_link_uri 'essentials://open/island-brief')
printf '%s\n' "$start_result"
grep -Eq '^Status: ok[[:space:]]*$' <<< "$start_result"
# Both the route title and a newly-added switch must be present in the real UI.
# The smoke image is English; match the exact text rather than coordinates.
brief_ready=0
deadline=$((SECONDS + 100))
while (( SECONDS < deadline )); do
  kill -0 "$emulator_pid" "$logger_pid"
  if grep -E "$failure" /tmp/launch.log; then exit 1; fi
  if timeout 30 adb shell uiautomator dump /sdcard/brief-smoke.xml &&
     timeout 5 adb shell cat /sdcard/brief-smoke.xml > /tmp/brief-smoke.xml &&
     grep -Fq 'text="Daily overview"' /tmp/brief-smoke.xml &&
     grep -Fq 'text="Clock"' /tmp/brief-smoke.xml &&
     timeout 5 adb shell pidof "$pkg" > /dev/null; then
    brief_ready=1
    break
  fi
  sleep 2
done
if (( brief_ready != 1 )); then
  echo "Enabled Brief settings did not render the personalized header." >&2
  cat /tmp/brief-smoke.xml 2>/dev/null || true
  exit 1
fi
sleep 3
if grep -E "$failure" /tmp/launch.log; then exit 1; fi
timeout 5 adb shell pidof "$pkg" > /dev/null
timeout 5 adb shell dumpsys window > /tmp/windows.txt
grep -Eq "$focus" /tmp/windows.txt
echo 'Enabled Brief settings rendered successfully.'
