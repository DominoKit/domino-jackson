# Domino Jackson Performance Benchmarks

## Intent

Add an opt-in way to measure generated mapper serialization and deserialization for large lists of rich objects on the JVM and in a real Chrome browser. The goal is to find likely bottlenecks and gather profiling evidence about their causes. These benchmarks must not set pass/fail performance thresholds or run as part of the normal test suite.

## Goals

- Measure serialization and deserialization separately.
- Cover representative field types in focused cases and in one mixed, realistic object graph.
- Run configurable list sizes, with 1,000 and 10,000 objects as initial defaults.
- Report elapsed time, operations and objects per second, JSON size, and JVM allocation/GC data where available.
- Keep JVM and browser results separate and record runtime/browser, JDK, benchmark parameters, and build mode with each result.
- Provide CPU/allocation profiles that can be used to explain hot methods and allocation sources.
- Keep benchmark execution opt-in and separate from `mvn test` and CI pass/fail checks.

## Non-goals

- Enforcing a performance budget or comparing results as a CI gate.
- Treating HtmlUnit timing as browser timing.
- Automatically claiming a root cause from elapsed time alone. Profiles provide evidence; interpreting them remains part of the review.
- Comparing JVM and browser numbers directly.

## Constraints and current project setup

- The project has `domino-jackson` runtime and `domino-jackson-processor` modules, Java 11 compatibility, Maven, and JUnit 4 tests.
- Generated mapper tests currently live in the processor module. The runtime module contains GWT client tests, which run in HtmlUnit by default.
- There is no existing benchmark or Selenium/WebDriver setup.
- The benchmark is being developed on branch `benchmark`.

## Approaches considered

1. **JMH plus a manual Chrome benchmark page (selected).** Put both benchmark entry points and their shared DTO fixtures in a benchmark-only module that depends on the runtime and processor. Use JMH for controlled JVM runs and a production-compiled GWT entry point for manual Chrome runs. This keeps the generated mappers and data shapes aligned while keeping extra dependencies and long runs out of normal tests.
2. **Timed JUnit tests in existing modules.** This would be smaller, but ordinary JUnit timing lacks reliable warmup/fork controls, and the current GWT test path uses HtmlUnit. It would give weak evidence for the user's performance and cause-analysis goals.
3. **Selenium-driven browser benchmarks.** This could automate Chrome runs, but the repository has no WebDriver setup. It adds environment and dependency requirements without helping the initial local investigation, so manual Chrome is preferred.

## Proposed design

Create a GWT-compatible fixtures/browser Maven module after the existing runtime and processor modules, plus a JVM JMH module that depends on it. This keeps JMH generated sources out of the GWT compiler inputs. It will contain a shared, annotated `LargeBenchmarkBean` model and generated mapper, with fields covering primitive and boxed numbers/booleans, strings, enums, `BigInteger`, `BigDecimal`, dates, arrays, nested beans, lists, and maps. A deterministic data builder will create focused type-group datasets and a mixed object graph. Setup and JSON preparation happen outside measured operations.

The JVM entry point uses JMH with warmup, measured iterations, and forks. It measures whole-list `write` and `read` operations separately for each focused type group and for the mixed graph. JMH output records latency/throughput and uses the size parameter as objects per operation. A separate payload report derives JSON character counts outside timed methods. The GC profiler reports allocation and collection data. A separate JFR run records CPU and allocation stacks for hotspot analysis.

The browser entry point is compiled in production mode as a GWT module and opened manually in Chrome from a local static server. It uses `performance.now()` to measure separate serialization and deserialization phases, with warmup iterations before recording results. The page prints a result table containing list size, elapsed time, separate write/read objects per second, and JSON character count. Chrome DevTools Performance recordings are captured in a separate profiling run; profiled timings are labeled separately because profiling adds overhead.

Both runners print the workload parameters and environment details alongside results. The default workload remains bounded for local runs; list size and repetition counts can be changed from command-line or page parameters. No benchmark is registered in JUnit's normal suite.

## Assumptions left to the builder

- Use the smallest JMH version and plugin configuration compatible with the project's Java 11 target and Maven setup.
- Use Chrome's optimized production GWT output for timing, and retain source maps or other available mapping support for reading profiles.
- Keep initial benchmark defaults short enough for local investigation; profiling runs can be invoked separately from timing runs.
- Store raw JVM output and browser results as local artifacts under the benchmark module's `target/` directory; do not commit machine-specific results.

## Success criteria

- One opt-in command runs the JVM benchmarks and reports separate read/write results for the focused and mixed workloads without thresholds.
- One documented local workflow compiles and serves the GWT benchmark page for manual Chrome runs.
- JVM profiling instructions produce CPU/allocation evidence; Chrome DevTools can map hot JavaScript work to generated mapper/runtime code as available.
- The normal `mvn test` suite does not run benchmarks or depend on JMH, Chrome, or profiling tools. Existing tests are not modified.
