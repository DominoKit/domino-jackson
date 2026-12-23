/*
 * Copyright © 2019 Dominokit
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.dominokit.jackson.dashboard;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Runs the fixed JVM benchmark command and owns the lifecycle of each dashboard run. */
final class RunCoordinator implements AutoCloseable {
  private static final Set<String> JVM_STAGES = Set.of("build", "jvm", "payload", "gc", "jfr");
  private static final String STAGE_PREFIX = "DASHBOARD_STAGE=";
  private static final String PROFILE_WORKLOAD_PREFIX = "DASHBOARD_PROFILE_WORKLOAD=";
  private static final String PROFILE_FAILED_PREFIX = "DASHBOARD_PROFILE_FAILED=";
  private static final String PROFILE_ANALYSIS_FAILED = "DASHBOARD_PROFILE_ANALYSIS_FAILED";
  private static final Pattern PROFILE_WORKLOAD =
      Pattern.compile(
          "(1000|4400|10000|20000):(numeric|text-enum|string-edge|temporal|containers|nested|mixed|issue-67-dataset|issue-67-jsonparser-tree-parse):"
              + "(serialize|deserialize)");
  private static final Set<String> SCENARIOS =
      Set.of("numeric", "text-enum", "string-edge", "temporal", "containers", "nested", "mixed");
  private static final Set<String> ISSUE_67_SCENARIOS =
      Set.of("issue-67-dataset", "issue-67-jsonparser-tree-parse");
  private static final int MAX_OUTPUT_TAIL = 8192;

  private final Path repository;
  private final ReportStore reports;
  private final ScheduledExecutorService worker = Executors.newSingleThreadScheduledExecutor();
  private final Map<String, Run> runs = new LinkedHashMap<>();
  private Run active;
  private Process currentProcess;
  private boolean closed;

  RunCoordinator(Path repository, ReportStore reports) {
    this.repository = repository;
    this.reports = reports;
  }

  synchronized Map<String, Object> start(RunRequest request) throws IOException {
    if (active != null) {
      throw new IllegalStateException("A benchmark run is already active");
    }
    Run run = new Run(reports.createRun(), request);
    active = run;
    runs.put(run.id, run);
    if (request.getMode() == RunMode.GWT) {
      awaitBrowser(run);
    } else {
      worker.execute(() -> runJvm(run));
    }
    return snapshot(run);
  }

  synchronized Optional<Map<String, Object>> find(String id) {
    return Optional.ofNullable(runs.get(id)).map(this::snapshot);
  }

  synchronized RunRequest browserRequest(String id) {
    return activeBrowserRun(id).request;
  }

  synchronized Map<String, Object> saveBrowserReport(String id, String body) throws IOException {
    Run run = activeBrowserRun(id);
    reports.saveBrowserReport(id, body);
    run.browserDeadline.cancel(false);
    awaitBrowserProfile(run);
    return snapshot(run);
  }

  synchronized RunRequest browserProfileRequest(String id) {
    return activeBrowserProfileRun(id).request;
  }

  synchronized Map<String, Object> saveBrowserProfile(
      String id, DashboardApi.BrowserProfile profile, String body, Map<String, Object> summary)
      throws IOException {
    Run run = activeBrowserProfileRun(id);
    String key = profileKey(profile.size, profile.scenario, profile.operation);
    if (!run.request.getSizes().contains(profile.size)) {
      throw new IllegalArgumentException("Unexpected browser profile workload");
    }
    if (run.browserProfileReceived.contains(key)) {
      throw new IllegalStateException("Browser profile workload was already submitted");
    }
    if (profile.error == null && !run.browserProfilePermutation.equals(profile.permutation)) {
      throw new IllegalArgumentException("Browser profile permutation does not match this run");
    }
    String artifactName =
        "gwt-profile-" + profile.size + "-" + profile.scenario + "-" + profile.operation + ".json";
    if (profile.error == null) {
      List<Map<String, Object>> updated = new ArrayList<>(run.browserProfileSummaries);
      updated.add(summary);
      reports.saveBrowserProfile(id, artifactName, body, updated);
      run.browserProfileSummaries.add(summary);
    } else {
      reports.saveBrowserProfileFailure(id, artifactName, body);
      run.browserProfileFailures.add(key);
      run.browserProfileError = "One or more GWT browser profiles could not be collected";
    }
    run.browserProfileReceived.add(key);
    run.browserProfileWorkload = key;
    if (run.browserProfileReceived.size() == expectedBrowserProfileCount(run)) {
      run.stage = "complete";
      if (!run.browserProfileFailures.isEmpty() || run.jvmProfileError != null) {
        String error =
            run.browserProfileError != null ? run.browserProfileError : run.jvmProfileError;
        finish(run, "partial", error);
      } else {
        finish(run, "complete", null);
      }
    }
    return snapshot(run);
  }

