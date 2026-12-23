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
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.InputStream;
import java.net.BindException;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/** The localhost entry point for running and viewing benchmarks. */
public final class DashboardServer implements AutoCloseable {
  private static final String LOOPBACK = "127.0.0.1";
  private static final String PROFILE_PATH = "/gwt-profile/";
  private static final int PORT = 8765;
  private static final Map<String, String> DASHBOARD_ASSETS =
      Map.of(
          "/",
          "index.html",
          "/index.html",
          "index.html",
          "/dashboard.css",
          "dashboard.css",
          "/hotspot-view.js",
          "hotspot-view.js",
          "/dashboard.js",
          "dashboard.js");
  private static final Map<String, String> WEB_TYPES =
      Map.of(
          "html",
          "text/html; charset=utf-8",
          "js",
          "text/javascript; charset=utf-8",
          "css",
          "text/css; charset=utf-8",
          "map",
          "application/json; charset=utf-8",
          "gif",
          "image/gif",
          "png",
          "image/png");
  private static final Pattern ASSET_SEGMENT = Pattern.compile("[A-Za-z0-9_-][A-Za-z0-9_.-]*");

  private final HttpServer server;
  private final RunCoordinator runs;
  private final ExecutorService httpWorkers;

  private DashboardServer(HttpServer server, RunCoordinator runs, ExecutorService httpWorkers) {
    this.server = server;
    this.runs = runs;
    this.httpWorkers = httpWorkers;
  }

  /**
   * Starts the local dashboard using the repository configured by the launcher.
   *
   * @param args unused command line arguments
   */
  public static void main(String[] args) {
    try {
      Path repository = Path.of(System.getProperty("dashboard.repositoryRoot", "."));
      DashboardServer dashboard = start(repository, Integer.getInteger("dashboard.port", PORT));
      Runtime.getRuntime().addShutdownHook(new Thread(dashboard::close));
      System.out.println("Benchmark dashboard: http://" + LOOPBACK + ":" + dashboard.port() + "/");
    } catch (BindException exception) {
      System.err.println(
          "Could not start the benchmark dashboard: port " + PORT + " is already in use");
      System.exit(1);
    } catch (IOException exception) {
      System.err.println("Could not start the benchmark dashboard: " + exception.getMessage());
      System.exit(1);
    }
  }

  static DashboardServer start(Path root, int port) throws IOException {
    Path repository = root.toRealPath();
    ReportStore reports = new ReportStore(repository);
    HttpServer server = HttpServer.create(new InetSocketAddress(LOOPBACK, port), 16);
    RunCoordinator runs = new RunCoordinator(repository, reports);
    ExecutorService httpWorkers =
        new ThreadPoolExecutor(4, 4, 0, TimeUnit.SECONDS, new ArrayBlockingQueue<>(16));
    DashboardServer dashboard = new DashboardServer(server, runs, httpWorkers);
    String host = LOOPBACK + ":" + dashboard.port();
    DashboardApi api = new DashboardApi(runs, reports);
    Path gwtTarget = repository.resolve("domino-jackson-benchmarks/target");
    server.createContext("/", exchange -> handle(exchange, api, reports, host, gwtTarget));
    server.setExecutor(httpWorkers);
    server.start();
    return dashboard;
  }

  int port() {
    return server.getAddress().getPort();
  }

  @Override
  public void close() {
    server.stop(0);
    httpWorkers.shutdownNow();
    runs.close();
  }

  private static void handle(
      HttpExchange exchange, DashboardApi api, ReportStore reports, String host, Path gwtTarget)
      throws IOException {
    try {
      exchange.getResponseHeaders().set("Cache-Control", "no-store");
      exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
      exchange.getResponseHeaders().set("X-Frame-Options", "SAMEORIGIN");
      exchange.getResponseHeaders().set("Cross-Origin-Resource-Policy", "same-origin");
      exchange.getResponseHeaders().set("Referrer-Policy", "no-referrer");
      if (!exactHeader(exchange, "Host", host)) {
        throw new DashboardApi.Problem(403, "Use the dashboard's loopback address");
      }
      if (exchange.getRequestMethod().equals("POST")
          && !exactHeader(exchange, "Origin", "http://" + host)) {
        throw new DashboardApi.Problem(403, "Start benchmark actions from the dashboard page");
      }
      String path = exchange.getRequestURI().getRawPath();
      if (path.length() > 1024 || path.contains("%")) {
        throw new DashboardApi.Problem(404, "Unknown dashboard path");
      }
      if (path.startsWith("/api/")) {
        api.handle(exchange, path.substring(1).split("/", -1));
      } else {
        DashboardApi.requireMethod(exchange, "GET");
        if (path.startsWith("/gwt/")) {
          serveGwtAsset(exchange, gwtTarget, path.substring("/gwt/".length()));
        } else if (path.startsWith(PROFILE_PATH)) {
          serveProfileAsset(exchange, reports, path.substring(PROFILE_PATH.length()));
        } else {
          serveDashboardAsset(exchange, path);
        }
      }
    } catch (DashboardApi.Problem problem) {
      DashboardApi.sendProblem(exchange, problem.status(), problem.getMessage());
    } catch (IOException exception) {
      if (exchange.getResponseCode() < 0) {
        DashboardApi.sendProblem(exchange, 500, "Could not read or write benchmark results");
      }
    } finally {
      exchange.close();
    }
  }

