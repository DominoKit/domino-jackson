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

import com.sun.net.httpserver.HttpExchange;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Routes and validates the local benchmark API. */
final class DashboardApi {
  private static final int MAX_BODY_SIZE = 1024 * 1024;
  private static final Set<String> RUN_FIELDS = Set.of("mode", "sizes", "warmups", "iterations");
  private static final Set<String> SCENARIOS =
      Set.of("numeric", "text-enum", "string-edge", "temporal", "containers", "nested", "mixed");
  private static final Set<String> ISSUE_67_SCENARIOS =
      Set.of("issue-67-dataset", "issue-67-jsonparser-tree-parse");
  private static final Set<String> BROWSER_FIELDS =
      Set.of(
          "scenario",
          "size",
          "warmups",
          "iterations",
          "writeMsPerList",
          "readMsPerList",
          "jsonChars",
          "writeObjectsPerSecond",
          "readObjectsPerSecond");
  private static final Set<String> PROFILE_SUCCESS_FIELDS =
      Set.of("scenario", "operation", "size", "permutation", "trace");
  private static final Set<String> PROFILE_ERROR_FIELDS =
      Set.of("scenario", "operation", "size", "error");
  private static final Set<String> OPERATIONS = Set.of("serialize", "deserialize");
  private static final Pattern PROFILE_PERMUTATION = Pattern.compile("[0-9A-F]{32}");

  private final RunCoordinator runs;
  private final ReportStore reports;

  DashboardApi(RunCoordinator runs, ReportStore reports) {
    this.runs = runs;
    this.reports = reports;
  }

  void handle(HttpExchange exchange, String[] segments) throws IOException {
    try {
      route(exchange, segments);
    } catch (Problem problem) {
      sendProblem(exchange, problem.status, problem.getMessage());
    } catch (IllegalArgumentException exception) {
      sendProblem(exchange, 400, exception.getMessage());
    } catch (IllegalStateException exception) {
      sendProblem(exchange, 409, exception.getMessage());
    }
  }

  private void route(HttpExchange exchange, String[] segments) throws IOException {
    String method = exchange.getRequestMethod();
    if (segments.length < 2 || !segments[1].equals("runs")) {
      throw new Problem(404, "Unknown benchmark API route");
    }
    if (segments.length == 2) {
      requireMethod(exchange, "POST");
      Map<?, ?> body = object(Json.parse(readBody(exchange)));
      if (!RUN_FIELDS.containsAll(body.keySet())) {
        throw new IllegalArgumentException("Unknown run settings");
      }
      sendJson(exchange, 201, runs.start(parseRunRequest(body)));
      return;
    }

    String id = segments[2];
    if (!ReportStore.isRunId(id)) {
      throw new Problem(404, "Unknown benchmark run");
    }
    if (segments.length == 3) {
      requireMethod(exchange, "GET");
      sendJson(
          exchange,
          200,
          runs.find(id).orElseThrow(() -> new Problem(404, "Unknown benchmark run")));
    } else if (segments.length == 4 && segments[3].equals("browser-report")) {
      requireMethod(exchange, "POST");
      RunRequest request = runs.browserRequest(id);
      String body = readBody(exchange);
      validateBrowserReport(object(Json.parse(body)), request);
      sendJson(exchange, 200, runs.saveBrowserReport(id, body));
    } else if (segments.length == 4 && segments[3].equals("browser-profile")) {
      requireMethod(exchange, "POST");
      RunRequest request = runs.browserProfileRequest(id);
      String body = readBody(exchange);
      Map<String, Object> envelope = profileObject(Json.parse(body));
      BrowserProfile profile = validateBrowserProfile(envelope, request);
      Map<String, Object> summary = null;
      if (profile.error == null) {
        Optional<Path> symbolMap = reports.browserProfileSymbolMap(id, profile.permutation);
        if (symbolMap.isEmpty()) {
          throw new Problem(400, "Unknown browser profile permutation");
        }
        try {
          summary = GwtProfileAnalyzer.analyze(envelope, symbolMap.get());
        } catch (IOException exception) {
          throw new Problem(409, "The staged GWT symbol map is unavailable");
        }
      }
      sendJson(exchange, 200, runs.saveBrowserProfile(id, profile, body, summary));
    } else if (segments.length == 5 && segments[3].equals("artifacts") && method.equals("GET")) {
      serveArtifact(exchange, id, segments[4]);
    } else {
      throw new Problem(404, "Unknown benchmark API route");
    }
  }

