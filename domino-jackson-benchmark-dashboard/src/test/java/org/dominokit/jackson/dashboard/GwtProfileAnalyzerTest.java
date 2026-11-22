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

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class GwtProfileAnalyzerTest {
  @Rule public TemporaryFolder temporary = new TemporaryFolder();

  @Test
  public void expandsStacksMapsLibraryFramesAndKeepsStacklessSamplesInDenominator()
      throws Exception {
    Path map = symbolMap();
    Map<String, Object> profile = GwtProfileAnalyzer.analyze(envelope(trace()), map);

    assertEquals("GWT", profile.get("runtime"));
    assertEquals(4, profile.get("sampleCount"));
    assertEquals(2, profile.get("librarySampleCount"));
    assertEquals(2, profile.get("unmappedSampleCount"));
    assertFalse((Boolean) profile.get("allocationAvailable"));
    List<?> methods = (List<?>) profile.get("methods");
    assertEquals(2, methods.size());
    Map<?, ?> leaf = (Map<?, ?>) methods.get(0);
    assertEquals("org.dominokit.jackson.Writer", leaf.get("className"));
    assertEquals("write", leaf.get("methodName"));
    assertEquals("org/dominokit/jackson/Writer.java", leaf.get("sourcePath"));
    assertEquals(52, leaf.get("sourceLine"));
    assertEquals("declaration", leaf.get("sourceLineType"));
    assertEquals(2, leaf.get("selfSamples"));
    assertEquals(2, leaf.get("inclusiveSamples"));
    assertTrue(((List<?>) leaf.get("exampleStack")).contains("org.dominokit.jackson.Writer.write"));
  }

  @Test
  public void unknownAndAmbiguousNamesRemainUnmapped() throws Exception {
    Path map = temporary.newFile("ambiguous.symbolMap").toPath();
    Files.writeString(
        map,
        "# jsName, jsniIdent, className, memberName, sourceUri, sourceLine, fragmentNumber\n"
            + "a,,org.dominokit.jackson.Reader,read,org/dominokit/jackson/Reader.java,41,0\n"
            + "a,,org.dominokit.jackson.Writer,write,org/dominokit/jackson/Writer.java,52,0\n");
    Map<String, Object> profile = GwtProfileAnalyzer.analyze(envelope(trace()), map);
    assertEquals(4, profile.get("sampleCount"));
    assertEquals(0, profile.get("librarySampleCount"));
    assertEquals(4, profile.get("unmappedSampleCount"));
  }

  @Test(expected = IllegalArgumentException.class)
  public void rejectsInvalidStackReferences() throws Exception {
    Map<String, Object> malformed = new java.util.LinkedHashMap<>(trace());
    @SuppressWarnings("unchecked")
    List<Map<String, Object>> samples =
        new ArrayList<>((List<Map<String, Object>>) malformed.get("samples"));
    samples.set(0, Map.of("stackId", 500));
    malformed.put("samples", samples);
    GwtProfileAnalyzer.analyze(envelope(malformed), symbolMap());
  }

  private Path symbolMap() throws Exception {
    Path map = temporary.newFile("profile.symbolMap").toPath();
    Files.writeString(
        map,
        "# jsName, jsniIdent, className, memberName, sourceUri, sourceLine, fragmentNumber\n"
            + "a,,org.dominokit.jackson.Reader,read,org/dominokit/jackson/Reader.java,41,0\n"
            + "b,,org.dominokit.jackson.Writer,write,org/dominokit/jackson/Writer.java,52,0\n");
    return map;
  }

  private static Map<String, Object> envelope(Map<String, Object> trace) {
    return Map.of(
        "scenario", "numeric",
        "operation", "serialize",
        "size", 1000,
        "permutation", "0123456789ABCDEF0123456789ABCDEF",
        "trace", trace);
  }

  private static Map<String, Object> trace() {
    return Map.of(
        "resources", List.of("benchmark_profile.nocache.js"),
        "frames",
            List.of(
                Map.of("name", "a", "resourceId", 0, "line", 1, "column", 1),
                Map.of("name", "b", "resourceId", 0, "line", 2, "column", 1),
                Map.of("name", "scheduler", "resourceId", 0, "line", 3, "column", 1)),
        "stacks",
            List.of(
                Map.of("frameId", 0), Map.of("frameId", 1, "parentId", 0), Map.of("frameId", 2)),
        "samples",
            List.of(
                Map.of("stackId", 1, "timestamp", 1),
                Map.of("stackId", 1, "timestamp", 2),
                Map.of("stackId", 2, "timestamp", 3),
                Map.of("timestamp", 4)));
  }
}
