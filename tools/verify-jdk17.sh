#!/usr/bin/env bash
#
# Builds and tests the reactor on JDK 17, then scans the sources for any of the
# JDK 8-only APIs catalogued in docs/MIGRATION.md creeping back in. Used to keep
# docs/MIGRATION.md honest now that JDK 17 is the primary build.
#
set -uo pipefail

JDK17="${JDK17:-/usr/lib/jvm/java-17-openjdk-amd64}"
ROOT="$(cd "$(dirname "$0")/.." && pwd)"

if [ ! -x "$JDK17/bin/javac" ]; then
  echo "missing JDK at $JDK17 (override with JDK17=)" >&2
  exit 2
fi

echo "== JDK 17 build and tests =="
log="$(mktemp)"
if ! JAVA_HOME="$JDK17" mvn -f "$ROOT/pom.xml" clean install >"$log" 2>&1; then
  sed -i 's/\x1b\[[0-9;]*m//g' "$log"
  echo "JDK 17 build failed:"
  echo
  grep -E "^\[ERROR\]" "$log" | sed "s|$ROOT/||" | sort -u | head -50
  rm -f "$log"
  exit 1
fi
rm -f "$log"
echo "JDK 17 build and tests are green"

echo
echo "== removed / discouraged API scan =="
patterns=(
  'sun\.misc\.'
  'javax\.xml\.bind'
  'javax\.xml\.soap'
  'javax\.persistence'
  'javax\.servlet'
  'javax\.annotation\.(PostConstruct|PreDestroy)'
  'jdk\.nashorn|javax\.script'
  'Thread\.stop\(|\.stop\(\);'
  'org\.hibernate\.(Criteria|criterion)'
  'WebMvcConfigurerAdapter'
  'Runtime\.getRuntime\(\)\.exec\('
  'UseParNewGC|PermSize|Xbootclasspath'
)
status=0
for pattern in "${patterns[@]}"; do
  hits="$(grep -rEn "$pattern" "$ROOT" \
      --include='*.java' --include='*.xml' --include='*.properties' --include='*.sh' --include='*.yml' \
      --exclude-dir=target --exclude-dir=.git --exclude=verify-jdk17.sh)"
  if [ -n "$hits" ]; then
    echo "found '$pattern':"
    echo "$hits" | sed "s|$ROOT/||"
    status=1
  fi
done

if [ "$status" -eq 0 ]; then
  echo "no JDK 8-only APIs found"
fi
exit "$status"
