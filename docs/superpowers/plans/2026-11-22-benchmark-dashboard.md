# Local Benchmark Dashboard Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add a localhost webpage that coordinates JVM/JMH and real Chrome/GWT benchmark runs, presents their reports, and supports clearing the current view and rerunning.

**Architecture:** Add a small Java dashboard module using JDK `HttpServer`, static HTML/JavaScript, and a fixed local process boundary. The server invokes the existing benchmark script with validated settings, serves its run artifacts, then hosts the GWT page in a same-origin iframe and accepts its validated result for the same run ID.

**Tech Stack:** Java 11-compatible Maven module, JDK `HttpServer`, ProcessBuilder, HTML/CSS/JavaScript, GWT, JMH, JUnit 4.

**Spec:** `docs/superpowers/specs/2026-11-22-benchmark-dashboard-design.md`

## Global Constraints

- Bind the control service to `127.0.0.1` only; do not allow access from other machines.
- Keep existing repository tests unchanged and passing.
- Run JVM baseline and profiles before GWT browser measurements.
- Collect baseline JMH results plus focused GC and JFR profiles on each full run.
- Save each run under `target/performance-reports/<run-id>/`.
- Clear the current display without deleting saved report folders; reruns get a new run ID.
- Do not add benchmark timing thresholds to the normal test or build lifecycle.
- Never accept an executable, shell command, filesystem path, or raw JMH argument from the page.

## Review Focus

- Invalid sizes or iteration settings must be rejected before process launch; test the lower, upper, and out-of-range values in Task 1.
- Cross-origin browser requests must not start or overwrite a run; test Host and Origin checks in Task 2.
- A stale or spoofed GWT result must not attach to a different run; test run ID, origin, source window, and payload validation in Task 3.
- Report artifact names and IDs must not permit path traversal; test encoded separators and unknown artifact names in Task 2.
- A JVM-stage failure must preserve JVM logs and any finished output, and must not falsely mark GWT complete; test process failure handling in Task 2.
- Concurrent start requests must not create overlapping benchmark processes; test the active-run guard in Task 2.

---

### Task 1: Define dashboard module and validated run settings

**Files:**
- Modify: `pom.xml` — add `domino-jackson-benchmark-dashboard` after the benchmark modules.
- Create: `domino-jackson-benchmark-dashboard/pom.xml` — Java 11-compatible jar with a main-class manifest and no server framework dependencies.
- Create: `domino-jackson-benchmark-dashboard/src/main/java/org/dominokit/jackson/dashboard/RunRequest.java`
- Create: `domino-jackson-benchmark-dashboard/src/main/java/org/dominokit/jackson/dashboard/RunMode.java`
- Create: `domino-jackson-benchmark-dashboard/src/main/java/org/dominokit/jackson/dashboard/RunRequestValidator.java`
- Test: `domino-jackson-benchmark-dashboard/src/test/java/org/dominokit/jackson/dashboard/RunRequestValidatorTest.java`

**Interfaces:**
- Consumes: HTTP JSON payload fields `mode`, `sizes`, `warmups`, and `iterations`.
- Produces: immutable-by-convention Java 11 value objects with `RunMode` values `BOTH`, `JVM`, and `GWT`; validator accepts only sizes `1000` and `10000`, warmups `1..10`, and measured iterations `1..20`. Null/empty sizes use both defaults; invalid values produce a client error before any run starts.

- [x] **Step 1: Write failing validator tests**

Test valid both/JVM/GWT requests, default sizes, allowed boundary values, and rejected unknown modes, sizes, non-positive counts, and values over the supported bounds.

- [x] **Step 2: Run validator tests and verify they fail**

Run: `mvn -pl domino-jackson-benchmark-dashboard -Dtest=RunRequestValidatorTest test`

Expected: failure because the dashboard module and validator do not yet exist.

- [x] **Step 3: Add the dashboard module and request validation**

Create the module after `domino-jackson-benchmarks-jvm`, configure Java release 11 and the `DashboardServer` main-class manifest target, then implement the exact settings contract above.

- [x] **Step 4: Run validator tests**

