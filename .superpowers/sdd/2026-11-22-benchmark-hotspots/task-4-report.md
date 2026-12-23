# Task 4 report: browser profile intake

## Changes

- Added `POST /api/runs/{id}/browser-profile` for one validated success trace or one explicit workload error.
- Browser timing report submission now stages the exact diagnostic GWT permutation and transitions the active run to `browser-profile`. Status exposes the permutation, expected/received counts, current workload, failures, and profile error.
- The run remains active until every selected `(size, scenario, operation)` has a stored trace or explicit error, or the five-minute profile timeout expires. Any browser or JVM profile errors produce `partial`, while timing results and successful traces remain available.
- Added `GwtProfileAnalyzer` for Chrome Self-Profiling traces. It resolves only unique Domino Jackson symbols from the staged map, computes self/inclusive CPU sample counts, retains stackless/external/unknown samples in the denominator, and labels symbol-map locations as Java declarations. GWT allocation data is explicitly unavailable.
- Raw workload messages use generated names `gwt-profile-<size>-<scenario>-<operation>.json`; successful summaries are atomically rewritten to `browser-hotspots.json`. Both are in the artifact allowlist.
- Request validation enforces the 1 MiB body limit, 16 JSON container levels, strict root fields, selected workload, strong-name format and exact staged map, trace collection/index limits, unique submission, and bounded stack depth. It does not accept client paths.
- If the diagnostic GWT bundle is not present, the timing report remains usable and completes with `browserProfileError` explaining that profiles could not be staged. JVM profiling failures still make the overall result partial.

## Verification

- TDD red: `mvn -B -pl domino-jackson-benchmark-dashboard -Dtest='BrowserProfileApiTest,GwtProfileAnalyzerTest' test` failed at test compilation because `GwtProfileAnalyzer` was not implemented.
- Required focused suite passed: `mvn -B -pl domino-jackson-benchmark-dashboard -Dtest='BrowserProfileApiTest,GwtProfileAnalyzerTest,DashboardApiTest,ReportStoreTest' test` — 18 tests, zero failures/errors/skips.
- Full dashboard module passed: `mvn -B -pl domino-jackson-benchmark-dashboard test` — 33 tests, zero failures/errors/skips. Existing tests were unchanged.
- Scoped Spotless check passed for the six assigned Java files. `git diff --check` passed.
- `mvn -B -pl domino-jackson-benchmark-dashboard -DskipTests package` passed; `javap -verbose` reported class major version 55 (Java 11) for `GwtProfileAnalyzer`.

## Limits

- Browser sampling coverage depends on Chrome's available stack samples; valid stackless samples are retained as unmapped.
- The full repository reactor and real Chrome `BOTH` integration remain for Task 5.
