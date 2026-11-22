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

- The shared CUA browser host was unavailable. The lead ran the committed dashboard in headless Chrome on a temporary local port, leaving the existing older dashboard on port 8765 untouched.
- One-size Chrome BOTH run `949e5234-6435-4844-8dcd-4d9f61abefca` completed with 12/12 JVM profiles, 12/12 GWT profiles, 24 rendered hotspot cards, and no report error. It saved 12 raw JFR workload recordings (plus the legacy mixed recording), 12 raw GWT traces, both summary JSON files, browser timings, and the matching symbol map.
- The saved JVM summary has 12/12 profiles with library attribution (1,946 total samples, 657 methods). The GWT summary has 12/12 profiles with some library attribution (777/1,240 samples, 427 methods); unmapped samples remain visible in the denominator. The browser reported `complete`, exit code 0, and no profile failures.
- Fresh `mvn -B test` passed all six modules: 964 core GWT/JVM suite tests, 4 JVM profile analyzer tests, and 33 dashboard tests, with zero failures/errors/skips in each reported suite. Existing test sources are unchanged.
- Final `node --test scripts/dashboard-hotspots.test.cjs` passed 4/4; both JS syntax checks, both shell syntax checks, and `git diff --check` passed. The committed-source six-module package build passed after the final frontend edits and built both timing permutations plus the diagnostic permutation and map.
- Maven emitted core-library Javadoc heading diagnostics and a missing explicit GWT resources-plugin version warning during package; both package and test reactors completed successfully.