  private void serveArtifact(HttpExchange exchange, String id, String name) throws IOException {
    Optional<Path> file = reports.artifact(id, name);
    if (file.isEmpty()) {
      throw new Problem(404, "Unknown benchmark artifact");
    }
    String type;
    if (name.endsWith(".json")) {
      type = "application/json; charset=utf-8";
    } else if (name.endsWith(".csv")) {
      type = "text/csv; charset=utf-8";
    } else if (name.endsWith(".log")) {
      type = "text/plain; charset=utf-8";
    } else {
      type = "application/octet-stream";
    }
    exchange
        .getResponseHeaders()
        .set("Content-Disposition", "attachment; filename=\"" + name + "\"");
    exchange.getResponseHeaders().set("Content-Type", type);
    try (var input = Files.newInputStream(file.get(), LinkOption.NOFOLLOW_LINKS)) {
      // Diagnostic logs can still be growing when the page asks for them.
      exchange.sendResponseHeaders(200, 0);
      input.transferTo(exchange.getResponseBody());
    }
  }

  private static RunRequest parseRunRequest(Map<?, ?> body) {
    Object sizesField = body.get("sizes");
    List<Integer> sizes = new ArrayList<>();
    if (sizesField != null) {
      for (Object size : array(sizesField)) {
        sizes.add(integer(size, "sizes"));
      }
    }
    RunRequest request =
        RunRequestValidator.validate(
            string(body.get("mode"), "mode"),
            sizes,
            integer(body.get("warmups"), "warmups"),
            integer(body.get("iterations"), "iterations"));
    // The benchmark workload has one row per distinct size and scenario.
    List<Integer> distinct = List.copyOf(new LinkedHashSet<>(request.getSizes()));
    return new RunRequest(
        request.getMode(), distinct, request.getWarmups(), request.getIterations());
  }

  private static void validateBrowserReport(Map<?, ?> body, RunRequest request) {
    if (!Set.of("results", "userAgent").containsAll(body.keySet())) {
      throw new IllegalArgumentException("Unknown browser report fields");
    }
    if (body.containsKey("userAgent")
        && string(body.get("userAgent"), "userAgent").length() > 512) {
      throw new IllegalArgumentException("userAgent is too long");
    }
    List<?> results = array(body.get("results"));
    int expectedResults =
        request.getSizes().stream()
            .mapToInt(
                size ->
                    (hasStandardScenarios(size) ? SCENARIOS.size() : 0)
                        + (hasIssue67(size) ? ISSUE_67_SCENARIOS.size() : 0))
            .sum();
    if (results.size() != expectedResults) {
      throw new IllegalArgumentException("Expected one result per scenario and selected size");
    }
    Set<String> seen = new HashSet<>();
    for (Object value : results) {
      Map<?, ?> row = object(value);
      if (!BROWSER_FIELDS.equals(row.keySet())) {
        throw new IllegalArgumentException("Unexpected browser result fields");
      }
      String scenario = string(row.get("scenario"), "scenario");
      int size = integer(row.get("size"), "size");
      if (!((hasStandardScenarios(size) && SCENARIOS.contains(scenario))
              || (hasIssue67(size) && ISSUE_67_SCENARIOS.contains(scenario)))
          || !request.getSizes().contains(size)
          || !seen.add(scenario + ":" + size)) {
        throw new IllegalArgumentException("Unknown or repeated browser scenario and size");
      }
      if (integer(row.get("warmups"), "warmups") != request.getWarmups()
          || integer(row.get("iterations"), "iterations") != request.getIterations()) {
        throw new IllegalArgumentException("Browser repetitions do not match run settings");
      }
      if (integer(row.get("jsonChars"), "jsonChars") < 1) {
        throw new IllegalArgumentException("jsonChars must be positive");
      }
      validateTiming(row, "writeMsPerList", "writeObjectsPerSecond");
      validateTiming(row, "readMsPerList", "readObjectsPerSecond");
    }
  }

