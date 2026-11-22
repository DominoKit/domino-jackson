# JVM and GWT Benchmark Hotspot Profiling Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add source-attributed CPU hotspot reports for JVM and GWT benchmark workloads, with sampled JVM allocation sites, without changing baseline timing behavior.

**Architecture:** Run profiling after baseline measurements. JMH's JFR profiler records each JVM benchmark method and size; a Java 11 JFR analyzer produces method and allocation summaries. A separate optimized GWT diagnostic module uses SingleScriptLinker and the Chrome in-page sampler, then maps frame names through the exact module symbol map. The local dashboard validates, stores, and renders summaries by runtime/workload.

**Tech Stack:** Existing Java 11 Maven modules, JMH 1.37 JFR profiler, JDK JFR consumer API, GWT 2.13.1, Chrome JS Self-Profiling API, dashboard Java HttpServer and HTML/JavaScript.

**Spec:** `docs/superpowers/specs/2026-11-22-benchmark-hotspots-design.md`

## Global Constraints

- Keep existing unprofiled JVM and GWT timings as the before/after comparison baseline.
- In a separate diagnostic pass, collect CPU profiles for each selected size, each of the six scenarios, and both serialization and deserialization on both runtimes.
- Keep the dashboard local-only and preserve exact Host/Origin checks and active-run binding.
- Keep existing repository tests unchanged and do not add timing thresholds to `mvn test`.
- Keep the dashboard Java 11 compatible and preserve the current GWT optimized timing build.

## Review Focus

- Warmup, fixture setup, rendering, and output formatting must not contaminate operation profiles; assert profile operations are isolated in the GWT diagnostic runner and use JMH's measurement-only JFR recording.
- JFR stack frames can include JMH harness/compiler threads; aggregate only the intended benchmark worker for CPU and allocation; test ignored threads.
- Inclusive samples overlap while self samples do not; test counts/denominators and show external/unmapped share.
- GWT names must be resolved against the exact diagnostic permutation; test unknown/ambiguous names and mismatched strong names remain unmapped.
- Browser profiles can be absent, unsupported, low-sample, or partially uploaded; preserve timings and completed profiles and expose the exact reason.

---

### Task 1: Define hotspot summary contracts and analyze JVM JFR recordings

**Files:**
- Modify: `domino-jackson-benchmarks-jvm/pom.xml` — add managed JUnit 4 in test scope only.
- Create: `domino-jackson-benchmarks-jvm/src/main/java/org/dominokit/jackson/benchmarks/jvm/profile/ProfileSample.java`
- Create: `domino-jackson-benchmarks-jvm/src/main/java/org/dominokit/jackson/benchmarks/jvm/profile/HotspotProfile.java`
- Create: `domino-jackson-benchmarks-jvm/src/main/java/org/dominokit/jackson/benchmarks/jvm/profile/JfrProfileAnalyzer.java`
- Create: `domino-jackson-benchmarks-jvm/src/main/java/org/dominokit/jackson/benchmarks/jvm/profile/ProfileReportWriter.java`
- Test: `domino-jackson-benchmarks-jvm/src/test/java/org/dominokit/jackson/benchmarks/jvm/profile/JfrProfileAnalyzerTest.java`

**Interfaces:**
- Consumes: Java JFR `ExecutionSample` and `ObjectAllocationSample` events and explicit workload labels `(operation, scenario, size)`.
- Produces: deterministic summary JSON with `runtime`, `operation`, `scenario`, `size`, `sampleCount`, `librarySampleCount`, `methods`, `allocationSampleCount`, `allocationAvailable`, and `allocations`. Each method has `className`, `methodName`, `methodDescriptor`, `sourcePath`, nullable `sourceLine`, `selfSamples`, `inclusiveSamples`, and `exampleStack`. Allocation rows include `allocatedType`, nearest Domino Jackson method, `estimatedBytes`, and `sampleCount`; when no allocation events are present, report unavailable instead of zero bytes.
- Exact API: `JfrProfileAnalyzer.analyze(Path recording, String operation, String scenario, int size)` returns one `HotspotProfile`; `JfrProfileAnalyzer.summarize(String operation, String scenario, int size, List<ProfileSample> cpuSamples, List<AllocationSample> allocationSamples)` is the deterministic pure aggregation entry point; `ProfileReportWriter.write(Path profileRoot, Path output)` scans generated workload directories and emits the JSON array. `ProfileSample` and `AllocationSample` expose thread name, frames, and allocation fields needed by aggregation.