Run: `mvn -pl domino-jackson-benchmark-dashboard -Dtest=RunRequestValidatorTest test`

Expected: all new validation tests pass.

---

### Task 2: Add the localhost server, safe run coordinator, and artifact store

**Files:**
- Create: `domino-jackson-benchmark-dashboard/src/main/java/org/dominokit/jackson/dashboard/DashboardServer.java` — starts JDK `HttpServer` on `127.0.0.1:8765`, serves static dashboard/GWT assets, and installs bounded API handlers.
- Create: `domino-jackson-benchmark-dashboard/src/main/java/org/dominokit/jackson/dashboard/DashboardApi.java` — implements `GET /api/runs/{id}`, `POST /api/runs`, `POST /api/runs/{id}/browser-report`, and known artifact reads.
- Create: `domino-jackson-benchmark-dashboard/src/main/java/org/dominokit/jackson/dashboard/RunCoordinator.java` — enforces one active run, creates server-generated IDs and output folders, launches the fixed benchmark script, tracks stages, and records process exit/error state.
- Create: `domino-jackson-benchmark-dashboard/src/main/java/org/dominokit/jackson/dashboard/ReportStore.java` — constrains all report reads/writes beneath `target/performance-reports` and allowlists artifact filenames.
- Test: `domino-jackson-benchmark-dashboard/src/test/java/org/dominokit/jackson/dashboard/DashboardApiTest.java`
- Test: `domino-jackson-benchmark-dashboard/src/test/java/org/dominokit/jackson/dashboard/ReportStoreTest.java`
- Modify: `scripts/run-performance-benchmarks.sh` — accept only validated `--run-id`, `--sizes`, `--warmups`, and `--iterations` options while retaining defaults for the standalone CLI; emit stable stage markers and write artifacts in the supplied run folder.

**Interfaces:**
- Consumes: `RunRequestValidator` from Task 1 and the existing JVM/GWT benchmark artifacts.
- Produces: loopback HTTP API. `POST /api/runs` returns `{runId, status, stage}`. `GET /api/runs/{id}` returns stage, status, process output tail, and available artifact names. Browser report POST accepts only the active run ID and a bounded JSON report with the six known scenarios. The process command is a fixed script path plus validated enumerated settings; no request field can supply an executable, shell fragment, or output path.

- [x] **Step 1: Add failing HTTP guard, concurrency, and report-store tests**

Cover exact local Host/Origin acceptance, wrong/missing origin rejection for mutating requests, one active run at a time, unknown/encoded artifact names rejection, and report paths remaining under the generated run directory.

- [x] **Step 2: Run the focused API tests and verify they fail**

Run: `mvn -pl domino-jackson-benchmark-dashboard -Dtest='DashboardApiTest,ReportStoreTest' test`

Expected: failure because server, coordinator, and report store are not implemented.

- [x] **Step 3: Implement bounded run storage and API handlers**

Generate UUID-based run IDs on the server. Require the exact dashboard Origin and Host for state-changing endpoints, cap JSON request bodies at 1 MiB, and allowlist report artifacts (`jvm-results.json`, `mixed-gc-results.json`, `read-mixed.jfr`, `payload-sizes-*.csv`, process logs, and `browser-results.json`). Return partial status and retain files on stage failure.

- [x] **Step 4: Add fixed process launch and lifecycle tracking**

Use `ProcessBuilder` with the executable `bash`, the fixed repository script path, and individually validated options. Consume output on a worker thread, update the current stage from stable script markers, save full logs, enforce one process, and preserve exit status. No shell interpolation or command string construction.

- [x] **Step 5: Run API/store tests and build the dashboard module**

Run: `mvn -pl domino-jackson-benchmark-dashboard -Dtest='DashboardApiTest,ReportStoreTest,RunRequestValidatorTest' test`

Expected: all focused tests pass; the module compiles for Java 11.

---

### Task 3: Build the dashboard UI and GWT result bridge