  private static BrowserProfile validateBrowserProfile(
      Map<String, Object> body, RunRequest request) {
    boolean failure = body.keySet().equals(PROFILE_ERROR_FIELDS);
    if (!failure && !body.keySet().equals(PROFILE_SUCCESS_FIELDS)) {
      throw new IllegalArgumentException("Unexpected browser profile fields");
    }
    String scenario = string(body.get("scenario"), "scenario");
    String operation = string(body.get("operation"), "operation");
    int size = integer(body.get("size"), "size");
    if (!((hasStandardScenarios(size) && SCENARIOS.contains(scenario))
            || (hasIssue67(size) && ISSUE_67_SCENARIOS.contains(scenario)))
        || !OPERATIONS.contains(operation)
        || !request.getSizes().contains(size)) {
      throw new IllegalArgumentException("Unknown browser profile workload");
    }
    if (failure) {
      String error = string(body.get("error"), "error");
      if (error.isBlank() || error.length() > 512) {
        throw new IllegalArgumentException("Browser profile error is invalid");
      }
      return new BrowserProfile(scenario, operation, size, null, error);
    }
    String permutation = string(body.get("permutation"), "permutation");
    if (!PROFILE_PERMUTATION.matcher(permutation).matches()) {
      throw new IllegalArgumentException("Browser profile permutation is invalid");
    }
    Map<String, Object> trace = profileObject(body.get("trace"));
    if (!Set.of("resources", "frames", "stacks", "samples").containsAll(trace.keySet())
        || !trace.keySet().containsAll(Set.of("resources", "frames", "stacks", "samples"))) {
      throw new IllegalArgumentException("Unexpected browser profile trace fields");
    }
    return new BrowserProfile(scenario, operation, size, permutation, null);
  }

  private static boolean hasIssue67(int size) {
    return size == 4400 || size == 10000 || size == 20000;
  }

  private static boolean hasStandardScenarios(int size) {
    return size != 20000;
  }

  private static Map<String, Object> profileObject(Object value) {
    if (value instanceof Map<?, ?>) {
      @SuppressWarnings("unchecked")
      Map<String, Object> result = (Map<String, Object>) value;
      return result;
    }
    throw new IllegalArgumentException("Expected a JSON object");
  }

  static final class BrowserProfile {
    final String scenario;
    final String operation;
    final int size;
    final String permutation;
    final String error;

    BrowserProfile(String scenario, String operation, int size, String permutation, String error) {
      this.scenario = scenario;
      this.operation = operation;
      this.size = size;
      this.permutation = permutation;
      this.error = error;
    }
  }

  private static void validateTiming(Map<?, ?> row, String durationField, String throughputField) {
    double duration = measure(row.get(durationField), durationField, 3_600_000);
    Object throughput = row.get(throughputField);
    if (duration == 0 && throughput == null) {
      return;
    }
    measure(throughput, throughputField, 1_000_000_000_000.0);
  }

  private static double measure(Object value, String field, double upper) {
    if (value instanceof Number) {
      double number = ((Number) value).doubleValue();
      if (number >= 0 && number <= upper) {
        return number;
      }
    }
    throw new IllegalArgumentException(field + " is outside the supported numeric range");
  }

