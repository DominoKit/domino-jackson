#!/usr/bin/env bash
# Copyright © 2019 Dominokit
#
# Licensed under the Apache License, Version 2.0 (the "License");
# you may not use this file except in compliance with the License.
# You may obtain a copy of the License at
#
#     http://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing, software
# distributed under the License is distributed on an "AS IS" BASIS,
# WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
# See the License for the specific language governing permissions and
# limitations under the License.

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_ROOT="$(cd "$SCRIPT_DIR/.." && pwd)"
REPORT_ROOT="$PROJECT_ROOT/target/performance-reports"
RUN_ID="$(date '+%Y%m%d-%H%M%S')-$$"
JMH_JAR="$PROJECT_ROOT/domino-jackson-benchmarks-jvm/target/benchmarks.jar"
GWT_MODULE_TARGET="$PROJECT_ROOT/domino-jackson-benchmarks/target"
SIZES=1000,10000
WARMUPS=""
ITERATIONS=""

invalid_settings() {
  echo "Usage: $0 [--run-id UUID] [--sizes 1000,10000,20000] [--warmups 1..10] [--iterations 1..20]" >&2
  exit 2
}

while (( $# > 0 )); do
  (( $# >= 2 )) || invalid_settings
  case "$1" in
    --run-id)
      [[ "$2" =~ ^[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}$ ]] || invalid_settings
      RUN_ID="$2"
      ;;
    --sizes)
      [[ "$2" =~ ^(1000|10000|20000)(,(1000|10000|20000))*$ ]] || invalid_settings
      SIZES="$2"
      ;;
    --warmups)
      [[ "$2" =~ ^([1-9]|10)$ ]] || invalid_settings
      WARMUPS="$2"
      ;;
    --iterations)
      [[ "$2" =~ ^([1-9]|1[0-9]|20)$ ]] || invalid_settings
      ITERATIONS="$2"
      ;;
    *) invalid_settings ;;
  esac
  shift 2
done

stage() {
  printf 'DASHBOARD_STAGE=%s\n' "$1"
}

REPORT_DIR="$REPORT_ROOT/$RUN_ID"
if [[ -L "$PROJECT_ROOT/target" || -L "$REPORT_ROOT" || -L "$REPORT_DIR" ]]; then
  echo "The report directories must not be symbolic links" >&2
  exit 1
fi

mkdir -p "$REPORT_DIR"

echo "Reports will be written to: $REPORT_DIR"
stage build
echo "Building the JVM benchmark jar and optimized GWT browser bundle..."
(cd "$PROJECT_ROOT" && mvn -pl domino-jackson-benchmarks-jvm -am -DskipTests package) \
  2>&1 | tee "$REPORT_DIR/build.log"

stage jvm
echo "Running all JMH scenarios (selected list sizes and both benchmark modes)..."
JMH_OPTIONS=(-p "size=$SIZES" -foe true)
if [[ -n "$WARMUPS" ]]; then JMH_OPTIONS+=(-wi "$WARMUPS"); fi
if [[ -n "$ITERATIONS" ]]; then JMH_OPTIONS+=(-i "$ITERATIONS"); fi
java -jar "$JMH_JAR" '.*(write|read).*' \
  "${JMH_OPTIONS[@]}" \
  -rf json \
  -rff "$REPORT_DIR/jvm-results.json" \
  2>&1 | tee "$REPORT_DIR/jvm-results.log"

stage payload
echo "Recording serialized payload lengths outside the timed sections..."
IFS=, read -r -a SELECTED_SIZES <<< "$SIZES"
for size in "${SELECTED_SIZES[@]}"; do
  java -cp "$JMH_JAR" \
    org.dominokit.jackson.benchmarks.jvm.BenchmarkPayloadReport "$size" \
    > "$REPORT_DIR/payload-sizes-$size.csv"
done

stage gc
echo "Collecting focused mixed-workload GC metrics..."
java -jar "$JMH_JAR" '.*(write|read)Mixed.*' \
  -p "size=$SIZES" -foe true \
  -bm avgt -wi 1 -i 2 -w 500ms -r 500ms -f 1 \
  -prof gc \
  -rf json \
  -rff "$REPORT_DIR/mixed-gc-results.json" \
  2>&1 | tee "$REPORT_DIR/mixed-gc-results.log"

run_jfr_trial() (
  local directory="$1" size="$2" benchmark="$3" recording_alias
  shift 3
  cd "$directory" || exit 1
  if [[ "$directory" == *[!a-zA-Z0-9_./-]* ]]; then
    # JMH passes an absolute filename to jcmd without quoting it. A temporary
    # alias keeps whitespace and punctuation out of that filename.
    recording_alias="$(mktemp -d /tmp/domino-jfr.XXXXXXXX)" || exit 1
    trap 'rm -f -- "$recording_alias/workload"; rmdir -- "$recording_alias"' EXIT
    ln -s -- "$directory" "$recording_alias/workload" || exit 1
    set -- -jvmArgsAppend "-Duser.dir=$recording_alias/workload"
  fi
  java -jar "$JMH_JAR" "^$benchmark\$" \
    -p "size=$size" -foe true \
    -bm avgt -wi 1 -i 2 -w 500ms -r 1s -f 1 \
    -prof 'jfr:configName=profile;stackDepth=64' \
    "$@"
)

