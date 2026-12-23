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
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class BrowserProfileApiTest {
  private static final String RUN_ID = "[0-9a-f-]{36}";
  private static final String PERMUTATION = "0123456789ABCDEF0123456789ABCDEF";
  private static final String START =
      "{\"mode\":\"GWT\",\"sizes\":[1000],\"warmups\":1,\"iterations\":1}";
  private static final Pattern ID = Pattern.compile("\\\"runId\\\":\\\"(" + RUN_ID + ")\\\"");

  @Rule public TemporaryFolder temporary = new TemporaryFolder();
  private Path repository;
  private DashboardServer server;
  private String host;
  private String origin;

  @Before
  public void startServer() throws IOException {
    repository = temporary.getRoot().toPath();
    stageProfileAssets();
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
  public void capturesAllExpectedWorkloadsAndPreservesTimingAndSummaryArtifacts() throws Exception {
    String id = startProfileStage();
    String wrongRun = "aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa";
    assertStatus(409, post(profilePath(wrongRun), successfulProfile("numeric", "serialize")));
    assertStatus(
        400,
        post(
            profilePath(id),
            successfulProfile("numeric", "serialize").replace(PERMUTATION, "F".repeat(32))));
    String malformed =
        successfulProfile("numeric", "serialize").replace("\"stackId\":0", "\"stackId\":99");
    assertStatus(400, post(profilePath(id), malformed));

    assertStatus(200, post(profilePath(id), successfulProfile("numeric", "serialize")));
    assertStatus(409, post(profilePath(id), successfulProfile("numeric", "serialize")));
    String reports = reportDirectory(id).toString();
    assertTrue(Files.exists(Path.of(reports, "gwt-profile-1000-numeric-serialize.json")));

    for (String scenario :
        List.of(
            "numeric", "text-enum", "string-edge", "temporal", "containers", "nested", "mixed")) {
      for (String operation : List.of("serialize", "deserialize")) {
        if (!scenario.equals("numeric") || !operation.equals("serialize")) {
          assertStatus(200, post(profilePath(id), profileFailure(scenario, operation)));
        }
      }
    }
    String status = get("/api/runs/" + id);
    assertTrue(status.contains("\"status\":\"partial\""));
    assertTrue(status.contains("\"stage\":\"complete\""));
    assertTrue(status.contains("\"browserProfileFailures\":["));
    assertTrue(status.contains("browser-hotspots.json"));
    assertTrue(status.contains("browser-results.json"));
    assertTrue(Files.exists(Path.of(reports, "browser-hotspots.json")));
    assertFalse(Files.exists(Path.of(reports, "gwt-profile-1000-../../escape.json")));
    assertStatus(201, post("/api/runs", START));
  }

  @Test
  public void rejectsInvalidNamesAndTooDeepOrLargeProfilesWithoutConsumingWorkload()
      throws Exception {
    String id = startProfileStage();
    assertStatus(400, post(profilePath(id), successfulProfile("../secret", "serialize")));
    assertStatus(400, post(profilePath(id), deepProfile()));
    assertStatus(413, post(profilePath(id), " ".repeat(1024 * 1024 + 1)));
    assertStatus(200, post(profilePath(id), successfulProfile("numeric", "serialize")));
  }

  @Test
  public void failedWorkloadIsRecordedAndCompletesAsPartialWithoutDiscardingTimingReport()
      throws Exception {
    String id = startProfileStage();
    for (String scenario :
        List.of(
            "numeric", "text-enum", "string-edge", "temporal", "containers", "nested", "mixed")) {
      for (String operation : List.of("serialize", "deserialize")) {
        assertStatus(200, post(profilePath(id), profileFailure(scenario, operation)));
      }
    }
    String status = get("/api/runs/" + id);
    assertTrue(status.contains("\"status\":\"partial\""));
    assertTrue(status.contains("\"browserProfileError\""));
    assertTrue(status.contains("browser-results.json"));
    assertTrue(Files.exists(reportDirectory(id).resolve("browser-results.json")));
  }

  @Test
  public void completesAfterEveryExpectedProfileIsStored() throws Exception {
    String id = startProfileStage();
    for (String scenario :
        List.of(
            "numeric", "text-enum", "string-edge", "temporal", "containers", "nested", "mixed")) {
      for (String operation : List.of("serialize", "deserialize")) {
        assertStatus(200, post(profilePath(id), successfulProfile(scenario, operation)));
      }
    }
    String status = get("/api/runs/" + id);
    assertTrue(status.contains("\"status\":\"complete\""));
    assertTrue(status.contains("\"browserProfileReceived\":14"));
    String hotspots = Files.readString(reportDirectory(id).resolve("browser-hotspots.json"));
    assertEquals(14, hotspots.split("\\\"sampleCount\\\"").length - 1);
    assertTrue(status.contains("browser-results.json"));
  }

  private String startProfileStage() throws Exception {
    String response = post("/api/runs", START);
    String id = runId(response);
    assertTrue(response.contains("\"stage\":\"browser\""));
    String report = timingReport();
    String saved = post("/api/runs/" + id + "/browser-report", report);
    assertStatus(200, saved);
    assertTrue(saved.contains("\"stage\":\"browser-profile\""));
    assertTrue(saved.contains("\"browserProfilePermutation\":\"" + PERMUTATION + "\""));
    assertTrue(Files.exists(reportDirectory(id).resolve("browser-results.json")));
    return id;
  }

  private void stageProfileAssets() throws IOException {
    Path module = repository.resolve("domino-jackson-benchmarks/target");
    Path profile = module.resolve("gwt-profile");
    Path script = profile.resolve("benchmark_profile/benchmark_profile.nocache.js");
    Files.createDirectories(script.getParent());
    Files.writeString(script, "var $strongName = '" + PERMUTATION + "';\n// bundle");
    Files.writeString(profile.resolve("profile.html"), "<!doctype html><title>profile</title>");
    Path symbols =
        module
            .resolve("gwt/deploy/benchmark_profile/symbolMaps")
            .resolve(PERMUTATION + ".symbolMap");
    Files.createDirectories(symbols.getParent());
    Files.writeString(
        symbols,
        "# jsName, jsniIdent, className, memberName, sourceUri, sourceLine, fragmentNumber\n"
            + "a,,com.example.Reader,read,com/example/Reader.java,41,0\n");
  }

  private String timingReport() {
    StringJoinerBuilder rows = new StringJoinerBuilder();
    for (String scenario :
        List.of(
            "numeric", "text-enum", "string-edge", "temporal", "containers", "nested", "mixed")) {
      rows.add(
          "{\"scenario\":\""
              + scenario
              + "\",\"size\":1000,\"warmups\":1,\"iterations\":1,"
              + "\"writeMsPerList\":1,\"readMsPerList\":1,\"jsonChars\":100,"
              + "\"writeObjectsPerSecond\":1000,\"readObjectsPerSecond\":1000}");
    }
    return "{\"results\":[" + rows + "],\"userAgent\":\"test\"}";
  }

  private String successfulProfile(String scenario, String operation) {
    return "{\"scenario\":\""
        + scenario
        + "\",\"operation\":\""
        + operation
        + "\",\"size\":1000,\"permutation\":\""
        + PERMUTATION
        + "\",\"trace\":{\"resources\":[\"profile.js\"],"
        + "\"frames\":[{\"name\":\"a\",\"resourceId\":0}],"
        + "\"stacks\":[{\"frameId\":0}],\"samples\":[{\"stackId\":0},{\"timestamp\":2}]}}";
  }

  private String profileFailure(String scenario, String operation) {
    return "{\"scenario\":\""
        + scenario
        + "\",\"operation\":\""
        + operation
        + "\",\"size\":1000,\"error\":\"Profiler unavailable\"}";
  }

  private String deepProfile() {
    return "{\"scenario\":\"numeric\",\"operation\":\"serialize\",\"size\":1000,"
        + "\"permutation\":\""
        + PERMUTATION
        + "\",\"trace\":{\"resources\":[],\"frames\":[],"
        + "\"stacks\":[],\"samples\":[{\"stackId\":null,\"x\":"
        + "{\"x\":".repeat(20)
        + "1"
        + "}".repeat(20)
        + "}]}}";
  }

  private String profilePath(String id) {
    return "/api/runs/" + id + "/browser-profile";
  }

  private Path reportDirectory(String id) {
    return repository.resolve("target/performance-reports").resolve(id);
  }

  private String post(String path, String body) throws IOException {
    return request("POST", path, body);
  }

  private String get(String path) throws IOException {
    return request("GET", path, "");
  }

  private String request(String method, String path, String body) throws IOException {
    byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
    String headers =
        method
            + " "
            + path
            + " HTTP/1.1\r\nHost: "
            + host
            + "\r\nConnection: close\r\n"
            + "Content-Type: application/json\r\nContent-Length: "
            + bytes.length
            + "\r\n"
            + (method.equals("POST") ? "Origin: " + origin + "\r\n" : "")
            + "\r\n";
    try (Socket socket = new Socket("127.0.0.1", server.port())) {
      socket.setSoTimeout(5000);
      socket.getOutputStream().write(headers.getBytes(StandardCharsets.US_ASCII));
      socket.getOutputStream().write(bytes);
      return new String(socket.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
    }
  }

  private static String runId(String response) {
    Matcher matcher = ID.matcher(response);
    if (!matcher.find()) {
      throw new AssertionError(response);
    }
    return matcher.group(1);
  }

  private static void assertStatus(int status, String response) {
    assertTrue(response, response.startsWith("HTTP/1.1 " + status + " "));
  }

  private static final class StringJoinerBuilder {
    private final StringBuilder result = new StringBuilder();
    private boolean first = true;

    private void add(String value) {
      if (!first) result.append(',');
      result.append(value);
      first = false;
    }

    @Override
    public String toString() {
      return result.toString();
    }
  }
}
