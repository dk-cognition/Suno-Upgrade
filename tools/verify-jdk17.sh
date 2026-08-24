#!/usr/bin/env bash
#
# Runs the complete Suno Studio build and test suite on the JDK 17 baseline.
# JDK17 may be overridden for local or CI installations.
#
set -uo pipefail

JDK17="${JDK17:-/usr/lib/jvm/java-17-openjdk-amd64}"
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
LOG="$(mktemp)"
trap 'rm -f "$LOG"' EXIT

if [ ! -x "$JDK17/bin/javac" ] && [ -n "${JAVA_HOME:-}" ] \
        && [ -x "$JAVA_HOME/bin/javac" ]; then
  JDK17="$JAVA_HOME"
fi
if [ ! -x "$JDK17/bin/javac" ]; then
  echo "missing JDK 17 at $JDK17 (override with JDK17=)" >&2
  exit 2
fi

MVN="${MAVEN:-mvn}"
if ! command -v "$MVN" >/dev/null 2>&1 \
        && [ -x /home/ubuntu/tools/maven/bin/mvn ]; then
  MVN=/home/ubuntu/tools/maven/bin/mvn
fi
if ! command -v "$MVN" >/dev/null 2>&1 && [ ! -x "$MVN" ]; then
  echo "Maven executable not found: $MVN" >&2
  exit 2
fi

echo "== JDK 17 full build and tests =="
if JAVA_HOME="$JDK17" "$MVN" -B -f "$ROOT/pom.xml" clean install >"$LOG" 2>&1; then
  cat "$LOG"
  echo "JDK 17 full build and tests passed"
  exit 0
fi

sed -i 's/\x1b\[[0-9;]*m//g' "$LOG"
cat "$LOG"
echo
echo "JDK 17 validation failed"
if grep -qE "COMPILATION ERROR|Compilation failure" "$LOG"; then
  echo "Compilation errors by file:"
  errors="$(grep -E '^\[ERROR\].*\.java:\[[0-9]+,[0-9]+\]' "$LOG" \
    | sed "s|$ROOT/||" | sort -u)"
  if [ -n "$errors" ]; then
    printf '%s\n' "$errors"
  else
    grep '^\[ERROR\]' "$LOG" | tail -20
  fi
fi
exit 1
