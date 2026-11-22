# Performance Benchmarks Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add opt-in JVM and real Chrome benchmarks that measure generated mapper serialization and deserialization and collect evidence for performance bottleneck analysis.

**Architecture:** Add a benchmark fixtures/browser Maven module with generated mappers and a separately shaded JMH module that depends on it. The separate JVM module keeps JMH-generated sources outside GWT compilation. The standard test lifecycle does not execute the benchmarks.

**Tech Stack:** Java 11, Maven, Domino Jackson annotation processor/runtime, JMH, GWT Maven Plugin, Chrome DevTools, JFR.

**Spec:** `docs/superpowers/specs/2026-11-22-performance-benchmarks-design.md`

## Global Constraints

- Keep benchmark dependencies and long runs out of normal `mvn test` and CI pass/fail checks.
- Do not add performance thresholds or assertions on elapsed time.
- Do not modify, disable, or skip any existing test; the full existing repository test suite must pass unchanged.
- Measure JVM and real Chrome separately; do not treat HtmlUnit as browser performance.
- Keep input object/JSON setup outside measured sections.
- Keep machine-specific result files under `domino-jackson-benchmarks/target/` and out of version control.
- Keep source and generated mapper code compatible with Java 11 and the project's GWT client constraints.

## Review Focus

- Input preparation can contaminate timings; pin fixture and JSON generation to trial setup outside measured methods.
- Repeated deserialization must use the same prebuilt JSON and consume the returned graph so work is measured and retained.
- Focused field groups must actually isolate datatype work; avoid populating one mixed DTO with null fields and calling that a per-type benchmark.
- Browser timings must use optimized compiled GWT output in Chrome, not HtmlUnit or dev mode.
- Profiling overhead can distort timings; collect profiles separately and label them as profiles, not baseline timings.

---

### Task 1: Add benchmark module and representative model fixtures

**Files:**
- Modify: `pom.xml` — add `domino-jackson-benchmarks` after `domino-jackson-processor` in the reactor.
- Create: `domino-jackson-benchmarks/pom.xml` — benchmark fixture dependencies, annotation processor configuration, and GWT module configuration.
- Create: `domino-jackson-benchmarks-jvm/pom.xml` — JMH dependencies, annotation processor, and shaded runnable jar at `target/benchmarks.jar`.
- Create: `domino-jackson-benchmarks/src/main/java/org/dominokit/jackson/benchmarks/model/BenchmarkMappers.java`
- Create: `domino-jackson-benchmarks/src/main/java/org/dominokit/jackson/benchmarks/model/NumericBenchmarkBean.java`
- Create: `domino-jackson-benchmarks/src/main/java/org/dominokit/jackson/benchmarks/model/TextEnumBenchmarkBean.java`
- Create: `domino-jackson-benchmarks/src/main/java/org/dominokit/jackson/benchmarks/model/TemporalBenchmarkBean.java`
- Create: `domino-jackson-benchmarks/src/main/java/org/dominokit/jackson/benchmarks/model/ContainerBenchmarkBean.java`
- Create: `domino-jackson-benchmarks/src/main/java/org/dominokit/jackson/benchmarks/model/LargeBenchmarkBean.java`
- Create: `domino-jackson-benchmarks/src/main/java/org/dominokit/jackson/benchmarks/model/NestedBenchmarkBean.java`
- Create: `domino-jackson-benchmarks/src/main/java/org/dominokit/jackson/benchmarks/model/BenchmarkEnum.java`
- Create: `domino-jackson-benchmarks/src/main/java/org/dominokit/jackson/benchmarks/model/BenchmarkDataFactory.java`
- Create: `domino-jackson-benchmarks/src/test/java/org/dominokit/jackson/benchmarks/model/BenchmarkDataFactoryTest.java` — fast deterministic fixture checks only; it does not run timing benchmarks.

**Interfaces:**
- Consumes: `domino-jackson` runtime and `domino-jackson-processor` annotation processor.
- Produces: deterministic builders for numeric, text/enum, temporal/large-number, container, nested-object, and mixed-object lists; generated `ObjectMapper` instances for each list type.

- [x] **Step 1: Define model fixtures and fixed-shape mapper interfaces**

Include primitive and boxed numeric/boolean fields, strings, enums, `BigInteger`, `BigDecimal`, dates, arrays, lists, maps, and nested beans. Add one mapper per list type in `BenchmarkMappers.java`. Keep focused model types in their own classes so focused runs do not include unrelated null fields; `LargeBenchmarkBean` combines all groups.

- [x] **Step 2: Write the fixture test before implementing the data factory**

Test that `BenchmarkDataFactory.mixedBeans(size, seed)` returns the requested count, populates representative datatype groups, and returns repeatable records for the same seed and size. Run the test and confirm it fails because the factory is not implemented.

- [x] **Step 3: Implement deterministic fixture factories**

Implement `mixedBeans(int size, long seed)` and the focused group factory methods. Generate varied values; prepare both object lists and serialized input JSON in caller setup, not benchmark methods. Run the fixture test and confirm it passes.

- [x] **Step 4: Compile the benchmark module and generated mappers**

Run: `mvn -pl domino-jackson-benchmarks -am -DskipTests compile`

Expected: runtime, processor, benchmark fixtures, and generated mapper classes compile; no benchmark executes during the normal test lifecycle.

---

### Task 2: Add the opt-in JMH JVM benchmark

