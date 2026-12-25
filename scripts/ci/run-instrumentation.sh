#!/bin/sh
# Invoked as one file by android-emulator-runner. Its inline script runner
# executes each script line separately, so multi-line functions belong here.
set -eu

mkdir -p app/build/diagnostics

wait_for_android_services() {
  for attempt in $(seq 1 60); do
    state="$(adb get-state 2>/dev/null || true)"
    boot_completed="$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r' || true)"
    if [ "$state" = "device" ] &&
      [ "$boot_completed" = "1" ] &&
      adb shell cmd package list packages >/dev/null 2>&1 &&
      adb shell cmd activity get-current-user >/dev/null 2>&1; then
      echo "Android emulator and package/activity services are ready."
      return 0
    fi
    sleep 5
  done
  return 1
}

capture_emulator_diagnostics() {
  timeout 20s adb devices -l > app/build/diagnostics/adb-devices.txt 2>&1 || true
  timeout 20s adb shell getprop > app/build/diagnostics/emulator-properties.txt 2>&1 || true
  timeout 20s adb logcat -b all -d -v threadtime > app/build/diagnostics/emulator-logcat-health-gate.txt 2>&1 || true
}

if ! wait_for_android_services; then
  echo "Android services did not become ready; attempting one emulator reboot."
  adb reboot || true
  if ! wait_for_android_services; then
    echo "Android emulator remained unhealthy after one reboot."
    capture_emulator_diagnostics
    exit 1
  fi
fi

gradle :app:connectedDebugAndroidTest --no-daemon