copy_profile_artifact() (
  set -o noclobber
  cat -- "$1" > "$2"
)

profile_workload() {
  local profile_root="$1" size="$2" scenario="$3" operation="$4" method="$5"
  local key="$size:$scenario:$operation"
  local directory="$profile_root/$size/$scenario/$operation"
  local benchmark="org.dominokit.jackson.benchmarks.jvm.JacksonMapperBenchmark.$method"
  local recording="$directory/$benchmark-AverageTime-size-$size/profile.jfr"
  local artifact="$REPORT_DIR/jvm-profile-$size-$scenario-$operation.jfr"
  local log="$directory/profile.log"
  local failed=0

  printf 'DASHBOARD_PROFILE_WORKLOAD=%s\n' "$key"
  if ! mkdir -p -- "$directory"; then
    failed=1
  elif ! run_jfr_trial "$directory" "$size" "$benchmark" 2>&1 | tee "$log"; then
    failed=1
  elif [[ ! -s "$recording" || -L "$recording" ]] || ! copy_profile_artifact "$recording" "$artifact"; then
    echo "Could not archive JFR recording for $key" >&2
    failed=1
  fi

  # Keep the old mixed read artifact and log available for the existing dashboard.
  if [[ "$size" == "${SELECTED_SIZES[0]}" && "$scenario" == mixed && "$operation" == deserialize ]]; then
    if [[ -f "$log" ]] && ! copy_profile_artifact "$log" "$REPORT_DIR/jfr-read-mixed.log"; then
      failed=1
    fi
    if (( failed == 0 )) && ! copy_profile_artifact "$recording" "$REPORT_DIR/read-mixed.jfr"; then
      failed=1
    fi
  fi
  if (( failed )); then
    printf 'DASHBOARD_PROFILE_FAILED=%s\n' "$key"
  fi
}

stage jfr
echo "Recording separate JVM CPU and allocation profiles for each selected workload..."
PROFILE_ROOT="$REPORT_DIR/profiles/jvm"
if mkdir -- "$REPORT_DIR/profiles" && mkdir -- "$PROFILE_ROOT"; then
  SCENARIOS=(numeric:Numeric text-enum:TextEnum string-edge:StringEdge temporal:Temporal containers:Containers nested:Nested mixed:Mixed)
  for size in "${SELECTED_SIZES[@]}"; do
    for entry in "${SCENARIOS[@]}"; do
      scenario="${entry%:*}"
      suffix="${entry#*:}"
      profile_workload "$PROFILE_ROOT" "$size" "$scenario" serialize "write$suffix"
      profile_workload "$PROFILE_ROOT" "$size" "$scenario" deserialize "read$suffix"
    done
  done
  if ! java -cp "$JMH_JAR" org.dominokit.jackson.benchmarks.jvm.profile.ProfileReportWriter \
      "$PROFILE_ROOT" "$REPORT_DIR/jvm-hotspots.json"; then
    echo "DASHBOARD_PROFILE_ANALYSIS_FAILED"
  fi
else
  echo "DASHBOARD_PROFILE_ANALYSIS_FAILED"
fi

GWT_OUTPUT=""
for candidate in "$GWT_MODULE_TARGET"/domino-jackson-benchmarks-*/benchmark; do
  if [[ -d "$candidate" ]]; then
    GWT_OUTPUT="$candidate"
    break
  fi
done

if [[ -z "$GWT_OUTPUT" ]]; then
  echo "Could not locate the compiled GWT bundle under $GWT_MODULE_TARGET" >&2
  exit 1
fi

mkdir -p "$REPORT_DIR/browser"
cp "$PROJECT_ROOT/domino-jackson-benchmarks/src/main/webapp/index.html" \
  "$REPORT_DIR/browser/index.html"
cp -R "$GWT_OUTPUT" "$REPORT_DIR/browser/benchmark"
cat > "$REPORT_DIR/browser/README.txt" <<EOF
Manual Chrome run

Serve this directory from the repository root or pass its absolute path:
  python3 -m http.server 8000 --directory "$REPORT_DIR/browser"

Open this URL in Chrome:
  http://localhost:8000/?size=10000&warmups=3&iterations=10

The page's Download JSON report button saves the browser measurements.
Move the downloaded JSON file into this run directory to keep all reports together.
Record the Chrome version and machine details alongside the report.
EOF

echo
echo "Benchmark run complete. Reports: $REPORT_DIR"
echo "JVM summary: $REPORT_DIR/jvm-results.json"
echo "Payload sizes: $REPORT_DIR/payload-sizes-*.csv"
echo "GC profile: $REPORT_DIR/mixed-gc-results.json"
echo "JVM hotspots: $REPORT_DIR/jvm-hotspots.json"
echo "JFR profiles: $REPORT_DIR/jvm-profile-*.jfr"
echo "Production GWT page: $REPORT_DIR/browser/index.html"
echo "Chrome run instructions: $REPORT_DIR/browser/README.txt"
