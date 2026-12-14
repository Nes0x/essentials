#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/.."
fail() { printf 'ERROR: %s\n' "$*" >&2; exit 1; }

mode="${1:-full}"
if (( $# > 0 )); then shift; fi
case "$mode" in static|tests|full|--prepare-sdk) ;; *) fail "Usage: bash scripts/verify.sh [static|tests|full] [Gradle options]";; esac
[[ "$mode" != "--prepare-sdk" ]] || fail "No external SDK checkout is required."
git diff --check
git diff --cached --check
python3 scripts/check_fork.py
python3 scripts/validate_strings.py --strict
[[ "$mode" != "static" ]] || exit 0
export ANDROID_HOME="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}}"
export ANDROID_SDK_ROOT="$ANDROID_HOME"
tasks=(testDebugUnitTest)
[[ "$mode" != "full" ]] || tasks+=(:app:assembleDebug)
bash gradlew --no-daemon "${tasks[@]}" "$@"
