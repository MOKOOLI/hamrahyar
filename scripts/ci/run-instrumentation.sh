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

recover_android_services() {
  echo "Attempting to reconnect to the existing emulator."
  adb reconnect offline >/dev/null 2>&1 || true
  if wait_for_android_services; then
    return 0
  fi

  echo "Android services are still unavailable; attempting one emulator reboot."
  adb reboot || true
  wait_for_android_services
}

if ! wait_for_android_services; then
  echo "Android services did not become ready during initial health check."
  if ! recover_android_services; then
    echo "Android emulator remained unhealthy after recovery."
    capture_emulator_diagnostics
    exit 1
  fi
fi

echo "Starting Android instrumentation tests."
test_log="app/build/diagnostics/gradle-instrumentation.log"
if gradle :app:connectedDebugAndroidTest --no-daemon > "$test_log" 2>&1; then
  cat "$test_log"
  exit 0
else
  test_exit_code=$?
  cat "$test_log"
fi

# A transient repository/metadata failure can affect plugin resolution in a
# fresh CI job. Refresh dependencies once only for this specific KSP failure;
# do not retry genuine compilation or instrumentation assertion failures.
if grep -q "com.google.devtools.ksp" "$test_log" &&
  grep -q "Plugin .* was not found\|could not resolve plugin artifact" "$test_log"; then
  echo "KSP plugin resolution failed; refreshing Gradle dependencies and retrying once."
  if gradle :app:connectedDebugAndroidTest --no-daemon --refresh-dependencies; then
    exit 0
  else
    test_exit_code=$?
  fi
fi

echo "Instrumentation command failed with exit code $test_exit_code."
capture_emulator_diagnostics

# Retry only when the emulator's package/activity services are actually down.
# A genuine test assertion failure on a healthy emulator must remain a failure.
if adb get-state >/dev/null 2>&1 &&
  adb shell cmd package list packages >/dev/null 2>&1 &&
  adb shell cmd activity get-current-user >/dev/null 2>&1; then
  echo "Emulator services are healthy; not retrying a likely test/code failure."
  exit "$test_exit_code"
fi

echo "Emulator services became unavailable during instrumentation; recovering once."
if ! recover_android_services; then
  echo "Emulator recovery failed; preserving the original instrumentation failure."
  capture_emulator_diagnostics
  exit "$test_exit_code"
fi

echo "Retrying instrumentation once after emulator recovery."
gradle :app:connectedDebugAndroidTest --no-daemon
