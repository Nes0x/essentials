#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/.."
fail() { printf 'ERROR: %s\n' "$*" >&2; exit 1; }

mode="${1:-full}"
if (( $# > 0 )); then shift; fi
case "$mode" in static|tests|full) ;; *) fail "Usage: bash scripts/verify.sh [static|tests|full] [Gradle options]";; esac
git diff --check
git diff --cached --check
python3 scripts/check_fork.py
python3 scripts/check_release_hygiene.py
python3 scripts/validate_strings.py --strict
python3 -B -m unittest discover -s scripts
python3 -B -m unittest discover -s .github/scripts
[[ "$mode" != "static" ]] || exit 0
source scripts/codex-env.sh
tasks=(testDebugUnitTest)
[[ "$mode" != "full" ]] || tasks+=(:app:assembleDebug)
bash gradlew --no-daemon "${tasks[@]}" "$@"
