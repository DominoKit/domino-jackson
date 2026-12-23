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

DASHBOARD_PORT="${DASHBOARD_PORT:-8765}"
PROJECT_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd -P)"
cd "$PROJECT_ROOT"

# Check before building. The server also reports bind failures if the port changes hands.
if (exec 3<>"/dev/tcp/127.0.0.1/$DASHBOARD_PORT") 2>/dev/null; then
  echo "Could not start the benchmark dashboard: port $DASHBOARD_PORT is already in use" >&2
  exit 1
fi

mvn -pl domino-jackson-benchmark-dashboard,domino-jackson-benchmarks-jvm,domino-jackson-benchmarks -am -DskipTests package

VERSION="$(mvn -B -q -N -Dstyle.color=never help:evaluate -Dexpression=project.version -DforceStdout)"
DASHBOARD_JAR="$PROJECT_ROOT/domino-jackson-benchmark-dashboard/target/domino-jackson-benchmark-dashboard-$VERSION.jar"
GWT_DIR="$PROJECT_ROOT/domino-jackson-benchmarks/target/domino-jackson-benchmarks-$VERSION"
GWT_ENTRY="$GWT_DIR/benchmark/benchmark.nocache.js"
GWT_PROFILE_ENTRY="$PROJECT_ROOT/domino-jackson-benchmarks/target/gwt-profile/benchmark_profile/benchmark_profile.nocache.js"
GWT_PROFILE_MAP_DIR="$PROJECT_ROOT/domino-jackson-benchmarks/target/gwt/deploy/benchmark_profile/symbolMaps"

if [[ ! -f "$DASHBOARD_JAR" || ! -f "$GWT_ENTRY" || ! -f "$GWT_PROFILE_ENTRY" ]]; then
  echo "Could not find the packaged dashboard jar or compiled timing/profile GWT bundles for version $VERSION" >&2
  exit 1
fi
shopt -s nullglob
GWT_PROFILE_MAPS=("$GWT_PROFILE_MAP_DIR"/*.symbolMap)
shopt -u nullglob
if (( ${#GWT_PROFILE_MAPS[@]} == 0 )); then
  echo "Could not find the GWT diagnostic symbol map in $GWT_PROFILE_MAP_DIR" >&2
  exit 1
fi

cp "$PROJECT_ROOT/domino-jackson-benchmarks/src/main/webapp/index.html" "$GWT_DIR/index.html"
# The server serves the most recent compiled bundle, even with older builds in target.
touch "$GWT_ENTRY"

# Replace the shell so terminal signals reach the server directly. It prints the URL after binding.
exec java "-Ddashboard.repositoryRoot=$PROJECT_ROOT" "-Ddashboard.port=$DASHBOARD_PORT" -jar "$DASHBOARD_JAR"
