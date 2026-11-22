# Local Benchmark Dashboard Design

## Intent

Give a developer one localhost webpage to start the JVM/JMH and production GWT/Chrome benchmarks, inspect their combined results, and clear or rerun a report. The dashboard should preserve the existing performance goal: measure, report, and collect bottleneck evidence without performance pass/fail thresholds.

## Goals and constraints

- Run the JVM benchmarks and the real-browser GWT benchmarks from one page.
- Run JVM timing and profiling stages before the GWT browser stage to reduce CPU contention.
- Show progress, errors, and partial results while keeping each report easy to compare.
- Collect baseline JMH results plus the existing focused GC profile and JFR profile on every run.
- Save each run under `target/performance-reports/<run-id>/`.
- Clear the current display without deleting saved report folders; reruns get a new run ID.
- Bind the control service to `127.0.0.1` only. Do not allow access from other machines.
- Keep existing repository tests unchanged and passing.
- Chrome DevTools recordings remain a separate manual diagnostic; the dashboard collects GWT timings from its current Chrome page.

## Approaches

1. **JDK local server plus static dashboard (recommended).** Add a small Java module using the JDK `HttpServer`, with no web framework or runtime dependency. This fits the existing Java/Maven project and can launch a fixed benchmark process safely. A small HTML/JavaScript page handles controls and tables.
2. **Node local server.** This can make browser-side coordination familiar, but introduces a second runtime and package toolchain absent from this repository.
3. **Static browser-only page.** This cannot start the local JVM/Maven process, so it cannot satisfy the one-page JVM control requirement without a separate helper.

## UX and run flow

The dashboard has `Run both`, `Run JVM`, and `Run GWT` actions. The run settings expose the existing list-size presets (1,000 and 10,000) and GWT warmup/measurement counts, with the full set selected by default. Only one run can be active at a time.

For `Run both`, the page shows these stages in order:

1. JMH baseline for every selected scenario and size, in average-time and throughput modes.
2. Focused mixed-workload GC profiling and JFR profiling, saved separately from baseline timing.
3. GWT measurements in the dashboard's Chrome page.
4. Report assembly and completion.

The report begins with run ID, timestamp, JDK, browser, sizes, and repetition settings. It then shows separate JVM and Chrome result tables with scenario, list size, serialize and deserialize duration, throughput, JSON character count, and JVM allocation/GC figures. Raw JMH JSON, GC JSON/log, JFR recordings, and browser JSON are linked from the report. If one stage fails, successful stage results remain visible with a clear partial/failure status and retry action.

`Clear report` resets the current display and active report selection but preserves saved files. `Rerun` starts a fresh run folder with the current settings.

## Architecture

- Add a dashboard Java module and a launcher script. The launcher builds the benchmark artifacts and starts the local server.
- The server binds only to `127.0.0.1`, serves the dashboard and compiled GWT assets, and exposes a narrow run/status/report API.
- The dashboard API accepts typed settings only. The server validates sizes and iteration counts, allows one active run, and constructs a fixed `ProcessBuilder` invocation for the JMH executable. It never accepts an executable, shell command, filesystem path, or raw JMH argument from the page.
- The server creates the run ID and report directory. Filesystem access is constrained beneath `target/performance-reports/`; only known report files are served.
- After the JVM stage completes, the dashboard loads the GWT benchmark in a same-origin iframe. The browser result is tied to the active run ID, validated, and saved by the server with the JVM artifacts.
- The dashboard renders report data as text and semantic tables. It does not execute report HTML.

## Security and reliability

- Require the exact local `Host` and dashboard `Origin` for state-changing requests; do not enable permissive CORS.
- Validate the iframe message origin, source window, active run ID, result schema, scenario names, and numeric ranges.
- Bound request sizes, reject path traversal, and keep a single active run to limit resource exhaustion.
- Treat archived profile output as local machine data and expose it only through the localhost server.

## Acceptance criteria

- One command starts the dashboard and opens or prints its localhost URL.
- `Run both` runs JVM timing and profiles first, then GWT in real Chrome, and renders one complete combined report.
- JVM-only and GWT-only actions work independently.
- A clear action resets the page without deleting prior report folders; rerun creates a fresh report folder.
- Failure in one stage preserves successful results and explains which stage failed.
- Existing tests are not edited; `mvn test` passes unchanged.
- No benchmark timing threshold is added to the normal test or build lifecycle.

## Remaining implementation decisions

- Use the standard Java DOM/JS APIs and semantic HTML; the repository has no dashboard UI framework.
- Start the dashboard at a fixed default port and report a useful error if that port is occupied, rather than silently selecting an unexpected port.
- Keep JVM profile scope consistent with the current benchmark script: mixed workloads at the configured sizes for GC metrics, plus mixed deserialization for JFR.
