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
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Access to report files written by the local benchmark processes. */
final class ReportStore {
  private static final String BROWSER_REPORT = "browser-results.json";
  private static final List<String> RESULTS =
      List.of(
          "jvm-results.json",
          "jvm-hotspots.json",
          "mixed-gc-results.json",
          "read-mixed.jfr",
          "payload-sizes-1000.csv",
          "payload-sizes-10000.csv",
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
          "jvm-profile-(1000|10000)-(numeric|text-enum|temporal|containers|nested|mixed)"
              + "-(serialize|deserialize)\\.jfr");

  private final Path target;
  private final Path root;

  ReportStore(Path repository) throws IOException {
    target = repository.toRealPath().resolve("target");
    root = target.resolve("performance-reports");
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

  Optional<Path> artifact(String id, String name) {
    if (!RESULTS.contains(name) && !LOGS.contains(name) && !isJvmProfile(name)) {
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
