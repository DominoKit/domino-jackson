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

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;
import static java.nio.file.StandardOpenOption.CREATE_NEW;
import static java.nio.file.StandardOpenOption.WRITE;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Access to report files written by the local benchmark processes. */
final class ReportStore {
  private static final String BROWSER_REPORT = "browser-results.json";
  private static final String BROWSER_HOTSPOTS = "browser-hotspots.json";
  static final String PROFILE_PAGE = "profile.html";
  static final String PROFILE_SCRIPT = "benchmark_profile.nocache.js";
  private static final String PROFILE_BUILD = "gwt-profile";
  private static final Pattern PROFILE_PERMUTATION = Pattern.compile("[0-9A-F]{32}");
  private static final Pattern SCRIPT_PERMUTATION =
      Pattern.compile("var \\$strongName = '([0-9A-F]{32})';");
  private static final Pattern PROFILE_MAP_ARTIFACT =
      Pattern.compile("gwt-profile-([0-9A-F]{32})\\.symbolMap");
  private static final List<String> RESULTS =
      List.of(
          "jvm-results.json",
          "jvm-hotspots.json",
          "mixed-gc-results.json",
          "read-mixed.jfr",
          BROWSER_HOTSPOTS,
          "payload-sizes-1000.csv",
          "payload-sizes-10000.csv",
          "payload-sizes-20000.csv",
          BROWSER_REPORT);
  private static final List<String> LOGS =
      List.of(
          "process.log",
          "build.log",
          "jvm-results.log",
          "mixed-gc-results.log",
          "jfr-read-mixed.log");
  private static final Pattern RUN_ID =
      Pattern.compile("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}");
  private static final Pattern JVM_PROFILE =
      Pattern.compile(
          "jvm-profile-(1000|4400|10000|20000)-(numeric|text-enum|string-edge|temporal|containers|nested|mixed|issue-67-dataset|issue-67-jsonparser-tree-parse)"
              + "-(serialize|deserialize)\\.jfr");
  private static final Pattern BROWSER_PROFILE =
      Pattern.compile(
          "gwt-profile-(1000|4400|10000|20000)-(numeric|text-enum|string-edge|temporal|containers|nested|mixed|issue-67-dataset|issue-67-jsonparser-tree-parse)"
              + "-(serialize|deserialize)\\.json");

  private final Path target;
  private final Path root;
  private final Path benchmarkModule;

  ReportStore(Path repository) throws IOException {
    Path checkout = repository.toRealPath();
    target = checkout.resolve("target");
    root = target.resolve("performance-reports");
    benchmarkModule = checkout.resolve("domino-jackson-benchmarks");
    createDirectory(target);
    createDirectory(root);
  }

  static boolean isRunId(String id) {
    return RUN_ID.matcher(id).matches();
  }

  String createRun() throws IOException {
    if (!hasReportRoot()) {
      throw new IOException("Report root is unavailable");
    }
    String id = UUID.randomUUID().toString();
    Files.createDirectory(root.resolve(id));
    return id;
  }

  BufferedWriter openProcessLog(String id) throws IOException {
    return Files.newBufferedWriter(
        requireRunDirectory(id).resolve("process.log"),
        StandardCharsets.UTF_8,
        CREATE_NEW,
        WRITE,
        NOFOLLOW_LINKS);
  }

  void saveBrowserReport(String id, String contents) throws IOException {
    Path directory = requireRunDirectory(id);
    Path pending = Files.createTempFile(directory, ".browser-", ".json");
    try {
      Files.writeString(pending, contents, WRITE, NOFOLLOW_LINKS);
      Files.move(pending, directory.resolve(BROWSER_REPORT));
    } finally {
      Files.deleteIfExists(pending);
    }
  }

  synchronized void saveBrowserProfile(
      String id, String workloadName, String rawContents, List<Map<String, Object>> summaries)
      throws IOException {
    if (!BROWSER_PROFILE.matcher(workloadName).matches()) {
      throw new IllegalArgumentException("Invalid browser profile artifact name");
    }
    Path directory = requireRunDirectory(id);
    Path rawPending = Files.createTempFile(directory, ".gwt-profile-", ".json");
    Path summaryPending = Files.createTempFile(directory, ".browser-hotspots-", ".json");
    Path raw = directory.resolve(workloadName);
    Path summary = directory.resolve(BROWSER_HOTSPOTS);
    boolean rawCommitted = false;
    try {
      Files.writeString(rawPending, rawContents, StandardCharsets.UTF_8, NOFOLLOW_LINKS);
      Files.writeString(
          summaryPending,
          DashboardApi.Json.encode(summaries),
          StandardCharsets.UTF_8,
          NOFOLLOW_LINKS);
      Files.move(rawPending, raw, StandardCopyOption.ATOMIC_MOVE);
      rawCommitted = true;
      Files.move(
          summaryPending,
          summary,
          StandardCopyOption.ATOMIC_MOVE,
          StandardCopyOption.REPLACE_EXISTING);
    } catch (IOException | RuntimeException failure) {
      if (rawCommitted) {
        Files.deleteIfExists(raw);
      }
      throw failure;
    } finally {
      Files.deleteIfExists(rawPending);
      Files.deleteIfExists(summaryPending);
    }
  }

