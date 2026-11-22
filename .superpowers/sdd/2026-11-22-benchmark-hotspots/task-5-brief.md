# Task 5: Dashboard hotspot report and end-to-end integration

## Goal

Make the source-attributed CPU and JVM allocation findings usable in the existing local dashboard, drive GWT profile capture from the dashboard page, explain unavailable/partial profiles clearly, and finish launcher/docs/integration verification.

## Inputs and contracts

- Task 2 writes `jvm-hotspots.json`, `jvm-profile-<size>-<scenario>-<operation>.jfr`, and existing timing/GC artifacts.
- Task 4 writes `browser-hotspots.json` and `gwt-profile-<size>-<scenario>-<operation>.json`; run status exposes `browserProfilePermutation`, expected/received counts, failures, errors, and profile stage.
- In stage `browser-profile`, load the staged profile page at `/gwt-profile/<runId>/<permutation>/` with the same selected sizes/warmups/iterations expected by the Task 3 module. Accept only same-origin messages from the exact iframe and run; POST each success or failure to `/api/runs/<id>/browser-profile`. Continue through all expected workloads. Do not lose timings on upload/profile failures.
- Report profiles share: `runtime`, `scenario`, `operation`, `size`, `sampleCount`, `librarySampleCount`, `unmappedSampleCount`, `methods`, optional JVM allocations. Method counts include `selfSamples`, `inclusiveSamples`, source location, and `exampleStack`.

## Required UI

- Add a **Code hotspots** section with runtime, operation, scenario, and size filters.
- Show self and inclusive sample counts and percentages with their denominator; explain inclusive overlap and external/unmapped coverage. Mark profiles with fewer than 100 samples exploratory.
- Show source path and distinguish JVM sampled source lines from GWT Java declaration lines. Show representative call paths. Display JVM allocation sites as weighted sampled estimates; GWT allocation unavailable.
- Preserve timing, payload, GC, report artifact, rerun, and clear-report behavior.
- Explicitly show unsupported browser sampling, missing diagnostic build, partial uploads, missing profiles, and profile failures, including the timing-only complete-with-profile-error case.
- Build a pure `HotspotView` helper (`methodRows`, `filterProfiles`) and test with Node's built-in runner. Render user/profile data with text APIs, not HTML injection.

## Owned files

- Modify `index.html`, `dashboard.css`, `dashboard.js`, `scripts/start-performance-dashboard.sh`, and `domino-jackson-benchmarks/README.md`.
- Modify `domino-jackson-benchmark-dashboard/src/main/java/org/dominokit/jackson/dashboard/DashboardServer.java` to allowlist `/hotspot-view.js` as a static dashboard asset.
- Add `hotspot-view.js` and `scripts/dashboard-hotspots.test.cjs`.
- Add only new tests if integration reveals gaps. Do not modify existing test sources.

## Verification

Use TDD for the view helper. Run `node --test scripts/dashboard-hotspots.test.cjs`, `node --check` for dashboard scripts, `bash -n` for the launcher and benchmark script, the full `mvn -B test` reactor, then a real Chrome BOTH profile at one selected size. Verify all 12 JVM and 12 GWT workloads, source-mapped tables, profile artifacts, status completion, unsupported/partial states, archive behavior, and that no existing tests changed. Keep current manual Chrome workflow; do not require CDP or Chrome remote debugging.
