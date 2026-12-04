#!/usr/bin/env bash
# Local checks without a device: tests, scripts, docs, build, built APK, whitespace. Exit 0 = all green.
set -uo pipefail
cd "$(dirname "$0")"
fail=0
step() { local name="$1"; shift; printf '%-40s' "$name"; local out; if out="$("$@" 2>&1)"; then echo OK; else echo FAIL; echo "$out" | tail -15 | sed 's/^/    /'; fail=1; fi; }
step "JVM tests (./test.sh)"              bash -c './test.sh 2>&1 | tail -3 | grep -q "^OK"'
step "script syntax (bash)"               bash -c 'for f in build.sh test.sh check.sh device-test.sh; do bash -n "$f" || exit 1; done'
step "device script: no blind clicks"     bash -c '
  # every KEYCODE_DPAD_CENTER must have a "precondition" marker within the 6 preceding lines
  awk "/KEYCODE_DPAD_CENTER/ { if (!ok) { print \"blind click, line \" NR; bad=1 } } /precondition/ { ok=1; last=NR } NR-last>6 { ok=0 } END { exit bad }" device-test.sh'
step "docs consistency"                   python3 -B -I tools/check_docs.py
step "build APK (./build.sh)"             bash -c './build.sh 2>&1 | tail -1 | grep -q "^OK:"'
step "built APK matches sources"          python3 -B -I tools/check_apk.py
if git rev-parse --git-dir >/dev/null 2>&1; then step "git diff --check" git diff --check; fi
find . -name __pycache__ -prune -exec rm -rf {} + 2>/dev/null
[ "$fail" = 0 ] && echo "=== check.sh: ALL GREEN ===" || echo "=== check.sh: FAILURES ==="
exit $fail
