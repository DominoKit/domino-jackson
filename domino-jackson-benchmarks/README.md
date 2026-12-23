# Serialization performance benchmarks

These opt-in benchmarks measure complete list serialization and deserialization. They report timings but do not apply performance thresholds. Fixture creation and JSON preparation happen before timed sections. Focused scenarios isolate numeric, text/enum, temporal/large-number, container, and nested fields; `mixed` combines them.

## Local benchmark dashboard

Use Bash, Maven, and a JDK 11 or newer on the same computer as Chrome. The dashboard builds both GWT modules and runs locally. Start it from the repository root.

```sh
./scripts/start-performance-dashboard.sh
```

When the build finishes, open the printed URL, `http://127.0.0.1:8765/`, in Chrome. Use that exact address. The server listens only on your computer. Keep the launcher terminal open and press Ctrl+C there to stop the server. If port 8765 is already in use, stop the application using that port before starting the dashboard.

- **Run both** collects the JVM timing baseline, GC metrics, and per-workload JVM CPU/allocation profiles. It then measures the production GWT bundle and collects a separate Chrome CPU profile for each workload.
- **Run JVM** collects JVM timings, GC metrics, and per-workload CPU/allocation profiles without browser timings.
- **Run GWT** measures the production GWT bundle and collects per-workload Chrome CPU profiles without running JMH.

Select 1,000 objects, 10,000 objects, or 20,000 homes, and combine sizes when useful. The 4,400-home option is the issue #67 control. The 20,000-home option runs only the issue #67 payload and tree-parse comparison to keep that upper-bound browser run focused. Warmups (1 to 10) and measured iterations (1 to 20) apply to the JVM baseline and Chrome timings. Diagnostic profiles run separately from those timings; JVM profiles use short JMH trials and Chrome samples one second per serialize/deserialize workload. Only one run can be active. Keep the Chrome tab open and visible through both browser stages. If Chrome profiling is unavailable or the browser does not submit every profile within five minutes, the dashboard reports the missing profiles and keeps the timings and profiles already collected.

For issue #67, select **4,400 homes (issue #67)** for the original control. The issue payload also runs at **10,000** and **20,000 homes** as stress cases. These use a generated `Issue67Results` fixture with mixed integer/long/decimal/boolean/string/array fields and a long description per record. The report includes the exact generated JSON character count, mapper read/write timings, and a separately labeled `JSONParser` generic-tree parse time for the same JSON. The tree parse is only a parser comparison; it does not build the same typed home objects. The fixture is synthetic because the issue's original response body is not available in the demo repository, so treat matching the reported 8 MB size as an approximation. The separate **String edge cases** workload stresses escaped/control/Unicode/empty/null and long values for the full 1,000, 4,400, and 10,000 standard suites.

The report shows timings and a **Code hotspots** section. Filter hotspot profiles by runtime, operation, scenario, and list size. Each method row shows self samples (where samples end) and inclusive samples (samples on that method's call path), both as counts and percentages of all collected samples. Inclusive counts overlap across rows. Unmapped/external samples stay in the denominator. Fewer than 100 samples are marked exploratory. JVM source lines are sampled locations; GWT source lines are Java declaration locations resolved from the exact compiled symbol map. JVM allocation sites are weighted sampling estimates, not exact totals. GWT allocation profiling is unavailable. Compare serialization with serialization and deserialization with deserialization at the same list size. JSON length is in characters. Treat timing differences as leads; use call paths and allocation samples as evidence before reporting a cause. If browser sampling is unsupported, timings are still saved and the report explains why source-level GWT profiles are absent.

Reports and logs are saved under `target/performance-reports/<run-id>/`. The dashboard links summaries and raw artifacts, including JMH and GC JSON, payload CSVs, JVM JFR files, Chrome traces, the exact GWT symbol map, and process logs. If a profile fails, the report identifies the workload and keeps available timings and profiles. **Clear report** resets the page and preserves the saved files. **Rerun** uses the last run mode and current settings and writes to a new directory. After a server restart, previous runs are available as files in the report directory.

## Run the full benchmark set

From the repository root, run:

```sh
./scripts/run-performance-benchmarks.sh
```

The script builds the JMH jar and both optimized GWT bundles, runs all JVM scenarios at both configured sizes in both JMH modes, records payload lengths, and captures separate GC and per-workload JFR profiles. It writes a timestamped report folder under `target/performance-reports/`. The standalone script does not launch Chrome; use the dashboard when you also need browser timings and Chrome CPU profiles.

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

Use the local dashboard for the compiled diagnostic profile module and automatic symbol mapping. Chrome's self-profiler API is feature-detected; if unavailable or denied, the timing report is still retained and the profile workload is marked failed. Inspect mapped methods and call paths; wall time alone does not identify a cause. Compare scenarios at the same size and report serialize and deserialize separately.

## Report format

| Runtime / scenario | Size | Serialize ms/list | Deserialize ms/list | Write objects/sec | Read objects/sec | JSON chars | Allocation / GC | Profile evidence |
|---|---:|---:|---:|---:|---:|---|---|

Read each scenario as one complete list operation. Lower milliseconds per list means faster elapsed time; higher objects/sec means higher throughput. Compare write with write and read with read at the same size and runtime. JSON characters describe payload length, not UTF-8 bytes. GC allocation is bytes per list operation when using `-prof gc`. Use profiles to identify candidate hot methods or allocations; elapsed time alone does not prove a cause.

The 100 ms command above is a smoke run to check the harness. For steadier local measurements, omit the short `-wi`, `-i`, `-w`, `-r`, and `-bm` overrides so JMH uses the configured warmup and measurement periods, or increase them explicitly.

Report the observed hot stacks or allocation sources as evidence for bottleneck hypotheses. Do not infer a cause from elapsed time alone.