  private Run activeBrowserRun(String id) {
    if (active == null || !active.id.equals(id) || !active.stage.equals("browser")) {
      throw new IllegalStateException("This run is not waiting for a browser report");
    }
    return active;
  }

  private Run activeBrowserProfileRun(String id) {
    if (active == null || !active.id.equals(id) || !active.stage.equals("browser-profile")) {
      throw new IllegalStateException("This run is not waiting for browser profiles");
    }
    return active;
  }

  private void awaitBrowser(Run run) {
    run.stage = "browser";
    run.browserDeadline = worker.schedule(() -> browserTimedOut(run), 5, TimeUnit.MINUTES);
  }

  private void awaitBrowserProfile(Run run) {
    run.stage = "browser-profile";
    try {
      run.browserProfilePermutation = reports.stageBrowserProfileAssets(run.id).getPermutation();
      run.browserProfileDeadline =
          worker.schedule(() -> browserProfileTimedOut(run), 5, TimeUnit.MINUTES);
    } catch (IOException exception) {
      run.browserProfileError = "Could not stage the GWT diagnostic page and symbol map";
      run.stage = "complete";
      // The profile bundle is a build-time optional artifact. Keep a completed timing report usable
      // when a developer starts the dashboard without first building the diagnostic permutation.
      if (run.jvmProfileError != null) {
        finish(run, "partial", run.jvmProfileError);
      } else {
        finish(run, "complete", null);
      }
    }
  }

  private synchronized void browserTimedOut(Run run) {
    if (active == run) {
      fail(run, "Chrome did not submit a browser report within five minutes");
    }
  }

  private synchronized void browserProfileTimedOut(Run run) {
    if (active == run && run.stage.equals("browser-profile")) {
      run.browserProfileError = "Chrome did not submit all GWT profiles within five minutes";
      run.stage = "complete";
      finish(run, "partial", run.browserProfileError);
    }
  }

  private static int expectedBrowserProfileCount(Run run) {
    return run.request.getSizes().stream()
        .mapToInt(
            size ->
                (size == 20000 ? 0 : SCENARIOS.size() * 2)
                    + (size == 4400 || size == 10000 || size == 20000 ? 3 : 0))
        .sum();
  }

  private static String profileKey(int size, String scenario, String operation) {
    return size + ":" + scenario + ":" + operation;
  }

