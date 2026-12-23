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

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class ReportStoreTest {
  @Rule public TemporaryFolder temporary = new TemporaryFolder();

  @Test
  public void createsDistinctGeneratedDirectoriesUnderTheReportRoot() throws Exception {
    Path repository = temporary.getRoot().toPath();
    ReportStore store = new ReportStore(repository);
    String first = store.createRun();
    String second = store.createRun();
    assertEquals(UUID.fromString(first).toString(), first);
    assertNotEquals(first, second);
    assertTrue(Files.isDirectory(repository.resolve("target/performance-reports").resolve(first)));
    assertTrue(Files.isDirectory(repository.resolve("target/performance-reports").resolve(second)));
  }

  @Test
  public void onlyListsKnownRegularFilesInTheRequestedRun() throws Exception {
    Path repository = temporary.getRoot().toPath();
    ReportStore store = new ReportStore(repository);
    String run = store.createRun();
    Path directory = repository.resolve("target/performance-reports").resolve(run);
    Path payload = Files.writeString(directory.resolve("payload-sizes-1000.csv"), "payload");
    Files.writeString(directory.resolve("payload-sizes-999.csv"), "unsupported");
    Files.createDirectory(directory.resolve("build.log"));
    assertEquals(List.of("payload-sizes-1000.csv"), store.artifacts(run));
    assertEquals(payload.toRealPath(), store.artifact(run, "payload-sizes-1000.csv").orElseThrow());
    assertFalse(store.artifact(run, "payload-sizes-999.csv").isPresent());
    assertFalse(store.artifact(run, "../payload-sizes-1000.csv").isPresent());
    assertFalse(store.artifact("../" + run, "payload-sizes-1000.csv").isPresent());
  }

  @Test
  public void rejectsSymbolicLinksAsArtifactsAndRunDirectories() throws Exception {
    Path repository = temporary.getRoot().toPath();
    ReportStore store = new ReportStore(repository);
    String run = store.createRun();
    Path root = repository.resolve("target/performance-reports");
    Path outside = Files.createDirectory(repository.resolve("outside"));
    Path privateFile = Files.writeString(outside.resolve("jvm-results.json"), "private");
    Files.createSymbolicLink(root.resolve(run).resolve("jvm-results.json"), privateFile);
    assertFalse(store.artifact(run, "jvm-results.json").isPresent());
    String linked = UUID.randomUUID().toString();
    Files.createSymbolicLink(root.resolve(linked), outside);
    assertFalse(store.artifact(linked, "jvm-results.json").isPresent());
  }
}