**Files:**
- Create: `domino-jackson-benchmark-dashboard/src/main/resources/web/index.html`
- Create: `domino-jackson-benchmark-dashboard/src/main/resources/web/dashboard.css`
- Create: `domino-jackson-benchmark-dashboard/src/main/resources/web/dashboard.js`
- Modify: `domino-jackson-benchmarks/src/main/java/org/dominokit/jackson/benchmarks/browser/BrowserBenchmarkEntryPoint.java` — accept dashboard-run sizes and repetitions, and post its JSON result to the parent dashboard only when embedded for an active run.
- Modify: `domino-jackson-benchmarks/src/main/webapp/index.html` — preserve standalone benchmark use while supporting dashboard query parameters.

**Interfaces:**
- Consumes: API from Task 2 and GWT asset routes served by the same origin.
- Produces: accessible controls `Run both`, `Run JVM`, `Run GWT`, `Clear report`, and `Rerun`; settings for sizes/warmups/iterations; `aria-live` stage status; semantic report tables. GWT iframe sends `{type:"benchmark-results", runId, results}` through `postMessage`; the parent accepts only the exact iframe window, same origin, active run ID, and expected numeric/scenario schema before POSTing it to the server.

- [x] **Step 1: Implement semantic dashboard structure and visual states**

Add a labeled form, progress/status region, empty/active/partial/error states, report summary and separate JVM/GWT tables, artifact links, and clear/rerun controls. Render report values via DOM text nodes/textContent, never interpolated HTML.

- [x] **Step 2: Wire validated run controls and polling**

POST typed run settings, poll only the returned run ID, disable conflicting starts while active, and load the GWT iframe only after the JVM/profile stage when mode is `BOTH`. GWT-only starts the iframe immediately; JVM-only completes without it.

- [x] **Step 3: Implement safe GWT result bridge and report rendering**

GWT posts results with the active ID; parent verifies message source/origin/schema then saves through the API. Add baseline JMH, GC metrics, payload lengths, browser timings, and known artifact links. Clear empties the view without calling a file-deletion endpoint; rerun reuses settings and gets a new ID.

- [x] **Step 4: Compile optimized GWT and dashboard resources**

Run: `mvn -pl domino-jackson-benchmark-dashboard,domino-jackson-benchmarks-jvm -am -DskipTests package`

Expected: optimized GWT assets and runnable dashboard jar build without adding benchmark execution to `mvn test`.

---

### Task 4: Add launcher, end-to-end verification, and usage documentation

**Files:**
- Create: `scripts/start-performance-dashboard.sh` — builds required artifacts, launches the dashboard jar with the repository root configured, and prints `http://127.0.0.1:8765/`.
- Modify: `domino-jackson-benchmarks/README.md` — document dashboard launch, run controls, settings, artifacts, report interpretation, clear/rerun behavior, and limitations.
- Test: add new dashboard integration tests only under the dashboard module; do not edit existing repository test files.

**Interfaces:**
- Consumes: completed server, static UI, benchmark script, and GWT bridge.
- Produces: one local command to start the combined workflow and saved reports under root `target/performance-reports/<run-id>/`.

- [x] **Step 1: Add the launcher and operator documentation**

Build with `mvn -pl domino-jackson-benchmark-dashboard,domino-jackson-benchmarks-jvm -am -DskipTests package`, launch the standalone server jar with the absolute repository root as a system property, and print the loopback URL. Fail clearly if port 8765 is occupied.

- [x] **Step 2: Exercise local HTTP flow and browser bundle**

Start the dashboard, verify its root page and GWT assets return HTTP 200, verify valid run settings create a report folder, verify invalid settings/wrong origin are rejected, and manually open the page in Chrome to confirm a GWT result attaches to the active run.

- [x] **Step 3: Run the full repository test suite unchanged**

Run: `mvn test`

Expected: all existing tests pass unchanged and new dashboard tests pass; neither JVM nor browser timing benchmarks run as part of this lifecycle.

- [x] **Step 4: Review report contents and clear/rerun behavior**

Verify one `BOTH` run displays JVM and Chrome tables, profile metrics and links, and `partial` status on a forced stage failure; clear preserves files, and rerun creates a distinct report folder.