- [x] **Step 1: Add failing aggregation tests**

Use constructed sample stacks to assert leaf/self counts, one-per-sample inclusive counts, all-sample denominator, JMH worker filtering, unmapped share, example stacks, and weighted allocation totals. A sample method repeated in one stack counts once inclusively.

- [x] **Step 2: Run the focused analyzer test and confirm failure**

Run: `mvn -B -pl domino-jackson-benchmarks-jvm -Dtest=JfrProfileAnalyzerTest test`

Expected: compilation/test failure because the analyzer contract is not implemented.

- [x] **Step 3: Implement `JfrProfileAnalyzer` and JSON writer**

Read recordings with JDK 11 `RecordingFile`; filter JMH benchmark worker events; preserve JFR line numbers and weighted allocation estimates; emit summaries in stable order. Keep aggregation independent from the file reader so unit tests can supply samples.

- [x] **Step 4: Run focused tests and Java 11 build checks**

Run: `mvn -B -pl domino-jackson-benchmarks-jvm -Dtest=JfrProfileAnalyzerTest test` and package the JVM module. Expected: all analyzer tests pass and class bytecode is Java 11 compatible.

---

### Task 2: Capture all JVM benchmark methods with JMH JFR

**Files:**
- Modify: `scripts/run-performance-benchmarks.sh`
- Modify: `domino-jackson-benchmarks-jvm/src/main/java/org/dominokit/jackson/benchmarks/jvm/profile/ProfileReportWriter.java`
- Modify: `domino-jackson-benchmark-dashboard/src/main/java/org/dominokit/jackson/dashboard/RunCoordinator.java`
- Modify: `domino-jackson-benchmark-dashboard/src/main/java/org/dominokit/jackson/dashboard/ReportStore.java`
- Create: `domino-jackson-benchmark-dashboard/src/test/java/org/dominokit/jackson/dashboard/BenchmarkProfileScriptTest.java`

**Interfaces:**
- Consumes: Task 1 analyzer; existing six JMH methods (`write/read` × numeric, text-enum, temporal, containers, nested, mixed); selected sizes.
- Produces: `profiles/jvm/<size>/<scenario>/<operation>/<jmh-trial-id>/profile.jfr`, a root-level `jvm-profile-<size>-<scenario>-<operation>.jfr` copy for each profile, `jvm-hotspots.json`, and explicit profile stage/workload progress. Keep existing `read-mixed.jfr` available during transition or replace it only after the new artifact is verified and documented.
- Script contract: emit `DASHBOARD_PROFILE_WORKLOAD=<size>:<scenario>:<operation>`. After all invocations, run `ProfileReportWriter` from the shaded JMH jar with `<profileRoot> <outputJson>`; it discovers each nested JMH trial directory. Copy each successful recording to the matching root-level artifact name for safe one-segment HTTP download links.

- [x] **Step 1: Add failing script tests for complete workload coverage and separate profile outputs**

Use a fake JMH executable to assert the script invokes each of the 12 benchmark methods for every selected size with the JFR profiler, uses the supplied run folder, emits workload progress markers, and leaves baseline JMH/GC invocation settings unchanged.

- [x] **Step 2: Run the focused script tests and confirm failure**

Run: `mvn -B -pl domino-jackson-benchmark-dashboard -Dtest=BenchmarkProfileScriptTest test`. Expected: profile invocations and output manifest are missing.

- [x] **Step 3: Add measurement-only JMH profile trials and analyzer invocation**

Run each JMH invocation with its working directory set to that workload's server-generated profile directory, then use `-prof 'jfr:configName=profile;stackDepth=64'` (JMH separates profiler options with semicolons). Keep profile output separate from baseline JSON. Use one 500 ms warmup, two one-second measurement iterations, and one fork. Invoke `ProfileReportWriter.write(profileRoot, outputJson)` once profiles finish; retain successful profiles if a method fails.

