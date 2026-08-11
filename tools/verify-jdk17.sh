#!/usr/bin/env bash
#
# Builds the reactor on JDK 8 (expected to pass) and on JDK 17 (expected to
# fail), and prints the JDK 17 failures grouped by file. Used to keep
# docs/MIGRATION.md honest.
#
set -uo pipefail

JDK8="${JDK8:-/usr/lib/jvm/java-8-openjdk-amd64}"
JDK17="${JDK17:-/usr/lib/jvm/java-17-openjdk-amd64}"
ROOT="$(cd "$(dirname "$0")/.." && pwd)"

for jdk in "$JDK8" "$JDK17"; do
  if [ ! -x "$jdk/bin/javac" ]; then
    echo "missing JDK at $jdk (override with JDK8= / JDK17=)" >&2
    exit 2
  fi
done

echo "== baseline: JDK 8 build and tests =="
if ! JAVA_HOME="$JDK8" mvn -q -f "$ROOT/pom.xml" clean install; then
  echo "the JDK 8 baseline is broken; fix that before looking at 17" >&2
  exit 1
fi
echo "JDK 8 baseline is green"

echo
echo "== target: JDK 17 compile =="
log="$(mktemp)"
JAVA_HOME="$JDK17" mvn -f "$ROOT/pom.xml" -DskipTests --fail-never clean compile >"$log" 2>&1

sed -i 's/\x1b\[[0-9;]*m//g' "$log"

if grep -q "COMPILATION ERROR" "$log"; then
  echo "JDK 17 compilation fails as expected:"
  echo
  grep -E "^\[ERROR\] .*\.java:\[" "$log" \
    | sed "s|$ROOT/||" \
    | sort -u
  echo
  echo "see docs/MIGRATION.md for the fix for each of these"
else
  echo "JDK 17 compiled cleanly - docs/MIGRATION.md section A is out of date"
fi
rm -f "$log"