  private static boolean exactHeader(HttpExchange exchange, String name, String expected) {
    List<String> values = exchange.getRequestHeaders().get(name);
    return values != null && values.size() == 1 && expected.equals(values.get(0));
  }

  private static void serveDashboardAsset(HttpExchange exchange, String path) throws IOException {
    String asset = DASHBOARD_ASSETS.get(path);
    if (asset != null) {
      try (InputStream input = DashboardServer.class.getResourceAsStream("/web/" + asset)) {
        if (input != null) {
          serveWebAsset(exchange, input, webType(asset));
          return;
        }
      }
    }
    throw new DashboardApi.Problem(404, "Unknown dashboard asset");
  }

  private static void serveGwtAsset(HttpExchange exchange, Path target, String asset)
      throws IOException {
    String filename = asset.isEmpty() ? "index.html" : asset;
    String type = webType(filename);
    if (type == null || (!filename.equals("index.html") && !filename.startsWith("benchmark/"))) {
      throw new DashboardApi.Problem(404, "Unknown browser benchmark asset");
    }
    String[] segments = filename.split("/", -1);
    for (String segment : segments) {
      if (!ASSET_SEGMENT.matcher(segment).matches()) {
        throw new DashboardApi.Problem(404, "Unknown browser benchmark asset");
      }
    }
    Path directory = browserBundle(target);
    for (int index = 0; index < segments.length - 1; index++) {
      directory = directory.resolve(segments[index]);
      if (!Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS)) {
        throw new DashboardApi.Problem(404, "Unknown browser benchmark asset");
      }
    }
    Path file = directory.resolve(segments[segments.length - 1]);
    if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
      throw new DashboardApi.Problem(404, "Unknown browser benchmark asset");
    }
    try (InputStream input = Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS)) {
      serveWebAsset(exchange, input, type);
    }
  }

  private static void serveProfileAsset(HttpExchange exchange, ReportStore reports, String asset)
      throws IOException {
    String[] segments = asset.split("/", -1);
    if (segments.length != 3
        || !(segments[2].isEmpty() || segments[2].equals(ReportStore.PROFILE_SCRIPT))) {
      throw new DashboardApi.Problem(404, "Unknown GWT profile asset");
    }
    boolean pageRequest = segments[2].isEmpty();
    String name = pageRequest ? ReportStore.PROFILE_PAGE : ReportStore.PROFILE_SCRIPT;
    Path file =
        reports
            .browserProfileAsset(segments[0], segments[1], name)
            .orElseThrow(() -> new DashboardApi.Problem(404, "Unknown GWT profile asset"));
    try (InputStream input = Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS)) {
      if (pageRequest) {
        exchange.getResponseHeaders().set("Document-Policy", "js-profiling");
      }
      serveWebAsset(exchange, input, webType(name));
    }
  }

  private static Path browserBundle(Path target) throws IOException {
    Path latest = null;
    FileTime lastModified = FileTime.fromMillis(0);
    if (Files.isDirectory(target, LinkOption.NOFOLLOW_LINKS)) {
      try (var directories = Files.newDirectoryStream(target, "domino-jackson-benchmarks-*")) {
        for (Path directory : directories) {
          Path benchmark = directory.resolve("benchmark");
          Path entry = benchmark.resolve("benchmark.nocache.js");
          if (Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS)
              && Files.isDirectory(benchmark, LinkOption.NOFOLLOW_LINKS)
              && Files.isRegularFile(entry, LinkOption.NOFOLLOW_LINKS)) {
            FileTime modified = Files.getLastModifiedTime(entry, LinkOption.NOFOLLOW_LINKS);
            if (latest == null || modified.compareTo(lastModified) > 0) {
              latest = directory;
              lastModified = modified;
            }
          }
        }
      }
    }
    if (latest == null) {
      throw new DashboardApi.Problem(
          404, "Compiled GWT benchmark not found. Run the dashboard launcher first.");
    }
    return latest;
  }

  private static String webType(String file) {
    return WEB_TYPES.get(file.substring(file.lastIndexOf('.') + 1));
  }

  private static void serveWebAsset(HttpExchange exchange, InputStream input, String type)
      throws IOException {
    exchange.getResponseHeaders().set("Content-Type", type);
    exchange.sendResponseHeaders(200, 0);
    input.transferTo(exchange.getResponseBody());
  }
}