**Files:**
- Create: `domino-jackson-benchmarks-jvm/src/main/java/org/dominokit/jackson/benchmarks/jvm/JacksonMapperBenchmark.java`
- Create: `domino-jackson-benchmarks-jvm/pom.xml` — isolated JMH annotation processing and runnable shaded output at `target/benchmarks.jar`.

**Interfaces:**
- Consumes: generated mappers and fixture factories from Task 1.
- Produces: `writeNumeric`, `readNumeric`, `writeTextEnum`, `readTextEnum`, `writeTemporal`, `readTemporal`, `writeContainers`, `readContainers`, `writeNested`, `readNested`, `writeMixed`, and `readMixed`; each measures one complete list operation; list size gives objects/op, and a separate report prints JSON character counts.

- [x] **Step 1: Add JMH state with list-size parameters**

Use an `@Param` field named `size` with defaults `1000` and `10000`. `@Setup(Level.Trial)` prepares each model list and its JSON once per trial.

- [x] **Step 2: Add separate serialization and deserialization benchmarks**

Return or consume the serialized `String` and deserialized `List` so the JVM cannot eliminate the work. Do not add timing assertions.

- [x] **Step 3: Configure JMH output and profiling options**

Run both `Mode.AverageTime` and `Mode.Throughput` for each operation. Support human-readable output and JMH JSON output; include list size as a parameter so objects/op is explicit; use `BenchmarkPayloadReport` to record JSON character counts outside timed methods. Throughput is reported in operations/ms, from which objects/sec can be derived. Document `-prof gc` for allocation/GC metrics and a separate JFR run for CPU/allocation stacks. Default runs should be short and configurable; profiling runs remain separate.

- [x] **Step 4: Smoke-run the JVM benchmark**

Run: `java -jar domino-jackson-benchmarks-jvm/target/benchmarks.jar '.*(write|read).*' -p size=1000 -wi 1 -i 1 -f 1 -rf json -rff domino-jackson-benchmarks/target/jvm-smoke.json`

Expected: each selected operation emits elapsed time and throughput without a threshold; the JSON result file includes the benchmark parameters.

---

### Task 3: Add the production GWT benchmark page for manual Chrome runs

**Files:**
- Create: `domino-jackson-benchmarks/src/main/java/org/dominokit/jackson/benchmarks/Benchmark.gwt.xml`
- Create: `domino-jackson-benchmarks/src/main/java/org/dominokit/jackson/benchmarks/browser/BrowserBenchmarkEntryPoint.java`
- Create: `domino-jackson-benchmarks/src/main/webapp/index.html`
- Modify: `domino-jackson-benchmarks/pom.xml` — configure the GWT application module and compiler output.

**Interfaces:**
- Consumes: the same GWT-compatible models, generated mappers, and deterministic fixtures from Task 1.
- Produces: a browser page that displays per-scenario read/write elapsed time, operations and objects per second, JSON characters, separate write/read objects per second, and run parameters, and can download the timing table as JSON.

- [x] **Step 1: Add the browser entrypoint and input controls**

Allow list size and warmup/measured iteration counts to be changed from the page URL or controls. Use the same default sizes as the JVM run.

- [x] **Step 2: Measure operations using the browser performance clock**

Run warmups, then time complete serialization and deserialization phases separately with `performance.now()`. Create model fixtures and input JSON before each measured phase; render and console-log results after timing.

- [x] **Step 3: Compile optimized GWT output**

Configure `Benchmark.gwt.xml` with source paths for `model` and `browser`; the separate JVM Maven module keeps JMH sources out of GWT compilation. Run: `mvn -pl domino-jackson-benchmarks -am -DskipTests package` (the configured GWT compile goal produces the production browser artifact).

Expected: a production-compiled browser artifact is written under the benchmark module's `target/` directory.

- [ ] **Step 4: Run manually in Chrome and capture a timing report**

Serve the compiled output over local HTTP, open the page in Chrome, run the default and focused datatype scenarios, and download the JSON timing report. Capture a separate Chrome DevTools Performance recording for hotspot analysis; do not use timings from the profiled run as the baseline.

---

### Task 4: Document execution and bottleneck analysis

**Files:**
- Create: `domino-jackson-benchmarks/README.md`

**Interfaces:**
- Consumes: both runners and profiling commands from Tasks 2 and 3.
- Produces: repeatable local commands and an interpretation guide for sharing benchmark findings.

- [x] **Step 1: Document JVM run and result metrics**

Show commands for default and focused JMH runs, JSON output, `-prof gc`, and JFR. Explain how to compare per-list elapsed time, throughput, JSON character count, allocation/op, GC time, and top CPU/allocation stacks.

- [x] **Step 2: Document manual Chrome workflow**

Show production compile, local HTTP serving, Chrome run, DevTools CPU profile capture, and where the page records timings. Record browser/version, CPU, JDK for build, list size, and run parameters.

- [x] **Step 3: Explain how to report findings**

Include a short table format for workload, list size, serialize time, deserialize time, objects/sec, JSON characters, allocation/GC metrics where applicable, and profile evidence. State that measured hot stacks/allocations support bottleneck hypotheses; wall time alone does not establish a cause.

- [x] **Step 4: Verify opt-in isolation and output files**

Run: `mvn test`

Expected: the existing project suite completes without invoking JMH or the browser benchmark. Confirm `mvn -pl domino-jackson-benchmarks -am -DskipTests package` still builds the benchmark module.

---
