#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_ROOT="$(cd "$SCRIPT_DIR/.." && pwd)"
REPORT_ROOT="$PROJECT_ROOT/target/performance-reports"
RUN_ID="$(date '+%Y%m%d-%H%M%S')-$$"
REPORT_DIR="$REPORT_ROOT/$RUN_ID"
JMH_JAR="$PROJECT_ROOT/domino-jackson-benchmarks-jvm/target/benchmarks.jar"
GWT_MODULE_TARGET="$PROJECT_ROOT/domino-jackson-benchmarks/target"

mkdir -p "$REPORT_DIR"

echo "Reports will be written to: $REPORT_DIR"

echo "Building the JVM benchmark jar and optimized GWT browser bundle..."
(cd "$PROJECT_ROOT" && mvn -pl domino-jackson-benchmarks-jvm -am -DskipTests package) \
  2>&1 | tee "$REPORT_DIR/build.log"

echo "Running all JMH scenarios (all list sizes and both benchmark modes)..."
java -jar "$JMH_JAR" '.*(write|read).*' \
  -p size=1000,10000 \
  -rf json \
  -rff "$REPORT_DIR/jvm-results.json" \
  2>&1 | tee "$REPORT_DIR/jvm-results.log"

echo "Recording serialized payload lengths outside the timed sections..."
java -cp "$JMH_JAR" \
  org.dominokit.jackson.benchmarks.jvm.BenchmarkPayloadReport 1000 \
  > "$REPORT_DIR/payload-sizes-1000.csv"
java -cp "$JMH_JAR" \
  org.dominokit.jackson.benchmarks.jvm.BenchmarkPayloadReport 10000 \
  > "$REPORT_DIR/payload-sizes-10000.csv"

echo "Collecting focused mixed-workload GC metrics..."
java -jar "$JMH_JAR" '.*(write|read)Mixed.*' \
  -p size=1000,10000 \
  -bm avgt -wi 1 -i 2 -w 500ms -r 500ms -f 1 \
  -prof gc \
  -rf json \
  -rff "$REPORT_DIR/mixed-gc-results.json" \
  2>&1 | tee "$REPORT_DIR/mixed-gc-results.log"

echo "Recording a separate JFR profile for mixed-list deserialization..."
java -jar "$JMH_JAR" '.*readMixed.*' \
  -p size=1000 \
  -bm avgt -wi 1 -i 2 -w 500ms -r 1s -f 1 \
  -jvmArgsAppend "-XX:StartFlightRecording=filename=$REPORT_DIR/read-mixed.jfr,settings=profile,dumponexit=true" \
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
