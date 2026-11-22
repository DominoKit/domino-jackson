#!/usr/bin/env bash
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
  echo "Usage: $0 [--run-id UUID] [--sizes 1000,10000] [--warmups 1..10] [--iterations 1..20]" >&2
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
      case "$2" in
        1000|10000|1000,10000|10000,1000) SIZES="$2" ;;
        *) invalid_settings ;;
      esac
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

stage jfr
echo "Recording a separate JFR profile for mixed-list deserialization (${SELECTED_SIZES[0]} objects)..."
# A relative filename keeps spaces and commas in the project path out of recording options.
(cd "$REPORT_DIR" && java -jar "$JMH_JAR" '.*readMixed.*' \
  -p "size=${SELECTED_SIZES[0]}" -foe true \
  -bm avgt -wi 1 -i 2 -w 500ms -r 1s -f 1 \
  -jvmArgsAppend '-XX:StartFlightRecording=filename=read-mixed.jfr,settings=profile,dumponexit=true') \
  2>&1 | tee "$REPORT_DIR/jfr-read-mixed.log"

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
echo "JFR profile: $REPORT_DIR/read-mixed.jfr"
echo "Production GWT page: $REPORT_DIR/browser/index.html"
echo "Chrome run instructions: $REPORT_DIR/browser/README.txt"