- [x] **Step 4: Integrate stage/report artifact lifecycle**

Add stable per-workload stage markers and allowlist only generated `jvm-hotspots.json` and the strict `jvm-profile-<size>-<scenario>-<operation>.jfr` artifact pattern. Keep single-run behavior, report path confinement, and existing JFR/GC outputs.

- [x] **Step 5: Run focused tests and one-size JVM profile smoke**

Run: `mvn -B -pl domino-jackson-benchmarks-jvm -am -DskipTests package`, then `bash scripts/run-performance-benchmarks.sh --sizes 1000 --warmups 1 --iterations 1`. Expected: all 12 workload profiles for size 1,000 are summarized with JFR evidence and source-attributed Domino Jackson rows. Existing baseline behavior remains unchanged.

---

### Task 3: Build the GWT diagnostic module and map Chrome CPU samples

**Files:**
- Create: `domino-jackson-benchmarks/src/main/resources/org/dominokit/jackson/benchmarks/BenchmarkProfile.gwt.xml`
- Create: `domino-jackson-benchmarks/src/main/java/org/dominokit/jackson/benchmarks/browser/ProfileWorkloadPlan.java`
- Create: `domino-jackson-benchmarks/src/main/java/org/dominokit/jackson/benchmarks/browser/ProfileBenchmarkEntryPoint.java`
- Create: `domino-jackson-benchmarks/src/test/java/org/dominokit/jackson/benchmarks/browser/ProfileWorkloadPlanTest.java`
- Create: `domino-jackson-benchmarks/src/main/webapp/profile.html`
- Modify: `domino-jackson-benchmarks/pom.xml` — add a diagnostic GWT compile execution without changing the existing timing module.
- Modify: `domino-jackson-benchmark-dashboard/src/main/java/org/dominokit/jackson/dashboard/DashboardServer.java` — serve the profile page with local `Document-Policy` permission and exact build assets.
- Modify: `domino-jackson-benchmark-dashboard/src/main/java/org/dominokit/jackson/dashboard/ReportStore.java` — copy/allow exact diagnostic permutation symbol maps.

**Interfaces:**
- Consumes: selected sizes and the existing six generated benchmark mappers; Chrome `ProfilerTrace`; exact diagnostic permutation strong name and `.symbolMap`.
- Produces: one parent message per workload, success `{type:"benchmark-profile",runId,scenario,operation,size,permutation,trace}` or failure `{type:"benchmark-profile",runId,scenario,operation,size,error}`. The `permutation` is the diagnostic GWT strong name; `trace` is the self-profiler trace. Profile operation labels are `serialize`/`deserialize`, scenarios are `numeric`, `text-enum`, `temporal`, `containers`, `nested`, `mixed`.
- Exact API: `ProfileWorkloadPlan.forSizes(List<Integer> sizes)` returns immutable ordered `ProfileWorkloadPlan.ProfileWorkload` values with `getSize()`, `getScenario()`, and `getOperation()`; order is selected size, six scenario order from the dashboard, serialize then deserialize. `ProfileBenchmarkEntryPoint` executes only the operation selected for the current item.
- Capture contract: read `runId`, `sizes`, `warmups`, and `iterations` from query parameters; prepare fixture once per scenario/size; execute the configured warmups outside capture; then run only the requested operation for one second at a requested sample interval of 10 ms and a maximum trace buffer of 3,000 samples.

The profile page is served from `/gwt-profile/<run-id>/<strong-name>/`; its GWT module name is `org.dominokit.jackson.benchmarks.BenchmarkProfile` and identifier-safe short name is `benchmark_profile`. The script resource is `benchmark_profile.nocache.js`. `DashboardServer` sends `Document-Policy: js-profiling` only for the profile page route, and only serves a validated run ID and generated strong name.

