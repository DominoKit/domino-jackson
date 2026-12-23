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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class BenchmarkProfileScriptTest {
  private static final String RUN_ID = "604a4f14-aa86-4809-93ea-f44b920ef323";
  private static final String JMH_PROFILER = "jfr:configName=profile;stackDepth=64";
  private static final String JMH_CLASS =
      "org.dominokit.jackson.benchmarks.jvm.JacksonMapperBenchmark.";
  private static final String[] SCENARIOS = {
    "numeric", "text-enum", "string-edge", "temporal", "containers", "nested", "mixed"
  };
  private static final String[] METHODS = {
    "Numeric", "TextEnum", "StringEdge", "Temporal", "Containers", "Nested", "Mixed"
  };
  private static final String[] OPERATIONS = {"serialize", "deserialize"};
  private static final String[] METHOD_PREFIXES = {"write", "read"};

  @Rule public TemporaryFolder temporary = new TemporaryFolder();
  private Path repository;
  private Path script;
  private Path commands;

  @Before
  public void createFixture() throws IOException {
    repository = temporary.newFolder("benchmark checkout").toPath();
    script = repository.resolve("scripts/run-performance-benchmarks.sh");
    Files.createDirectories(script.getParent());
    Files.copy(Path.of("..", "scripts", "run-performance-benchmarks.sh"), script);
    Path gwt = repository.resolve("domino-jackson-benchmarks");
    Files.createDirectories(gwt.resolve("target/domino-jackson-benchmarks-TEST/benchmark"));
    Files.createDirectories(gwt.resolve("src/main/webapp"));
    Files.writeString(gwt.resolve("src/main/webapp/index.html"), "browser test");
    commands = repository.resolve("java-commands.txt");
    Path tools = Files.createDirectory(repository.resolve("bin"));
    executable(tools.resolve("mvn"), "#!/bin/bash\nexit 0\n");
    executable(
        tools.resolve("java"),
        String.join(
            "\n",
            "#!/bin/bash",
            "set -eu",
            "printf '%s|' \"$PWD\" \"$@\" >> \"$BENCHMARK_TEST_COMMANDS\"",
            "printf '\\n' >> \"$BENCHMARK_TEST_COMMANDS\"",
            "if [[ \"$1\" == -cp && \"$3\" == *.ProfileReportWriter ]]; then",
            "  [[ \"$4\" == */profiles/jvm && -d \"$4\" ]]",
            "  printf '[]' > \"$5\"",
            "  exit",
            "fi",
            "if [[ \"$1\" == -cp ]]; then",
            "  printf 'scenario,size,jsonCharacters\\n'",
            "  exit",
            "fi",
            "method=$3",
            "while (( $# )); do",
            "  case \"$1\" in",
            "    -rff) printf '[]' > \"$2\" ;;",
            "    -prof)",
            "      if [[ \"$2\" == jfr:* ]]; then",
            "        if [[ -n \"$BENCHMARK_TEST_FAILURE\" && \"$PWD\" == */\"$BENCHMARK_TEST_FAILURE\" ]]; then",
            "          echo 'forced JFR failure' >&2",
            "          exit 42",
            "        fi",
            "        size=$(basename \"$(dirname \"$(dirname \"$PWD\")\")\")",
            "        method=$(printf '%s' \"$method\" | tr -d '^$')",
            "        folder=\"$method-AverageTime-size-$size\"",
            "        mkdir \"$folder\"",
            "        printf '%s' \"$method\" > \"$folder/profile.jfr\"",
            "      fi",
            "      ;;",
            "  esac",
            "  shift",
            "done",
            ""));
  }

  @Test
  public void profilesEveryWorkloadWithSeparateOptionsAndFiles() throws Exception {
    String output = runScript("1000,10000", "");
    List<String> javaCommands = Files.readAllLines(commands);
    List<String> profiles =
        javaCommands.stream()
            .filter(line -> line.contains("|-prof|" + JMH_PROFILER + "|"))
            .collect(Collectors.toList());
    assertEquals(28, profiles.size());

    List<String> expectedMarkers = new ArrayList<>();
    int expectedInvocation = 0;
    for (String size : List.of("1000", "10000")) {
      for (int scenario = 0; scenario < SCENARIOS.length; scenario++) {
        for (int operation = 0; operation < OPERATIONS.length; operation++) {
          String name = SCENARIOS[scenario];
          String action = OPERATIONS[operation];
          String method = JMH_CLASS + METHOD_PREFIXES[operation] + METHODS[scenario];
          Path directory = report().resolve("profiles/jvm/" + size + "/" + name + "/" + action);
          String command = profiles.get(expectedInvocation++);
          assertTrue(command, command.startsWith(directory + "|-jar|"));
          assertTrue(command, command.contains("|^" + method + "$|-p|size=" + size + "|"));
          assertTrue(
              command, command.contains("|-foe|true|-bm|avgt|-wi|1|-i|2|-w|500ms|-r|1s|-f|1|"));
          assertFalse(command, command.contains("|-rff|"));

          String file = "jvm-profile-" + size + "-" + name + "-" + action + ".jfr";
          String trial = method + "-AverageTime-size-" + size + "/profile.jfr";
          assertEquals(method, Files.readString(directory.resolve(trial)));
          assertEquals(method, Files.readString(report().resolve(file)));
          expectedMarkers.add("DASHBOARD_PROFILE_WORKLOAD=" + size + ":" + name + ":" + action);
        }
      }
    }
    assertEquals(
        expectedMarkers,
        output
            .lines()
            .filter(line -> line.startsWith("DASHBOARD_PROFILE_WORKLOAD="))
            .collect(Collectors.toList()));

    String baseline = javaCommands.get(0);
    assertTrue(
        baseline,
        baseline.contains(
            "|.*(write|read).*|-p|size=1000,10000|-foe|true|-wi|3|-i|4|-rf|json|-rff|"));
    assertFalse(baseline, baseline.contains("|-prof|"));
    String gc = javaCommands.get(3);
    assertTrue(
        gc,
        gc.contains(
            "|.*(write|read)Mixed.*|-p|size=1000,10000|-foe|true|-bm|avgt|-wi|1|-i|2|-w|500ms|-r|500ms|-f|1|-prof|gc|-rf|json|-rff|"));
    assertEquals("[]", Files.readString(report().resolve("jvm-hotspots.json")));
    assertTrue(Files.isRegularFile(report().resolve("read-mixed.jfr")));
    assertTrue(Files.isRegularFile(report().resolve("jfr-read-mixed.log")));
  }

  @Test
  public void profileFailurePreservesOtherRecordingsAndBaselineArtifacts() throws Exception {
    String output = runScript("1000", "1000/numeric/serialize");
    assertTrue(output, output.contains("DASHBOARD_PROFILE_FAILED=1000:numeric:serialize\n"));
    assertFalse(Files.exists(report().resolve("jvm-profile-1000-numeric-serialize.jfr")));
    assertTrue(Files.isRegularFile(report().resolve("jvm-profile-1000-numeric-deserialize.jfr")));
    assertTrue(Files.isRegularFile(report().resolve("jvm-profile-1000-mixed-deserialize.jfr")));
    assertTrue(Files.isRegularFile(report().resolve("jvm-hotspots.json")));
    assertTrue(Files.isRegularFile(report().resolve("jvm-results.json")));
    assertTrue(Files.isRegularFile(report().resolve("mixed-gc-results.json")));
    assertTrue(Files.isRegularFile(report().resolve("browser/index.html")));
  }

  @Test
  public void listsOnlyKnownProfileFilesAndRejectsSymlinks() throws Exception {
    ReportStore reports = new ReportStore(repository);
    String id = reports.createRun();
    Path directory = report().resolveSibling(id);
    String recording = "jvm-profile-10000-text-enum-serialize.jfr";
    Files.writeString(directory.resolve(recording), "JFR");
    Files.writeString(directory.resolve("jvm-hotspots.json"), "[]");
    Files.writeString(directory.resolve("jvm-profile-1000-mixed-write.jfr"), "wrong operation");
    Files.writeString(directory.resolve("jvm-profile-2000-mixed-deserialize.jfr"), "wrong size");
    Files.writeString(
        directory.resolve("jvm-profile-1000-unknown-serialize.jfr"), "wrong scenario");
    Files.createSymbolicLink(directory.resolve("jvm-profile-1000-mixed-serialize.jfr"), script);
    assertEquals(List.of("jvm-hotspots.json", recording), reports.artifacts(id));
    assertTrue(reports.artifact(id, recording).isPresent());
    assertFalse(reports.artifact(id, "jvm-profile-1000-mixed-serialize.jfr").isPresent());
    assertFalse(reports.artifact(id, "profiles/jvm/" + recording).isPresent());
  }

  @Test
  public void bothModeStillRunsBrowserWhenAJvmRecordingFails() throws Exception {
    Files.writeString(
        script,
        String.join(
            "\n",
            "printf '[]' > \"target/performance-reports/$2/jvm-results.json\"",
            "printf 'DASHBOARD_STAGE=jfr\\n'",
            "printf 'DASHBOARD_PROFILE_WORKLOAD=1000:numeric:serialize\\n'",
            "printf 'DASHBOARD_PROFILE_FAILED=1000:numeric:serialize\\n'",
            "printf 'DASHBOARD_PROFILE_WORKLOAD=1000:numeric:deserialize\\n'",
            "until [[ -f continue-benchmark ]]; do sleep 0.05; done",
            ""));
    ReportStore reports = new ReportStore(repository);
    try (RunCoordinator coordinator = new RunCoordinator(repository, reports)) {
      RunRequest settings = RunRequestValidator.validate("BOTH", List.of(1000), 1, 1);
      String id = (String) coordinator.start(settings).get("runId");
      Map<String, Object> profiling =
          awaitValue(coordinator, id, "profileWorkload", "1000:numeric:deserialize");
      assertEquals(List.of("1000:numeric:serialize"), profiling.get("jvmProfileFailures"));
      Files.createFile(repository.resolve("continue-benchmark"));
      awaitValue(coordinator, id, "stage", "browser");
      Map<String, Object> finished = coordinator.saveBrowserReport(id, "{}");
      assertEquals("partial", finished.get("status"));
      assertEquals(List.of("1000:numeric:serialize"), finished.get("jvmProfileFailures"));
      assertTrue(reports.artifact(id, "jvm-results.json").isPresent());
      assertTrue(reports.artifact(id, "browser-results.json").isPresent());
    }
  }

  private String runScript(String sizes, String failure) throws Exception {
    ProcessBuilder builder =
        new ProcessBuilder(
                "bash",
                script.toString(),
                "--run-id",
                RUN_ID,
                "--sizes",
                sizes,
                "--warmups",
                "3",
                "--iterations",
                "4")
            .directory(repository.toFile())
            .redirectErrorStream(true)
            .redirectOutput(repository.resolve("output.txt").toFile());
    builder.environment().put("PATH", repository.resolve("bin") + ":" + System.getenv("PATH"));
    builder.environment().put("BENCHMARK_TEST_COMMANDS", commands.toString());
    builder.environment().put("BENCHMARK_TEST_FAILURE", failure);
    Process process = builder.start();
    try {
      assertTrue("Script did not finish", process.waitFor(15, TimeUnit.SECONDS));
      String output = Files.readString(repository.resolve("output.txt"));
      assertEquals(output, 0, process.exitValue());
      return output;
    } finally {
      if (process.isAlive()) {
        process.destroyForcibly();
      }
    }
  }

  private static Map<String, Object> awaitValue(
      RunCoordinator coordinator, String id, String field, String expected)
      throws InterruptedException {
    long deadline = System.nanoTime() + Duration.ofSeconds(3).toNanos();
    Map<String, Object> snapshot;
    do {
      snapshot = coordinator.find(id).orElseThrow();
      if (expected.equals(snapshot.get(field))) {
        return snapshot;
      }
      Thread.sleep(25);
    } while (System.nanoTime() < deadline);
    throw new AssertionError(snapshot);
  }

  private Path report() {
    return repository.resolve("target/performance-reports").resolve(RUN_ID);
  }

  private static void executable(Path path, String content) throws IOException {
    Files.writeString(path, content);
    assertTrue(path.toFile().setExecutable(true));
  }
}
