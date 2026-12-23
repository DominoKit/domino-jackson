# Task 4: Browser profile intake and lifecycle

## Goal

Accept the GWT diagnostic module's per-workload Chrome CPU traces, resolve their stack names against the exact staged GWT symbol map, persist raw and summarized reports, and keep timing results available even when profiling is incomplete.

## Inputs and contracts

- `ReportStore.stageBrowserProfileAssets(runId)` stages diagnostic page/script/map and returns the exact `permutation`.
- Profile messages are `{scenario, operation, size, permutation, trace}` or `{scenario, operation, size, error}` at `POST /api/runs/{id}/browser-profile`.
- `trace` follows Chrome JS Self-Profiling shape: resources, frames, samples, stacks. A sample can omit `stackId`; retain it in the denominator as unmapped.
- The active browser-profile stage accepts each expected selected `(size, scenario, operation)` once. Scenario order/set: numeric, text-enum, temporal, containers, nested, mixed. Operations: serialize, deserialize.
- Resolve only against the staged symbol map for the exact permutation. Unknown, ambiguous, or stackless samples count as unmapped. GWT samples are CPU-only; allocation data is unavailable.

## Required behavior

- Strictly validate request fields/types, expected workload, active run, exact staged permutation, trace dimensions, frame/resource/stack indices, and bounded stack depth.
- Cap profile POST body at 1 MiB and JSON nesting at 16. Do not trust client-provided paths or filenames; generate artifact names on the server.
- Preserve valid raw trace and summary under run-scoped generated names. Expose only allowlisted summaries/artifacts through report status.
- The timing report transitions to `browser-profile` while retaining the active-run lock. Finish when all expected workloads have either a profile or an explicit error. Mark `partial` if any browser or JVM profile failed; preserve timing rows and successful profiles.
- A malformed request must not consume a workload slot. A duplicate must be rejected. Timeout and existing Host/Origin, single active run, and path-confinement protections remain intact.
- Starting browser profile capture must stage assets and make the exact permutation available in run status.

## Owned files

- Modify `DashboardApi.java`, `RunCoordinator.java`, and `ReportStore.java`.
- Add `GwtProfileAnalyzer.java`, `BrowserProfileApiTest.java`, and `GwtProfileAnalyzerTest.java`.
- Do not modify existing test sources. Add tests only in the two new test classes.

## Verification

Use TDD. Add failing analyzer and HTTP API tests first, including self/inclusive counts, declaration line handling, unknown symbols, mismatched permutation/run, stackless denominator, limits/depth, malformed or malicious values, duplicates, partial errors, and timing preservation. Run focused tests before implementation and after. Finish with:

`mvn -B -pl domino-jackson-benchmark-dashboard -Dtest='BrowserProfileApiTest,GwtProfileAnalyzerTest,DashboardApiTest,ReportStoreTest' test`

Also check Java 11 compatibility and `git diff --check`. Do not alter baseline benchmark/test behavior.
