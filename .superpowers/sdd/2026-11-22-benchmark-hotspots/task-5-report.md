# Task 5 report: hotspot dashboard

## Changes

- Added a Code hotspots section with runtime, operation, scenario, and list-size filters.
- Rendered per-workload source methods with self and inclusive sample counts and percentages over all samples, library/unmapped coverage, exploratory markers under 100 samples, source-line labels, representative call paths, and JVM weighted sampled allocation sites. GWT reports CPU samples only.
- Wired the diagnostic GWT iframe stage to the report API. The browser validates same-origin, exact iframe source, run ID, selected workload, message shape, and exact GWT permutation. It queues individual profile messages, records failed uploads, and guards against stale snapshots and queue processors when rerunning.
- Made unavailable/partial browser profile states and individual workload errors visible while retaining timing and profile artifacts. Added links to JVM JFR profiles, Chrome traces, summaries, and the matching GWT symbol map.
- Added `/hotspot-view.js` to the dashboard static resource allowlist. The launcher now builds and checks both GWT bundles and the diagnostic symbol map. Updated benchmark documentation.
- Added four Node tests for percentage denominators, source labels, exploratory low-sample profiles, zero-sample behavior, and filters.

## Verification

- `node --test scripts/dashboard-hotspots.test.cjs`: 4 passed.
- `node --check domino-jackson-benchmark-dashboard/src/main/resources/web/dashboard.js` and `node --check domino-jackson-benchmark-dashboard/src/main/resources/web/hotspot-view.js`: passed.
- `bash -n scripts/start-performance-dashboard.sh` and `bash -n scripts/run-performance-benchmarks.sh`: passed.
- `git diff --check`: passed.
- `mvn -B -pl domino-jackson-benchmark-dashboard test`: 33 passed, zero failures/errors/skips; existing tests were unchanged.
- Launcher package command `mvn -B -pl domino-jackson-benchmark-dashboard,domino-jackson-benchmarks-jvm,domino-jackson-benchmarks -am -DskipTests package`: all six reactor modules passed. It built the two timing permutations and diagnostic permutation, produced the expected symbol map, and packaged `web/hotspot-view.js`. A few final client-side race/status guard edits followed that package run; the lead's final repackage will verify the exact committed sources.

## Limits

- The manual Chrome BOTH one-size integration remains for the lead to run after restarting the existing dashboard process. The process on port 8765 was already serving an older JAR; its `/hotspot-view.js` request returned 404. I did not stop or replace that process.
- Maven emitted existing core-library Javadoc heading errors and the GWT resources-plugin version warning during package; the package reactor still completed successfully.