  private void runJvm(Run run) {
    Process process = null;
    Integer exitCode = null;
    String error = null;
    try (BufferedWriter log = reports.openProcessLog(run.id)) {
      process = launch(run);
      if (process == null) {
        return;
      }
      try (BufferedReader output =
          new BufferedReader(
              new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
        String line;
        while ((line = output.readLine()) != null) {
          log.write(line);
          log.newLine();
          log.flush();
          recordOutput(run, line);
        }
      }
      exitCode = process.waitFor();
    } catch (IOException exception) {
      error = "Could not run the JVM benchmarks: " + exception.getMessage();
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
      error = "JVM benchmarks were interrupted";
    } finally {
      if (process != null && process.isAlive()) {
        stopProcess(process);
      }
    }
    jvmFinished(run, exitCode, error);
  }

  private synchronized Process launch(Run run) throws IOException {
    if (closed) {
      return null;
    }
    String sizes =
        run.request.getSizes().stream()
            .distinct()
            .map(String::valueOf)
            .collect(Collectors.joining(","));
    currentProcess =
        new ProcessBuilder(
                "bash",
                repository.resolve("scripts/run-performance-benchmarks.sh").toString(),
                "--run-id",
                run.id,
                "--sizes",
                sizes,
                "--warmups",
                Integer.toString(run.request.getWarmups()),
                "--iterations",
                Integer.toString(run.request.getIterations()))
            .directory(repository.toFile())
            .redirectErrorStream(true)
            .start();
    return currentProcess;
  }

  private synchronized void recordOutput(Run run, String line) {
    if (line.startsWith(STAGE_PREFIX)) {
      String stage = line.substring(STAGE_PREFIX.length());
      if (JVM_STAGES.contains(stage)) {
        run.stage = stage;
      }
    }
    if ("jfr".equals(run.stage)) {
      recordJvmProfileOutput(run, line);
    }
    if (line.length() >= MAX_OUTPUT_TAIL) {
      run.outputTail.setLength(0);
      run.outputTail.append(line, line.length() - MAX_OUTPUT_TAIL + 1, line.length());
    } else {
      int excess = run.outputTail.length() + line.length() + 1 - MAX_OUTPUT_TAIL;
      if (excess > 0) {
        run.outputTail.delete(0, excess);
      }
      run.outputTail.append(line);
    }
    run.outputTail.append('\n');
  }

  private static void recordJvmProfileOutput(Run run, String line) {
    if (line.equals(PROFILE_ANALYSIS_FAILED)) {
      run.jvmProfileError = "Could not summarize one or more JVM profiles";
      return;
    }
    boolean failed = line.startsWith(PROFILE_FAILED_PREFIX);
    if (!failed && !line.startsWith(PROFILE_WORKLOAD_PREFIX)) {
      return;
    }
    String key =
        line.substring((failed ? PROFILE_FAILED_PREFIX : PROFILE_WORKLOAD_PREFIX).length());
    Matcher workload = PROFILE_WORKLOAD.matcher(key);
    if (!workload.matches()
        || !run.request.getSizes().contains(Integer.valueOf(workload.group(1)))) {
      return;
    }
    if (failed) {
      run.jvmProfileFailures.add(key);
      run.jvmProfileError = "Could not record or archive one or more JVM profiles";
    } else {
      run.profileWorkload = key;
    }
  }

  private synchronized void jvmFinished(Run run, Integer exitCode, String error) {
    currentProcess = null;
    run.profileWorkload = null;
    run.exitCode = exitCode;
    if (closed) {
      return;
    }
    if (error != null) {
      fail(run, error);
    } else if (exitCode != 0) {
      fail(run, "JVM benchmark process exited with code " + exitCode);
    } else if (run.request.getMode() == RunMode.BOTH) {
      awaitBrowser(run);
    } else {
      finishProfiledRun(run);
    }
  }

  private void finishProfiledRun(Run run) {
    if (run.jvmProfileError == null) {
      finish(run, "complete", null);
    } else {
      run.stage = "jfr";
      finish(run, "partial", run.jvmProfileError);
    }
  }

  private void fail(Run run, String message) {
    finish(run, reports.hasResults(run.id) ? "partial" : "failed", message);
  }

  private void finish(Run run, String status, String error) {
    run.status = status;
    run.error = error;
    if (error == null) {
      run.stage = "complete";
    }
    active = null;
  }

  private Map<String, Object> snapshot(Run run) {
    Map<String, Object> snapshot = new LinkedHashMap<>();
    snapshot.put("runId", run.id);
    snapshot.put("status", run.status);
    snapshot.put("stage", run.stage);
    snapshot.put("mode", run.request.getMode().name());
    snapshot.put("sizes", run.request.getSizes());
    snapshot.put("warmups", run.request.getWarmups());
    snapshot.put("iterations", run.request.getIterations());
    snapshot.put("startedAt", run.startedAt.toString());
    snapshot.put("javaVersion", System.getProperty("java.version"));
    snapshot.put("outputTail", run.outputTail.toString());
    snapshot.put("artifacts", reports.artifacts(run.id));
    snapshot.put("profileWorkload", run.profileWorkload);
    snapshot.put("jvmProfileFailures", List.copyOf(run.jvmProfileFailures));
    snapshot.put("jvmProfileError", run.jvmProfileError);
    snapshot.put("browserProfilePermutation", run.browserProfilePermutation);
    snapshot.put("browserProfileWorkload", run.browserProfileWorkload);
    snapshot.put("browserProfileExpected", expectedBrowserProfileCount(run));
    snapshot.put("browserProfileReceived", run.browserProfileReceived.size());
    snapshot.put("browserProfileFailures", List.copyOf(run.browserProfileFailures));
    snapshot.put("browserProfileError", run.browserProfileError);
    snapshot.put("error", run.error);
    snapshot.put("exitCode", run.exitCode);
    return snapshot;
  }

  @Override
  public synchronized void close() {
    closed = true;
    if (currentProcess != null) {
      stopProcess(currentProcess);
    }
    worker.shutdownNow();
  }

  private static void stopProcess(Process process) {
    List<ProcessHandle> children = process.descendants().collect(Collectors.toList());
    for (int i = children.size() - 1; i >= 0; i--) {
      children.get(i).destroyForcibly();
    }
    if (process.isAlive()) {
      process.destroyForcibly();
    }
  }

  private static final class Run {
    private final String id;
    private final RunRequest request;
    private final Instant startedAt = Instant.now();
    private final StringBuilder outputTail = new StringBuilder();
    private final Set<String> jvmProfileFailures = new LinkedHashSet<>();
    private final Set<String> browserProfileReceived = new LinkedHashSet<>();
    private final Set<String> browserProfileFailures = new LinkedHashSet<>();
    private final List<Map<String, Object>> browserProfileSummaries = new ArrayList<>();
    private String status = "running";
    private String stage = "build";
    private String error;
    private String profileWorkload;
    private String jvmProfileError;
    private String browserProfilePermutation;
    private String browserProfileWorkload;
    private String browserProfileError;
    private Integer exitCode;
    private ScheduledFuture<?> browserDeadline;
    private ScheduledFuture<?> browserProfileDeadline;

    private Run(String id, RunRequest request) {
      this.id = id;
      this.request = request;
    }
  }
}
