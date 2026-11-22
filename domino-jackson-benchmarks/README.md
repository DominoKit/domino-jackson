# Serialization performance benchmarks

These opt-in benchmarks measure complete list serialization and deserialization. They report timings but do not apply performance thresholds. Fixture creation and JSON preparation happen before timed sections. Focused scenarios isolate numeric, text/enum, temporal/large-number, container, and nested fields; `mixed` combines them.

## Local benchmark dashboard

Use Bash, Maven, and a JDK 11 or newer on the same computer as Chrome. Start the dashboard from the repository root.

```sh
./scripts/start-performance-dashboard.sh
```

When the build finishes, open the printed URL, `http://127.0.0.1:8765/`, in Chrome. Use that exact address. The server listens only on your computer. Keep the launcher terminal open and press Ctrl+C there to stop the server. If port 8765 is already in use, stop the application using that port before starting the dashboard.

- **Run both** collects JVM timing, GC metrics, and a JFR recording, then measures the production GWT bundle in the open Chrome tab.
- **Run JVM** collects the same JVM measurements and profiles without browser timings.
- **Run GWT** measures the production GWT bundle in Chrome without running JMH.

Select 1,000 objects, 10,000 objects, or both. Warmups (1 to 10) and measured iterations (1 to 20) apply to the JVM baseline and Chrome timings. GC and JFR profiling use their own shorter settings. Only one run can be active. Keep the Chrome tab open and visible through the browser stage. If the browser does not submit results within five minutes of that stage starting, the dashboard reports a failure and keeps any completed JVM results.

The report shows JVM and Chrome results separately. Compare serialization and deserialization at the same list size to find which scenarios to investigate. JSON length is in characters. Use the mixed workload allocation and GC metrics and the JFR deserialization recording to investigate JVM bottlenecks. For Chrome, capture a separate DevTools Performance recording when you need to attribute a slowdown to specific functions or garbage collection. Treat timing differences as leads and check profile stacks before reporting a cause.

Reports and logs are saved under `target/performance-reports/<run-id>/`. The dashboard links available raw artifacts, including JMH and GC JSON, payload CSVs, JFR, process logs, and browser JSON. If a stage fails, the progress panel identifies it and the report keeps available results. **Clear report** resets the page and preserves the saved files. **Rerun** uses the last run mode and the current settings and writes to a new directory. After a server restart, previous runs are available as files in the report directory.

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