  synchronized void saveBrowserProfileFailure(String id, String workloadName, String rawContents)
      throws IOException {
    if (!BROWSER_PROFILE.matcher(workloadName).matches()) {
      throw new IllegalArgumentException("Invalid browser profile artifact name");
    }
    Path directory = requireRunDirectory(id);
    Path destination = directory.resolve(workloadName);
    Path pending = Files.createTempFile(directory, ".gwt-profile-", ".json");
    try {
      Files.writeString(pending, rawContents, StandardCharsets.UTF_8, NOFOLLOW_LINKS);
      Files.move(pending, destination, StandardCopyOption.ATOMIC_MOVE);
    } finally {
      Files.deleteIfExists(pending);
    }
  }

  /** Snapshots the one compiled script and its exact symbol map under the selected run. */
  synchronized BrowserProfileAssets stageBrowserProfileAssets(String id) throws IOException {
    Optional<BrowserProfileAssets> staged = browserProfileAssets(id);
    if (staged.isPresent()) {
      return staged.get();
    }
    Path run = requireRunDirectory(id);
    Path compiled = createProfileSnapshot(run);
    return readProfileSnapshot(compiled);
  }

  private Optional<BrowserProfileAssets> browserProfileAssets(String id) throws IOException {
    Optional<Path> directory = runDirectory(id).map(run -> run.resolve(PROFILE_BUILD));
    if (directory.isEmpty() || !Files.isDirectory(directory.get(), NOFOLLOW_LINKS)) {
      return Optional.empty();
    }
    return Optional.of(readProfileSnapshot(directory.get()));
  }

  Optional<Path> browserProfileSymbolMap(String id, String permutation) throws IOException {
    if (!PROFILE_PERMUTATION.matcher(permutation).matches()) {
      return Optional.empty();
    }
    return browserProfileAssets(id)
        .filter(assets -> assets.permutation.equals(permutation))
        .map(assets -> assets.symbolMap);
  }

  Optional<Path> browserProfileAsset(String id, String permutation, String assetName)
      throws IOException {
    if (!PROFILE_PERMUTATION.matcher(permutation).matches()
        || !(PROFILE_PAGE.equals(assetName) || PROFILE_SCRIPT.equals(assetName))) {
      return Optional.empty();
    }
    return browserProfileAssets(id)
        .filter(assets -> assets.permutation.equals(permutation))
        .map(assets -> PROFILE_PAGE.equals(assetName) ? assets.page : assets.script);
  }

  private Path createProfileSnapshot(Path run) throws IOException {
    Path build = requireProfileDirectory(benchmarkModule, "target");
    Path profile = requireProfileDirectory(build, PROFILE_BUILD);
    Path script = requireProfileDirectory(profile, "benchmark_profile").resolve(PROFILE_SCRIPT);
    Path maps =
        requireProfileDirectory(
            requireProfileDirectory(
                requireProfileDirectory(requireProfileDirectory(build, "gwt"), "deploy"),
                "benchmark_profile"),
            "symbolMaps");

    Path staging = Files.createTempDirectory(run, ".gwt-profile-");
    Path stagedScript = staging.resolve(PROFILE_SCRIPT);
    Path stagedPage = staging.resolve(PROFILE_PAGE);
    Path stagedMap = null;
    try {
      copyProfileFile(script, stagedScript);
      String permutation = scriptPermutation(stagedScript);
      String mapName = permutation + ".symbolMap";
      stagedMap = staging.resolve(mapName);
      copyProfileFile(maps.resolve(mapName), stagedMap);
      copyProfileFile(profile.resolve(PROFILE_PAGE), stagedPage);
      Path destination = run.resolve(PROFILE_BUILD);
      return Files.move(staging, destination, StandardCopyOption.ATOMIC_MOVE);
    } finally {
      Files.deleteIfExists(stagedScript);
      Files.deleteIfExists(stagedPage);
      if (stagedMap != null) {
        Files.deleteIfExists(stagedMap);
      }
      Files.deleteIfExists(staging);
    }
  }

  private static Path requireProfileDirectory(Path parent, String child) throws IOException {
    Path directory = parent.resolve(child);
    if (!Files.isDirectory(parent, NOFOLLOW_LINKS)
        || !Files.isDirectory(directory, NOFOLLOW_LINKS)) {
      throw new IOException("Compiled GWT profile assets are unavailable");
    }
    return directory;
  }

  private static void copyProfileFile(Path source, Path destination) throws IOException {
    if (!Files.isRegularFile(source, NOFOLLOW_LINKS)) {
      throw new IOException("Compiled GWT profile asset is unavailable: " + source.getFileName());
    }
    try (InputStream input = Files.newInputStream(source, NOFOLLOW_LINKS)) {
      Files.copy(input, destination);
    }
  }

