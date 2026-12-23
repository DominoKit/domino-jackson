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

package org.dominokit.jackson.benchmarks.jvm.profile;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;
import static java.nio.file.StandardOpenOption.CREATE;
import static java.nio.file.StandardOpenOption.TRUNCATE_EXISTING;
import static java.nio.file.StandardOpenOption.WRITE;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Exports a JVM hotspot JSON array from the generated profile directories. */
public final class ProfileReportWriter {
  private static final Set<String> SIZES = Set.of("1000", "10000", "20000");

  private ProfileReportWriter() {}

  /** Exports diagnostic profiles from the script's workload folders. */
  public static void main(String[] args) throws IOException {
    if (args.length != 2) {
      throw new IllegalArgumentException("Usage: ProfileReportWriter <profile-root> <output-json>");
    }
    write(Path.of(args[0]), Path.of(args[1]));
  }

  /**
   * Reads recordings from size/scenario/operation/JMH-trial/profile.jfr. Writes all readable
   * summaries before reporting any recording errors to the caller.
   */
  public static void write(Path profileRoot, Path output) throws IOException {
    List<HotspotProfile> profiles = new ArrayList<>();
    List<IOException> failures = new ArrayList<>();
    List<Path> recordings;
    try (Stream<Path> found = Files.walk(profileRoot, 5)) {
      recordings =
          found
              .filter(path -> isProfile(profileRoot.relativize(path)))
              .filter(path -> Files.isRegularFile(path, NOFOLLOW_LINKS))
              .sorted()
              .collect(Collectors.toList());
    }
    for (Path recording : recordings) {
      Path workload = profileRoot.relativize(recording);
      String scenario = workload.getName(1).toString();
      String operation = workload.getName(2).toString();
      int size = Integer.parseInt(workload.getName(0).toString());
      try {
        profiles.add(JfrProfileAnalyzer.analyze(recording, operation, scenario, size));
      } catch (IOException failure) {
        failures.add(new IOException("Could not read JVM profile " + workload, failure));
      }
    }
    try (BufferedWriter writer =
        Files.newBufferedWriter(
            output, StandardCharsets.UTF_8, CREATE, TRUNCATE_EXISTING, WRITE, NOFOLLOW_LINKS)) {
      new ObjectMapper().writerWithDefaultPrettyPrinter().writeValue(writer, profiles);
    }
    if (!failures.isEmpty()) {
      IOException failure =
          new IOException("Could not read " + failures.size() + " JVM profile(s)");
      failures.forEach(failure::addSuppressed);
      throw failure;
    }
  }

  private static boolean isProfile(Path relative) {
    return relative.getNameCount() == 5
        && "profile.jfr".equals(relative.getFileName().toString())
        && SIZES.contains(relative.getName(0).toString())
        && JfrProfileAnalyzer.isKnownWorkload(
            relative.getName(2).toString(), relative.getName(1).toString());
  }
}