`ReportStore.stageBrowserProfileAssets(String runId)` returns an immutable `BrowserProfileAssets` with `getPermutation()` and stages the compiled profile page, GWT scripts, and matching symbol map into that run folder. `ReportStore.browserProfileAsset(String runId, String permutation, String assetName)` and `browserProfileSymbolMap(String runId, String permutation)` return only paths within that staged snapshot. Task 4 calls the staging method when the browser-profile stage begins. `DashboardServer` serves staged files read-only and rejects any run/strong-name pair not present in that snapshot.

- [ ] **Step 1: Add failing workload-plan tests**

`ProfileWorkloadPlanTest` asserts 12 unique workloads per selected size, stable ordering, and no cross-operation workload. Run `mvn -B -pl domino-jackson-benchmarks -Dtest=ProfileWorkloadPlanTest test` and confirm it fails because the plan type is absent.

- [ ] **Step 2: Add the profile-only GWT module and Chrome capture wrapper**

Compile a single Chrome-compatible `safari` permutation with GWT `sso` SingleScriptLinker. Keep dataset creation and warmup outside capture; capture serialize and deserialize in separate loops. Feature-detect `Profiler`; report unsupported/denied capture instead of sending fake or empty success data.

- [ ] **Step 3: Emit per-workload raw traces**

Match trace resources to the profile module's exact strong name, preserve raw stack data, and send `{type,runId,scenario,operation,size,permutation,trace}` to the expected same-origin parent window.

- [ ] **Step 4: Build the diagnostic permutation and verify a Chrome profile smoke**

Run: `mvn -B -pl domino-jackson-benchmarks -am -DskipTests package`. Expected: the profile module links one optimized `safari` permutation and emits its matching symbol map; the packaged diagnostic page runs under Chrome and returns a bounded trace from its GWT workload.

---

### Task 4: Securely store browser profiles and coordinate diagnostic lifecycle

**Files:**
- Modify: `domino-jackson-benchmark-dashboard/src/main/java/org/dominokit/jackson/dashboard/DashboardApi.java`
- Modify: `domino-jackson-benchmark-dashboard/src/main/java/org/dominokit/jackson/dashboard/RunCoordinator.java`
- Modify: `domino-jackson-benchmark-dashboard/src/main/java/org/dominokit/jackson/dashboard/ReportStore.java`
- Create: `domino-jackson-benchmark-dashboard/src/main/java/org/dominokit/jackson/dashboard/GwtProfileAnalyzer.java`
- Create: `domino-jackson-benchmark-dashboard/src/test/java/org/dominokit/jackson/dashboard/BrowserProfileApiTest.java`
- Create: `domino-jackson-benchmark-dashboard/src/test/java/org/dominokit/jackson/dashboard/GwtProfileAnalyzerTest.java`

**Interfaces:**
- Consumes: JVM `jvm-hotspots.json` from Task 2 and GWT `{type,runId,scenario,operation,size,permutation,trace}` from Task 3.
- Produces: `browser-hotspots.json`, raw generated GWT profile files, status snapshot with separate JVM/browser profile states and the staged `permutation`, bounded and schema-validated POST behavior, and per-workload partial errors. Timing results remain persisted if browser profile capture fails.
- API: `POST /api/runs/{id}/browser-profile` accepts exactly one `{scenario,operation,size,permutation,trace}` or one `{scenario,operation,size,error}`. The timing report moves the run to `browser-profile`; this endpoint accepts distinct selected workloads only while that run is active. The coordinator marks complete/partial after all expected `(size,scenario,operation)` keys arrive or fail.

- [ ] **Step 1: Add failing API/store/analyzer tests**

Cover stack trie expansion, self/inclusive counts, symbol-map resolution, method-only declaration locations, unknown symbols, exact active run binding, strong-name mismatch, duplicate/missing workloads, profile body/depth limits, unsupported capture, malicious names, and preserving timing results after profile errors.

- [ ] **Step 2: Run focused tests and confirm failure**

Run `mvn -B -pl domino-jackson-benchmark-dashboard -Dtest='BrowserProfileApiTest,GwtProfileAnalyzerTest' test`. Expected: current API rejects profile traces and the analyzer is absent.

- [ ] **Step 3: Add bounded browser profile report intake and storage**

