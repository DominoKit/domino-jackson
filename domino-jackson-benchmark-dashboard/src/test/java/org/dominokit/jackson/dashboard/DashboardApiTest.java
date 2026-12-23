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

import static org.junit.Assert.*;

import java.io.IOException;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class DashboardApiTest {
  private static final String START =
      "{\"mode\":\"GWT\",\"sizes\":[1000],\"warmups\":1,\"iterations\":2}";
  private static final Pattern RUN_ID = Pattern.compile("\"runId\":\"([0-9a-f-]{36})\"");

  @Rule public TemporaryFolder temporary = new TemporaryFolder();
  private Path repository;
  private DashboardServer server;
  private String host;
  private String origin;

  @Before
  public void startServer() throws IOException {
    repository = temporary.getRoot().toPath();
    server = DashboardServer.start(repository, 0);
    host = "127.0.0.1:" + server.port();
    origin = "http://" + host;
  }

  @After
  public void stopServer() {
    if (server != null) {
      server.close();
    }
  }

  @Test
  public void mutationsRequireTheExactLocalHostAndOrigin() throws Exception {
    assertStatus(403, request("POST", "/api/runs", "localhost:" + server.port(), origin, START));
    assertStatus(403, request("POST", "/api/runs", host, "http://example.test", START));
    assertStatus(403, request("POST", "/api/runs", host, null, START));
    String started = post("/api/runs", START);
    assertStatus(201, started);
    assertTrue(started.contains("\"stage\":\"browser\""));
    assertFalse(started.toLowerCase(java.util.Locale.ROOT).contains("access-control-allow-origin"));
    assertTrue(Files.isDirectory(reportDirectory(runId(started))));
  }

  @Test
  public void validatesSettingsBeforeCreatingARun() throws Exception {
    assertStatus(400, post("/api/runs", START.replace("1000", "999")));
    assertStatus(400, post("/api/runs", START.replace("\"GWT\"", "\"gwt\"")));
    assertStatus(400, post("/api/runs", START.replace("\"warmups\":1", "\"warmups\":1.0")));
    assertStatus(400, post("/api/runs", START.replace("\"mode\":", "\"mode\":\"JVM\",\"mode\":")));
    assertStatus(400, post("/api/runs", START.replace("{", "{\"command\":\"bash\",")));
    try (java.util.stream.Stream<Path> paths = Files.list(reportDirectory(""))) {
      assertEquals(0, paths.count());
    }
  }

  @Test
  public void rejectsBodiesOverOneMebibyte() throws Exception {
    assertStatus(413, post("/api/runs", START + " ".repeat(1024 * 1024)));
  }

  @Test
  public void allowsOnlyOneConcurrentRun() throws Exception {
    CompletableFuture<String> first = CompletableFuture.supplyAsync(this::startUnchecked);
    CompletableFuture<String> second = CompletableFuture.supplyAsync(this::startUnchecked);
    String firstResponse = first.get(5, TimeUnit.SECONDS);
    String secondResponse = second.get(5, TimeUnit.SECONDS);
    assertTrue(
        firstResponse.startsWith("HTTP/1.1 201") && secondResponse.startsWith("HTTP/1.1 409")
            || firstResponse.startsWith("HTTP/1.1 409")
                && secondResponse.startsWith("HTTP/1.1 201"));
  }

  @Test
  public void rejectsUnknownOrEncodedArtifactPaths() throws Exception {
    String id = runId(post("/api/runs", START));
    Files.writeString(reportDirectory(id).resolve("build.log"), "build diagnostic");
    Files.writeString(reportDirectory(id).resolve("private.txt"), "private diagnostic");
    String artifacts = "/api/runs/" + id + "/artifacts/";
    String response = get(artifacts + "build.log");
    assertStatus(200, response);
    assertTrue(response.contains("build diagnostic"));
    assertStatus(404, get(artifacts + "private.txt"));
    assertStatus(404, get(artifacts + "%62uild.log"));
    assertStatus(404, get(artifacts + "..%2Fbuild.log"));
    assertStatus(404, get(artifacts + "../build.log"));
  }

  @Test
  public void onlyTheActiveBrowserRunAcceptsACompleteMatchingReport() throws Exception {
    String id = runId(post("/api/runs", START));
    String endpoint = "/api/runs/" + id + "/browser-report";
    String report = report();
    assertStatus(
        409, post("/api/runs/899901d0-7915-4a54-b433-7387985355d2/browser-report", report));
    assertStatus(403, request("POST", endpoint, host, "http://example.test", report));
    assertStatus(400, post(endpoint, report.replace("\"nested\"", "\"numeric\"")));
    assertStatus(400, post(endpoint, report.replace("1000,\"warmups\"", "10000,\"warmups\"")));
    assertStatus(400, post(endpoint, report.replace("1.5", "1e999")));
    assertStatus(400, post(endpoint, report.replace("1.5", "-1.0")));
    assertStatus(200, post(endpoint, report));
    assertEquals(report, Files.readString(reportDirectory(id).resolve("browser-results.json")));
    assertTrue(get("/api/runs/" + id).contains("\"status\":\"complete\""));
    assertStatus(409, post(endpoint, report));
    assertStatus(201, post("/api/runs", START));
  }

  @Test
  public void servesTheCompiledBrowserPageAndJavaScript() throws Exception {
    Path bundle =
        repository.resolve("domino-jackson-benchmarks/target/domino-jackson-benchmarks-TEST");
    Files.createDirectories(bundle.resolve("benchmark"));
    Files.writeString(bundle.resolve("index.html"), "local browser benchmark");
    Files.writeString(bundle.resolve("benchmark/benchmark.nocache.js"), "// compiled script");
    Files.writeString(bundle.resolve("private.log"), "private log");
    assertTrue(get("/gwt/?runId=example").contains("local browser benchmark"));
    String script = get("/gwt/benchmark/benchmark.nocache.js");
    assertStatus(200, script);
    assertTrue(script.toLowerCase(java.util.Locale.ROOT).contains("text/javascript"));
    assertStatus(404, get("/gwt/private.log"));
  }

  @Test
  public void processFailurePreservesResultsLogsAndFailedStage() throws Exception {
    Path script = repository.resolve("scripts/run-performance-benchmarks.sh");
    Files.createDirectories(script.getParent());
    Files.writeString(
        script,
        "printf '%s\\n' \"$@\"\n"
            + "printf 'DASHBOARD_STAGE=jvm\\n'\n"
            + "printf '[]' > \"target/performance-reports/$2/jvm-results.json\"\n"
            + "printf 'DASHBOARD_STAGE=gc\\nprofile failed\\n'\n"
            + "exit 7\n");
    String run = post("/api/runs", START.replace("\"GWT\"", "\"BOTH\""));
    String id = runId(run);
    String status = awaitStatus(id, "partial");
    assertTrue(status.contains("\"stage\":\"gc\""));
    assertTrue(status.contains("\"exitCode\":7"));
    assertTrue(status.contains("profile failed"));
    assertTrue(status.contains("\"jvm-results.json\""));
    assertTrue(
        Files.readString(reportDirectory(id).resolve("process.log"))
            .contains("--run-id\n" + id + "\n--sizes\n1000\n--warmups\n1\n--iterations\n2\n"));
    assertStatus(409, post("/api/runs/" + id + "/browser-report", report()));
    assertStatus(201, post("/api/runs", START));
  }

  @Test
  public void bothModeWaitsForTheJvmProcessThenAcceptsBrowserResults() throws Exception {
    Path script = repository.resolve("scripts/run-performance-benchmarks.sh");
    Files.createDirectories(script.getParent());
    Files.writeString(
        script,
        "printf 'DASHBOARD_STAGE=jfr\\n'\n"
            + "until [[ -f release-benchmark ]]; do sleep 0.05; done\n");
    String id = runId(post("/api/runs", START.replace("\"GWT\"", "\"BOTH\"")));
    assertStatus(409, post("/api/runs/" + id + "/browser-report", report()));
    Files.createFile(repository.resolve("release-benchmark"));
    awaitStatus(id, "running", "\"stage\":\"browser\"");
    assertStatus(200, post("/api/runs/" + id + "/browser-report", report()));
  }

  private String awaitStatus(String id, String wanted, String... extra) throws Exception {
    long deadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
    String response = "";
    do {
      response = get("/api/runs/" + id);
      if (response.contains("\"status\":\"" + wanted + "\"")
          && (extra.length == 0 || response.contains(extra[0]))) {
        return response;
      }
      Thread.sleep(25);
    } while (System.nanoTime() < deadline);
    throw new AssertionError(response);
  }

  private String report() {
    List<String> scenarios =
        List.of("numeric", "text-enum", "string-edge", "temporal", "containers", "nested", "mixed");
    java.util.StringJoiner rows = new java.util.StringJoiner(",");
    for (String scenario : scenarios) {
      rows.add(
          "{\"scenario\":\""
              + scenario
              + "\",\"size\":1000,\"warmups\":1,\"iterations\":2,"
              + "\"writeMsPerList\":1.5,\"readMsPerList\":2,\"jsonChars\":10000,"
              + "\"writeObjectsPerSecond\":666666.67,\"readObjectsPerSecond\":500000}");
    }
    return "{\"results\":[" + rows + "],\"userAgent\":\"Test browser\"}";
  }

  private String startUnchecked() {
    try {
      return post("/api/runs", START);
    } catch (IOException exception) {
      throw new java.io.UncheckedIOException(exception);
    }
  }

  private String post(String path, String body) throws IOException {
    return request("POST", path, host, origin, body);
  }

  private String get(String path) throws IOException {
    return request("GET", path, host, null, "");
  }

  private String request(
      String method, String path, String requestHost, String requestOrigin, String body)
      throws IOException {
    byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
    String headers =
        method
            + " "
            + path
            + " HTTP/1.1\r\nHost: "
            + requestHost
            + "\r\nConnection: close\r\nContent-Type: application/json\r\nContent-Length: "
            + bytes.length
            + "\r\n"
            + (requestOrigin == null ? "" : "Origin: " + requestOrigin + "\r\n")
            + "\r\n";
    try (Socket socket = new Socket("127.0.0.1", server.port())) {
      socket.setSoTimeout(5000);
      socket.getOutputStream().write(headers.getBytes(StandardCharsets.US_ASCII));
      socket.getOutputStream().write(bytes);
      return new String(socket.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
    }
  }

  private Path reportDirectory(String id) {
    return repository.resolve("target/performance-reports").resolve(id);
  }

  private static String runId(String response) {
    Matcher matcher = RUN_ID.matcher(response);
    assertTrue(response, matcher.find());
    return matcher.group(1);
  }

  private static void assertStatus(int status, String response) {
    assertTrue(response, response.startsWith("HTTP/1.1 " + status + " "));
  }
}