  private static BrowserProfileAssets readProfileSnapshot(Path directory) throws IOException {
    Path script = directory.resolve(PROFILE_SCRIPT);
    String permutation = scriptPermutation(script);
    Path page = directory.resolve(PROFILE_PAGE);
    Path symbolMap = directory.resolve(permutation + ".symbolMap");
    if (!Files.isRegularFile(page, NOFOLLOW_LINKS)
        || !Files.isRegularFile(symbolMap, NOFOLLOW_LINKS)) {
      throw new IOException("Compiled GWT profile assets are incomplete");
    }
    return new BrowserProfileAssets(permutation, page, script, symbolMap);
  }

  private static String scriptPermutation(Path script) throws IOException {
    if (!Files.isRegularFile(script, NOFOLLOW_LINKS)) {
      throw new IOException("Compiled GWT profile script is unavailable");
    }
    try (InputStream input = Files.newInputStream(script, NOFOLLOW_LINKS)) {
      // The single-script linker writes the permutation in the script preamble.
      String preamble = new String(input.readNBytes(65536), StandardCharsets.UTF_8);
      Matcher matcher = SCRIPT_PERMUTATION.matcher(preamble);
      if (matcher.find()) {
        return matcher.group(1);
      }
    }
    throw new IOException("No permutation found in the compiled GWT profile script");
  }

  static final class BrowserProfileAssets {
    private final String permutation;
    private final Path page;
    private final Path script;
    private final Path symbolMap;

    private BrowserProfileAssets(String permutation, Path page, Path script, Path symbolMap) {
      this.permutation = permutation;
      this.page = page;
      this.script = script;
      this.symbolMap = symbolMap;
    }

    String getPermutation() {
      return permutation;
    }
  }

  Optional<Path> artifact(String id, String name) {
    Matcher map = PROFILE_MAP_ARTIFACT.matcher(name);
    if (map.matches()) {
      try {
        return browserProfileSymbolMap(id, map.group(1));
      } catch (IOException ignored) {
        return Optional.empty();
      }
    }
    if (!RESULTS.contains(name)
        && !LOGS.contains(name)
        && !isJvmProfile(name)
        && !BROWSER_PROFILE.matcher(name).matches()) {
      return Optional.empty();
    }
    return runDirectory(id)
        .map(directory -> directory.resolve(name))
        .filter(path -> Files.isRegularFile(path, NOFOLLOW_LINKS));
  }

  List<String> artifacts(String id) {
    List<String> names =
        Stream.concat(RESULTS.stream(), LOGS.stream())
            .filter(name -> artifact(id, name).isPresent())
            .collect(Collectors.toList());
    runDirectory(id).ifPresent(directory -> names.addAll(jvmProfileNames(directory)));
    runDirectory(id).ifPresent(directory -> names.addAll(browserProfileNames(directory)));
    try {
      browserProfileAssets(id)
          .ifPresent(assets -> names.add("gwt-profile-" + assets.permutation + ".symbolMap"));
    } catch (IOException ignored) {
      // An incomplete profile snapshot cannot be downloaded.
    }
    return names;
  }

  private static List<String> jvmProfileNames(Path directory) {
    try (Stream<Path> files = Files.list(directory)) {
      return files
          .filter(file -> Files.isRegularFile(file, NOFOLLOW_LINKS))
          .map(file -> file.getFileName().toString())
          .filter(ReportStore::isJvmProfile)
          .sorted()
          .collect(Collectors.toList());
    } catch (IOException | UncheckedIOException ignored) {
      return List.of();
    }
  }

  private static List<String> browserProfileNames(Path directory) {
    try (Stream<Path> files = Files.list(directory)) {
      return files
          .filter(file -> Files.isRegularFile(file, NOFOLLOW_LINKS))
          .map(file -> file.getFileName().toString())
          .filter(name -> BROWSER_PROFILE.matcher(name).matches())
          .sorted()
          .collect(Collectors.toList());
    } catch (IOException | UncheckedIOException ignored) {
      return List.of();
    }
  }

  private static boolean isJvmProfile(String name) {
    return JVM_PROFILE.matcher(name).matches();
  }

  boolean hasResults(String id) {
    for (String name : RESULTS) {
      Optional<Path> file = artifact(id, name);
      if (file.isPresent()) {
        try {
          if (Files.size(file.get()) > 0) {
            return true;
          }
        } catch (IOException ignored) {
          // A disappearing artifact cannot count as a saved result.
        }
      }
    }
    return false;
  }

  private Optional<Path> runDirectory(String id) {
    if (!isRunId(id) || !hasReportRoot()) {
      return Optional.empty();
    }
    Path directory = root.resolve(id);
    return Files.isDirectory(directory, NOFOLLOW_LINKS) ? Optional.of(directory) : Optional.empty();
  }

  private Path requireRunDirectory(String id) throws IOException {
    return runDirectory(id).orElseThrow(() -> new IOException("Report directory is unavailable"));
  }

  private boolean hasReportRoot() {
    return Files.isDirectory(target, NOFOLLOW_LINKS) && Files.isDirectory(root, NOFOLLOW_LINKS);
  }

  private static void createDirectory(Path path) throws IOException {
    try {
      Files.createDirectory(path);
    } catch (FileAlreadyExistsException exception) {
      if (!Files.isDirectory(path, NOFOLLOW_LINKS)) {
        throw exception;
      }
    }
  }
}
