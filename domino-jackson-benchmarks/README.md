# Serialization performance benchmarks

These opt-in benchmarks measure complete list serialization and deserialization. They report timings but do not apply performance thresholds. Fixture creation and JSON preparation happen before timed sections. Focused scenarios isolate numeric, text/enum, temporal/large-number, container, and nested fields; `mixed` combines them.

## Run the full benchmark set

From the repository root, run:

```sh
./scripts/run-performance-benchmarks.sh
```

The script builds the JMH jar and optimized GWT bundle, runs all JVM scenarios at both configured sizes in both JMH modes, records payload lengths, and captures separate GC and JFR profiles. It writes a timestamped report folder under `target/performance-reports/`. It also copies the production GWT page into that folder and writes Chrome instructions there. The browser timings still require a manual Chrome run; save its downloaded JSON report into the same run folder.

## JVM (JMH)

Build the runnable JMH jar:

```sh
mvn -pl domino-jackson-benchmarks-jvm -am -DskipTests package
```

Run the default set at 1,000 items and save machine-readable output:

```sh
java -jar domino-jackson-benchmarks-jvm/target/benchmarks.jar '.*(write|read).*' -p size=1000 -wi 1 -i 1 -w 100ms -r 100ms -bm avgt -f 1 -rf json -rff domino-jackson-benchmarks-jvm/target/jvm-smoke.json
```

Use `-p size=10000` for larger lists or a focused method pattern such as `'.*readTemporal.*'`. For allocations and GC, run separately with `-prof gc`. For CPU and allocation stacks, use a separate JFR recording, for example:

```sh
java -XX:StartFlightRecording=filename=domino-jackson-benchmarks-jvm/target/mapper.jfr,settings=profile -jar domino-jackson-benchmarks-jvm/target/benchmarks.jar '.*(write|read).*' -p size=1000
```

JMH treats one full list as one operation. The `size` parameter is the objects-per-operation count. Throughput is shown in operations per millisecond because the runner uses milliseconds; multiply the score by `1000 * size` for objects/second. To report payload sizes without adding work to timed methods, run: `java -cp domino-jackson-benchmarks-jvm/target/benchmarks.jar org.dominokit.jackson.benchmarks.jvm.BenchmarkPayloadReport 1000`. It prints CSV with JSON character counts per scenario. Keep profiled runs separate from baseline runs because profiling adds overhead.

## Manual Chrome (production GWT)

Build the optimized GWT application:

```sh
mvn -pl domino-jackson-benchmarks -am -DskipTests package
```

From the repository root, copy the page and serve the compiled output:

```sh
cp domino-jackson-benchmarks/src/main/webapp/index.html domino-jackson-benchmarks/target/domino-jackson-benchmarks-HEAD-SNAPSHOT/index.html
python3 -m http.server 8000 --directory domino-jackson-benchmarks/target/domino-jackson-benchmarks-HEAD-SNAPSHOT
```

Open `http://localhost:8000/` in Chrome. The URL accepts `size`, `warmups`, and `iterations`, for example `?size=10000&warmups=3&iterations=10`. The page reports average milliseconds per list, JSON character count, and separate write/read objects per second, and downloads a JSON report. Record Chrome version, OS/CPU, JDK used to compile, and URL parameters with the report.

Use Chrome DevTools Performance to capture a separate profile after collecting the baseline. Inspect hot functions and allocation/GC evidence; wall time alone does not identify a cause. Compare scenarios at the same size and report serialize and deserialize separately.

## Report format

| Runtime / scenario | Size | Serialize ms/list | Deserialize ms/list | Write objects/sec | Read objects/sec | JSON chars | Allocation / GC | Profile evidence |
|---|---:|---:|---:|---:|---:|---|---|

Read each scenario as one complete list operation. Lower milliseconds per list means faster elapsed time; higher objects/sec means higher throughput. Compare write with write and read with read at the same size and runtime. JSON characters describe payload length, not UTF-8 bytes. GC allocation is bytes per list operation when using `-prof gc`. Use profiles to identify candidate hot methods or allocations; elapsed time alone does not prove a cause.

The 100 ms command above is a smoke run to check the harness. For steadier local measurements, omit the short `-wi`, `-i`, `-w`, `-r`, and `-bm` overrides so JMH uses the configured warmup and measurement periods, or increase them explicitly.

Report the observed hot stacks or allocation sources as evidence for bottleneck hypotheses. Do not infer a cause from elapsed time alone.
