# SDD ledger — plan: docs/superpowers/plans/2026-11-22-benchmark-hotspots.md

Approved intent: actionable method-level CPU diagnostics for both JVM and optimized GWT, all selected sizes/scenarios and both read/write operations, separated from baseline timing. JVM includes sampled allocation sites; GWT is CPU-only in this version. User said “proceed” after reviewing this architecture. Execution method: subagent-driven (selected in the previous benchmark-dashboard task).

Ruling: keep the current dashboard work on the current `benchmark` branch, based on `0c85ad4`; it is the branch the user selected for this benchmark tool. Cost if wrong: diagnostics share the dashboard branch until the user chooses to integrate it.

## Pre-flight conflict scan

| Tasks | Shared file/interface | Scan result / ruling |
|---|---|---|
| 1 ↔ 2 | `JfrProfileAnalyzer`, `HotspotProfile`, `ProfileReportWriter` | Task 1 creates a testable analyzer/JSON writer; Task 2 invokes it over JMH `profile.jfr` files and may add the CLI entry point. Compatible; Task 1 must finish before Task 2. |
| 2 ↔ 4 | `RunCoordinator`, `ReportStore`, run stage and artifacts | Task 2 adds JVM-profile markers/artifacts; Task 4 adds browser-profile stage and profile uploads. Both retain a single active run and use server-generated paths. Compatible if stage names remain disjoint and coordinator keeps the run active until browser profiles finish; ruled accordingly. |
| 3 ↔ 4 | `DashboardServer`, `ReportStore`, diagnostic GWT symbol map | Task 3 builds/serves the profile-only GWT module and stages the exact permutation symbol map; Task 4 maps traces against that exact staged map. Compatible; Task 4 consumes only Task 3's generated strong name and path. |
| 3 ↔ 5 | GWT profile parent message `{type,runId,scenario,operation,size,permutation,trace}` | Task 3 emits raw profiles from the diagnostic iframe; Task 5 checks iframe source/origin/runId and POSTs to Task 4's API. Compatible; preserve the exact message fields. |
| 4 ↔ 5 | status snapshot, `browser-hotspots.json`, profile artifact links | Task 4 exposes separate profile status and stores summaries; Task 5 filters/renders that schema. Compatible; no new route may accept a client-supplied path. |
| 1 ↔ 4 | Hotspot summary schema | Task 1 outputs JVM runtime/workload/method/self/inclusive/allocation fields; Task 4 normalizes GWT CPU samples to the same fields and marks browser allocations unavailable. Compatible; keep percentages based on all samples and state overlap for inclusive counts. |
| Task 1 internal | analyzer models/tests vs JFR parsing | Tests exercise deterministic aggregation, worker filtering, unmapped denominator, and weighted allocation. Code retains a pure aggregation entry point. Compatible. |
| Task 2 internal | fake-JMH script tests vs profile command | Tests enumerate 12 read/write methods per size, verify stage markers and separate output; script invokes JMH `-prof jfr` per workload. Compatible. |
| Task 3 internal | workload-plan tests vs GWT profile entry point | Tests assert 12 unique operation/scenario workloads per size and fixed order; entry point consumes this plan and captures one operation at a time. Compatible. |
| Task 4 internal | API/analyzer/store tests vs upload/lifecycle | Tests cover bounded raw trace, exact permutation, path confinement, duplicate/missing workloads, and partial preservation; API stores generated names and coordinator finalizes from expected workload count. Compatible. |
| Task 5 internal | view-model tests vs accessible UI | Pure helper tests cover denominator math, filters, labels, low-sample state; dashboard renders helper output as text. Compatible. |

Global constraints confirmed: leave upstream library tests unchanged; keep baseline timings unprofiled; use Chrome self-profiling only on the diagnostic route; keep the dashboard local and validate source/origin/run; no benchmark thresholds in the normal Maven test lifecycle.

## Task state

Plan and design approved and committed as `4d0fa02`; Task 1's test-scope JUnit clarification is in `96f71ee`; allocation-event availability fallback is in `61b7bdd`; JMH profiler delimiter and method-descriptor identity are in `6fce5ad`. Implementation is proceeding sequentially with subagent-driven development. Task 1 BASE: `6fce5ad`.

Task 1: complete (commits `6fce5ad..c2f3188`, review clean).
Task 2 BASE: `cde64081e41b038f4b317dc704a14ac8634288c4`.
Task 3 BASE: `59ba79218aa594665eb874bef60e656e7516372b`.

Task 2: complete (commits `cde6408..53a42c3`, review clean).
Task 3: complete (commit `02aec53`, review clean). The optimized diagnostic GWT module captured all 24 Chrome workloads in a two-size smoke; 23 mapped to library methods and one stackless trace was preserved as unmapped. Full Maven reactor tests passed. Review noted route checks were manual, to be covered by Task 4 API tests.

Task 4 brief: `.superpowers/sdd/2026-11-22-benchmark-hotspots/task-4-brief.md`. Proceeding with profile intake, symbol resolution, persistence, and browser-profile lifecycle.
Task 4: complete (commit `c05b7e3`, independent review found no blockers). Full dashboard module passed 33/33; focused API/analyzer suite passed 19 on reviewer rerun. Report file's focused count (18) is stale by one after adding an all-success test. Nonblocking compatibility case: when GWT profile assets are absent, timing status remains complete and exposes `browserProfileError`; dashboard must display that profile-only error clearly.

Task 5 brief: `.superpowers/sdd/2026-11-22-benchmark-hotspots/task-5-brief.md`. Scope is GWT profile message relay, source-attributed hotspot UI, launcher/docs, Node tests, full Maven and Chrome end-to-end verification.
Task 5: complete (commit `10e8fa1`, independent review found no blockers). The final committed-source package, `mvn -B test`, Node tests, JS/shell syntax checks, and `git diff --check` all passed. A one-size Chrome BOTH run completed with 12/12 JVM profiles, 12/12 GWT profiles, 24 hotspot cards, and no report errors. JVM: 1,946 samples, 657 methods. GWT: 777/1,240 samples attributed across 427 methods; remaining samples are shown as unmapped. The existing dashboard on port 8765 was not interrupted; a temporary local instance was stopped after the run.

## Completion verification

- Maven package for all six modules rebuilt both timing permutations and the diagnostic GWT permutation/map.
- Fresh `mvn -B test`: all six modules succeeded; core suites reported 964 passing tests, JVM analyzer 4, dashboard 33, zero failures/errors/skips.
- `node --test scripts/dashboard-hotspots.test.cjs`: 4/4 pass; JS and shell syntax checks and `git diff --check` pass.
- E2E report folder: `target/performance-reports/949e5234-6435-4844-8dcd-4d9f61abefca`.