  private static Map<?, ?> object(Object value) {
    if (value instanceof Map) {
      return (Map<?, ?>) value;
    }
    throw new IllegalArgumentException("Expected a JSON object");
  }

  private static List<?> array(Object value) {
    if (value instanceof List) {
      return (List<?>) value;
    }
    throw new IllegalArgumentException("Expected a JSON array");
  }

  private static String string(Object value, String field) {
    if (value instanceof String) {
      return (String) value;
    }
    throw new IllegalArgumentException(field + " must be a string");
  }

  private static int integer(Object value, String field) {
    if (value instanceof Long) {
      long number = (Long) value;
      if (number >= Integer.MIN_VALUE && number <= Integer.MAX_VALUE) {
        return (int) number;
      }
    }
    throw new IllegalArgumentException(field + " must be an integer");
  }

  private static String readBody(HttpExchange exchange) throws IOException {
    String mediaType = exchange.getRequestHeaders().getFirst("Content-Type");
    if (mediaType == null
        || !"application/json".equalsIgnoreCase(mediaType.split(";", 2)[0].trim())) {
      throw new Problem(415, "Use application/json for benchmark requests");
    }
    byte[] body = exchange.getRequestBody().readNBytes(MAX_BODY_SIZE + 1);
    if (body.length > MAX_BODY_SIZE) {
      throw new Problem(413, "Benchmark request exceeds 1 MiB");
    }
    try {
      return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(body)).toString();
    } catch (CharacterCodingException exception) {
      throw new IllegalArgumentException("Benchmark requests must use UTF-8", exception);
    }
  }

  static void requireMethod(HttpExchange exchange, String method) throws Problem {
    if (!method.equals(exchange.getRequestMethod())) {
      exchange.getResponseHeaders().set("Allow", method);
      throw new Problem(405, "Method not allowed");
    }
  }

  static void sendProblem(HttpExchange exchange, int status, String message) throws IOException {
    sendJson(exchange, status, Map.of("error", message));
  }

  private static void sendJson(HttpExchange exchange, int status, Map<String, ?> body)
      throws IOException {
    StringBuilder json = new StringBuilder();
    Json.write(json, body);
    byte[] bytes = json.toString().getBytes(StandardCharsets.UTF_8);
    exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
    exchange.sendResponseHeaders(status, bytes.length);
    exchange.getResponseBody().write(bytes);
  }

  static final class Problem extends IOException {
    private final int status;

    Problem(int status, String message) {
      super(message);
      this.status = status;
    }

    int status() {
      return status;
    }
  }

  /** JSON values used by the two API schemas, with bounded nesting and strict number syntax. */
  static final class Json {
    private static final Pattern NUMBER =
        Pattern.compile("-?(?:0|[1-9][0-9]*)(?:\\.[0-9]+)?(?:[eE][+-]?[0-9]+)?");
    private final String text;
    private int cursor;

    private Json(String text) {
      this.text = text;
    }

    static Object parse(String text) {
      Json parser = new Json(text);
      Object value = parser.value(0);
      parser.skipSpace();
      if (parser.cursor != text.length()) {
        throw invalid();
      }
      return value;
    }

    static String encode(Object value) {
      StringBuilder json = new StringBuilder();
      write(json, value);
      return json.toString();
    }

    private Object value(int depth) {
      skipSpace();
      if (depth > 16 || cursor == text.length()) {
        throw invalid();
      }
      switch (text.charAt(cursor)) {
        case '{':
          return readObject(depth + 1);
        case '[':
          return readArray(depth + 1);
        case '"':
          return readString();
        case 'n':
          if (!text.startsWith("null", cursor)) {
            throw invalid();
          }
          cursor += 4;
          return null;
        default:
          return readNumber();
      }
    }

    private Map<String, Object> readObject(int depth) {
      Map<String, Object> result = new LinkedHashMap<>();
      cursor++;
      if (!take('}')) {
        do {
          String key = readString();
          if (result.containsKey(key) || !take(':')) {
            throw invalid();
          }
          result.put(key, value(depth));
        } while (take(','));
        require('}');
      }
      return result;
    }

    private List<Object> readArray(int depth) {
      List<Object> result = new ArrayList<>();
      cursor++;
      if (!take(']')) {
        do {
          result.add(value(depth));
        } while (take(','));
        require(']');
      }
      return result;
    }

    private String readString() {
      require('"');
      StringBuilder result = new StringBuilder();
      while (cursor < text.length()) {
        char character = text.charAt(cursor++);
        if (character == '"') {
          return result.toString();
        }
        if (character < 0x20) {
          throw invalid();
        }
        result.append(character == '\\' ? readEscape() : character);
      }
      throw invalid();
    }

    private char readEscape() {
      if (cursor == text.length()) {
        throw invalid();
      }
      char escape = text.charAt(cursor++);
      switch (escape) {
        case '"':
        case '/':
        case '\\':
          return escape;
        case 'b':
          return '\b';
        case 'f':
          return '\f';
        case 'n':
          return '\n';
        case 'r':
          return '\r';
        case 't':
          return '\t';
        case 'u':
          int codePoint = 0;
          for (int digit = 0; digit < 4; digit++) {
            if (cursor == text.length()) {
              throw invalid();
            }
            char hex = text.charAt(cursor++);
            int next = hex <= 'f' ? Character.digit(hex, 16) : -1;
            if (next < 0) {
              throw invalid();
            }
            codePoint = 16 * codePoint + next;
          }
          return (char) codePoint;
        default:
          throw invalid();
      }
    }

    private Number readNumber() {
      Matcher matcher = NUMBER.matcher(text).region(cursor, text.length());
      if (!matcher.lookingAt() || matcher.end() - cursor > 64) {
        throw invalid();
      }
      String token = matcher.group();
      cursor = matcher.end();
      try {
        if (token.indexOf('.') >= 0 || token.indexOf('e') >= 0 || token.indexOf('E') >= 0) {
          return Double.valueOf(token);
        }
        return Long.valueOf(token);
      } catch (NumberFormatException exception) {
        throw invalid();
      }
    }

    private void require(char character) {
      if (!take(character)) {
        throw invalid();
      }
    }

    private boolean take(char character) {
      skipSpace();
      if (cursor < text.length() && text.charAt(cursor) == character) {
        cursor++;
        return true;
      }
      return false;
    }

    private void skipSpace() {
      while (cursor < text.length() && " \t\r\n".indexOf(text.charAt(cursor)) >= 0) {
        cursor++;
      }
    }

    private static IllegalArgumentException invalid() {
      return new IllegalArgumentException("Invalid benchmark JSON");
    }

    static void write(StringBuilder out, Object value) {
      if (value instanceof Map) {
        out.append('{');
        String separator = "";
        for (Map.Entry<?, ?> entry : ((Map<?, ?>) value).entrySet()) {
          out.append(separator);
          quote(out, (String) entry.getKey());
          out.append(':');
          write(out, entry.getValue());
          separator = ",";
        }
        out.append('}');
      } else if (value instanceof List) {
        out.append('[');
        String separator = "";
        for (Object element : (List<?>) value) {
          out.append(separator);
          write(out, element);
          separator = ",";
        }
        out.append(']');
      } else if (value instanceof String) {
        quote(out, (String) value);
      } else {
        out.append(value);
      }
    }

    private static void quote(StringBuilder out, String value) {
      out.append('"');
      for (int index = 0; index < value.length(); index++) {
        char character = value.charAt(index);
        if (character == '"' || character == '\\') {
          out.append('\\').append(character);
        } else if (character < 0x20 || Character.isSurrogate(character)) {
          out.append("\\u").append(Integer.toHexString(0x10000 + character).substring(1));
        } else {
          out.append(character);
        }
      }
      out.append('"');
    }
  }
}