Add `GwtProfileAnalyzer.analyze(Map<String,Object> envelope, Path symbolMap)` to expand the trace trie, map exact symbol names, calculate CPU shares and representative paths, and count unknown/ambiguous coverage. Add `POST /api/runs/{id}/browser-profile` for one raw profile or one workload failure. Validate selected workload, exact permutation, trace shape and sample bounds; bind writes to the active browser-profile stage; cap each request at 1 MiB and JSON nesting at 16; write raw and summarized artifacts to server-generated names only.

- [ ] **Step 4: Extend lifecycle to distinguish timings, profiling, complete, and partial**

Change a successful timing report to stage `browser-profile` without releasing the active run. Complete when all expected profiles have either been stored or explicitly marked failed; mark the run `partial` if any profile failed, and preserve timings and successful profiles. Keep one active run, timeout, Host/Origin, and artifact confinement guards.

- [ ] **Step 5: Run focused API/store and module tests**

Run: `mvn -B -pl domino-jackson-benchmark-dashboard -Dtest='BrowserProfileApiTest,GwtProfileAnalyzerTest,DashboardApiTest,ReportStoreTest' test`. Expected: all API, symbolication, security, validation, lifecycle, and persistence tests pass; new artifacts appear in run status allowlist.

---

### Task 5: Present code hotspots and finish launcher, docs, and end-to-end verification

**Files:**
- Modify: `domino-jackson-benchmark-dashboard/src/main/resources/web/index.html`
- Modify: `domino-jackson-benchmark-dashboard/src/main/resources/web/dashboard.css`
- Modify: `domino-jackson-benchmark-dashboard/src/main/resources/web/dashboard.js`
- Create: `domino-jackson-benchmark-dashboard/src/main/resources/web/hotspot-view.js`
- Create: `scripts/dashboard-hotspots.test.cjs`
- Modify: `scripts/start-performance-dashboard.sh`
- Modify: `domino-jackson-benchmarks/README.md`
- Add only new dashboard tests if needed; do not modify existing tests.

**Interfaces:**
- Consumes: runtime/workload profile summaries and status from Task 4.
- Produces: accessible **Code hotspots** tables for CPU and JVM allocations, filters for runtime/operation/scenario/size, coverage warnings, sample path details, matched timing links, artifact downloads, and exact unsupported/partial states.
- Exact view helper API: `HotspotView.methodRows(profile)` adds self/inclusive percentages over `profile.sampleCount` and an `exploratory` flag when samples are fewer than 100; `HotspotView.filterProfiles(profiles, filters)` filters on `runtime`, `operation`, `scenario`, and `size`. Browser script exposes the helper as `window.HotspotView` and CommonJS `module.exports` for the Node test.

- [ ] **Step 1: Add failing view-model tests**

Create `hotspot-view.js` as a pure view-model helper and `scripts/dashboard-hotspots.test.cjs` using Node's built-in test runner. Test self/inclusive shares, overlapping inclusive counts, external/unmapped denominator, declaration-location labels, low-sample state (`sampleCount < 100`), and filtering to the selected workload.

- [ ] **Step 2: Run rendering tests and confirm failure**

Run: `node --test scripts/dashboard-hotspots.test.cjs`. Expected: test fails because hotspot view-model functions are missing.

- [ ] **Step 3: Add accessible hotspot tables and workload filters**

Render methods and profiles as text, preserve current timings/artifacts, show percentages with numerator and denominator, disclose call path, and keep GWT method declaration lines distinct from JVM sampled lines. Label JVM allocation bytes as sampled estimates and GWT allocations as unavailable.

- [ ] **Step 4: Update launcher, docs, and status descriptions**

Build and stage the diagnostic GWT profile permutation and symbol map. Document the added profile duration, Chrome requirement, interpretation, sample caveats, unsupported state, and how to rerun an unchanged baseline after a code change.

- [ ] **Step 5: Verify integrated run and all repository tests**

Run a Chrome `BOTH` profile on one size and verify all 12 JVM and 12 GWT profiles map to source methods; verify sample tables, timing preservation, partial profile failure, archive behavior, `bash -n`, `node --check`, and fresh `mvn -B test`. Existing tests must remain unchanged.

---
