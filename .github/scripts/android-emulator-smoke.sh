#!/usr/bin/env bash
set -Eeuo pipefail

DIAG="app/build/diagnostics"
mkdir -p "$DIAG"
phase="initialization"
trap 'rc=$?; echo "FAILURE phase=$phase exit_code=$rc line=${BASH_LINENO[0]:-unknown} command=${BASH_COMMAND}" | tee "$DIAG/failure-summary.txt"; adb logcat -d -v threadtime > "$DIAG/emulator-logcat.txt" 2>&1 || true; adb shell service check package > "$DIAG/package-manager-status.txt" 2>&1 || true; adb shell dumpsys activity activities > "$DIAG/activity-state.txt" 2>&1 || true; adb shell dumpsys package com.seemsfunny.applications > "$DIAG/app-package-state.txt" 2>&1 || true; adb shell getprop > "$DIAG/emulator-properties.txt" 2>&1 || true; find app/build/outputs app/build/test-results app/build/reports -type f 2>/dev/null | sort > "$DIAG/generated-files.txt" || true; exit "$rc"' ERR

phase="wait-for-device"
adb wait-for-device
booted=0
boot_state="unknown"
last_package_probe="not checked"
for attempt in $(seq 1 180); do
  boot_state="$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r' || true)"
  last_package_probe="$(adb shell cmd package list packages 2>&1 | tr -d '\r' || true)"
  if [ "$boot_state" = "1" ] && printf '%s\n' "$last_package_probe" | grep -q '^package:'; then
    booted=1
    break
  fi
  sleep 2
done
if [ "$booted" -ne 1 ]; then
  phase="emulator-package-manager-not-ready"
  printf 'Last boot state: %s\nLast package-manager probe:\n%s\n' "$boot_state" "$last_package_probe" > "$DIAG/boot-failure.txt"
  echo "Emulator boot did not complete or Package Manager did not return packages." >&2
  exit 20
fi

phase="configure-emulator"
adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0
adb shell settings put global animator_duration_scale 0
adb logcat -c

phase="gradle-connected-debug-android-test"
gradle --no-daemon --stacktrace --info :app:connectedDebugAndroidTest 2>&1 | tee "$DIAG/gradle-instrumentation.log"

phase="collect-success-diagnostics"
adb logcat -d -v threadtime > "$DIAG/emulator-logcat.txt" 2>&1 || true
echo "PASS: instrumentation smoke test completed." | tee "$DIAG/test-summary.txt"
trap - ERR
