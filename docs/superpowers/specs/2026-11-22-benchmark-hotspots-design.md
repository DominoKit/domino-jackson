# JVM and GWT Benchmark Hotspot Profiling

## Intent

Turn benchmark runs into actionable optimization evidence. A maintainer should be able to select a runtime, workload, operation, and size, then see the methods and call paths that consumed CPU and, on the JVM, the allocation sites that contributed sampled allocation volume.

## Current gap

The dashboard reports elapsed time and throughput. Its JVM profile is a single JFR recording for `readMixed` at the first selected size, and the page links to that raw file without interpreting it. Browser runs report elapsed time but do not collect call stacks. The optimized GWT build already emits strong-name-specific symbol maps that map generated function names to Java class, method, source path, and declaration line.

## Goals

- Keep existing unprofiled JVM and GWT timings as the before/after comparison baseline.
- In a separate diagnostic pass, collect CPU profiles for each selected size, each of the six scenarios, and both serialization and deserialization on both runtimes.
- Attribute JVM samples to JMH benchmark worker stacks and GWT samples to methods from the exact compiled permutation.
- Show self samples, inclusive stack samples, sample counts, denominators, source location, and representative call paths.
- Show JFR sampled allocation estimates separately from CPU samples and existing GC bytes-per-operation metrics.
- Preserve successful timing and profile artifacts when a later diagnostic step fails; clearly show missing, low-sample, and unmapped coverage.
- Keep the local-only dashboard boundary and do not edit existing repository tests or add performance thresholds to `mvn test`.

## Non-goals

- Claim a profile proves a method is the cause of a slowdown or automatically change library code.
- Collect browser allocation stacks in this version; the in-page Chrome sampler provides CPU samples only.
- Replace the existing optimized GWT timing build with the diagnostic build.
- Require Chrome remote debugging, a third-party native profiler, or an external service.

## Approaches considered

1. **JFR plus a same-page GWT diagnostic build (selected).** Use JMH's built-in JFR profiler for JVM workloads. For GWT, compile a diagnostic module with the single-script linker so its optimized code executes in the page realm that owns the in-page sampler. Resolve the generated symbols using that module's exact GWT symbol map. This preserves dashboard-triggered capture in ordinary Chrome and avoids a remote-debugging endpoint. It adds a diagnostic GWT compilation and the browser sampler is Chrome-specific.
2. **Chrome DevTools Protocol.** Profile the existing optimized bundle and optionally collect allocation data. This needs a separately launched Chrome with a remote-debugging endpoint and a controlled browser lifecycle; CDP is high privilege and is not a stable public API.
3. **Manual DevTools profile import.** Avoid a profiler integration, but requires a separate recording and file import for each run, so the dashboard cannot produce a combined report itself.

## Profiling and report behavior

1. Complete baseline JVM measurements, GC metrics, and existing GWT timings without profiling enabled.
2. Run separate JVM JMH profile trials. Each recording covers one benchmark method and one list size; fixture setup and JMH warmup are outside measured JFR samples.
3. After baseline browser timings, load the diagnostic GWT module. Generate input and warm up first, then profile each serialize/deserialize operation independently. Do not include fixture creation, warmup, result rendering, or reporting in the sampled region.
4. Keep profile progress separate from timing progress. A failed profile must not erase its baseline row or other completed profiles.

Each profile summary identifies runtime, operation, scenario, size, total CPU sample count, samples containing Domino Jackson code, and methods. A method row includes qualified name and descriptor, source path and line, self sample count, inclusive sample count, shares over all samples, and an example call path. A method is self when it is the sampled leaf. It is inclusive when it appears at least once in a sample stack; inclusive rows overlap and must not be summed. External, native, and unmapped samples remain in the denominator and their share is visible.

JVM allocation summaries use JFR `ObjectAllocationSample` weights and are labeled estimated when the active JDK profile emits those events. If it emits none, show allocation-site profiling as unavailable rather than zero; existing GC allocations per operation remain a separate measurement. GWT browser allocation data is explicitly unavailable in this version. GWT source locations come from the symbol map for the exact diagnostic permutation and are labeled as Java declaration locations; unresolved and ambiguous symbols remain visible as unmapped.

The report places a **Code hotspots** section below run metadata, with filters for runtime, operation, scenario, and size. It defaults to the slowest operation with usable profile coverage. It retains timing tables and links each profile to its raw evidence. Profiles with fewer than 100 samples are marked exploratory; this display hint never creates a pass/fail result. The GWT diagnostic pass profiles each workload for one second at a 10 ms target interval; the JMH JFR pass uses the existing single-fork, one-warmup, two-measurement profile settings.

## Constraints and security

- Keep the server bound to `127.0.0.1`; retain exact Host/Origin checks and active-run binding.
- Accept only bounded, schema-validated profile summaries from the active run. Do not accept arbitrary paths, filenames, or JFR artifact names from the browser.
- Preserve generated run directories under `target/performance-reports/<run-id>/` and allowlist new artifacts.
- Serve `Document-Policy` profiling permission only on the local GWT diagnostic route. If Chrome does not expose the sampler, retain baseline timings and mark GWT profiling unavailable.
- Keep the dashboard and benchmark module Java 11 compatible. GWT compilation retains the repository's existing source level and optimized build settings.

## Acceptance criteria

- One dashboard run shows separate baseline timings and profile summaries for both JVM and GWT.
- Every selected size has profiles for all six scenarios and both operations, or a clear per-workload error/unavailable state.
- JVM sample attribution uses the JMH worker thread, and GWT symbolication uses the exact strong-name symbol map from its diagnostic build.
- Self/inclusive definitions, sample denominators, mapping coverage, and sampled allocation caveats are visible.
- Profiles and timings are saved with the run; reruns create fresh folders; clear does not delete evidence.
- Existing tests remain unchanged and `mvn test` passes.

## Evidence and references

- Existing exploratory JFR recording: `target/performance-reports/c43a28da-8010-4107-9df2-314c9096e952/read-mixed.jfr`. In the `readMixed` worker, `NonBufferedJsonReader.nextQuotedValue` appeared in 58/200 stacks and was the sampled leaf in 14/200. This recording includes warmup and is only a lead for investigation.
- Existing GWT symbol maps: `domino-jackson-benchmarks/target/gwt/deploy/benchmark/symbolMaps/*.symbolMap`.
- [JMH 1.37 JavaFlightRecorderProfiler](https://javadoc.io/doc/org.openjdk.jmh/jmh-core/1.37/org/openjdk/jmh/profile/JavaFlightRecorderProfiler.html)
- [JS Self-Profiling API specification](https://wicg.github.io/js-self-profiling/)
- [GWT SingleScriptLinker source](https://github.com/gwtproject/gwt/blob/main/dev/core/src/com/google/gwt/core/linker/SingleScriptLinker.java)
