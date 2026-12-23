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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.dominokit.jackson.benchmarks.jvm.profile.ProfileSample.AllocationSample;
import org.dominokit.jackson.benchmarks.jvm.profile.ProfileSample.Frame;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class JfrProfileAnalyzerTest {
  private static final String BENCHMARK =
      "org.dominokit.jackson.benchmarks.jvm.JacksonMapperBenchmark";
  private static final String WORKER = BENCHMARK + ".readMixed-jmh-worker-1";
  private static final Frame QUOTED =
      new Frame("org.dominokit.jackson.stream.impl.NonBufferedJsonReader", "nextQuotedValue", 1003);
  private static final Frame BEAN =
      new Frame(
          "org.dominokit.jackson.deser.bean.AbstractBeanJsonDeserializer",
          "deserializeInline",
          451);
  private static final Frame APPEND = new Frame("java.lang.StringBuilder", "append", 179);
  private static final Frame HARNESS = new Frame(BENCHMARK, "readMixed", 50);

  @Rule public TemporaryFolder temporary = new TemporaryFolder();

  @Test
  public void countsSelfAndInclusiveAgainstAllSamplesFromTheSelectedWorker() {
    HotspotProfile profile =
        JfrProfileAnalyzer.summarize(
            "deserialize",
            "mixed",
            1000,
            List.of(
                sample(WORKER, QUOTED, BEAN, QUOTED, HARNESS),
                sample(WORKER, APPEND, QUOTED, BEAN, HARNESS),
                sample(WORKER, APPEND, HARNESS),
                sample(WORKER),
                sample("main", QUOTED),
                sample(BENCHMARK + ".writeMixed-jmh-worker-1", QUOTED),
                sample(WORKER + "-extra", QUOTED)),
            List.of());

    assertEquals("JVM", profile.getRuntime());
    assertEquals("deserialize", profile.getOperation());
    assertEquals("mixed", profile.getScenario());
    assertEquals(1000, profile.getSize());
    assertEquals(4, profile.getSampleCount());
    assertEquals(2, profile.getLibrarySampleCount());
    assertEquals(0, profile.getAllocationSampleCount());
    assertFalse(profile.isAllocationAvailable());
    assertEquals(2, profile.getMethods().size());
    HotspotProfile.Method quoted = profile.getMethods().get(0);
    assertEquals("nextQuotedValue", quoted.getMethodName());
    assertEquals(1, quoted.getSelfSamples());
    assertEquals(2, quoted.getInclusiveSamples());
    assertEquals(Integer.valueOf(1003), quoted.getSourceLine());
    assertEquals(
        "domino-jackson/src/main/java/org/dominokit/jackson/stream/impl/NonBufferedJsonReader.java",
        quoted.getSourcePath());
    assertEquals(
        List.of(
            "org.dominokit.jackson.stream.impl.NonBufferedJsonReader.nextQuotedValue:1003",
            "org.dominokit.jackson.deser.bean.AbstractBeanJsonDeserializer.deserializeInline:451",
            "org.dominokit.jackson.stream.impl.NonBufferedJsonReader.nextQuotedValue:1003",
            BENCHMARK + ".readMixed:50"),
        quoted.getExampleStack());
    HotspotProfile.Method bean = profile.getMethods().get(1);
    assertEquals("deserializeInline", bean.getMethodName());
    assertEquals(0, bean.getSelfSamples());
    assertEquals(2, bean.getInclusiveSamples());
  }

  @Test
  public void assignsAllocationWeightsToTheClosestLibrarySiteAndAllocatedType() {
    Frame differentSite =
        new Frame(
            "org.dominokit.jackson.stream.impl.NonBufferedJsonReader", "nextQuotedValue", 1013);
    HotspotProfile profile =
        JfrProfileAnalyzer.summarize(
            "deserialize",
            "mixed",
            1000,
            List.of(),
            List.of(
                allocation(WORKER, "byte[]", 120, APPEND, QUOTED, BEAN, HARNESS),
                allocation(WORKER, "byte[]", 30, QUOTED, BEAN),
                allocation(WORKER, "byte[]", 20, differentSite, BEAN),
                allocation(WORKER, "java.lang.String", 40, QUOTED, BEAN),
                allocation(WORKER, "byte[]", 500, APPEND, HARNESS),
                allocation("main", "byte[]", 600, QUOTED)));

    assertEquals(0, profile.getSampleCount());
    assertEquals(5, profile.getAllocationSampleCount());
    assertTrue(profile.isAllocationAvailable());
    assertEquals(3, profile.getAllocations().size());
    HotspotProfile.Allocation first = profile.getAllocations().get(0);
    assertEquals("nextQuotedValue", first.getMethodName());
    assertEquals("byte[]", first.getAllocatedType());
    assertEquals(Integer.valueOf(1003), first.getSourceLine());
    assertEquals(150L, first.getEstimatedBytes());
    assertEquals(2, first.getSampleCount());
    assertEquals("java.lang.String", profile.getAllocations().get(1).getAllocatedType());
    assertEquals(Integer.valueOf(1013), profile.getAllocations().get(2).getSourceLine());
  }

  @Test
  public void mapsNestedLibraryClassesToTheOuterFileAndPreservesUnknownLines() {
    Frame parser =
        new Frame("org.dominokit.jackson.utils.DefaultDateFormat$DateParser", "parse", -1);
    HotspotProfile profile =
        JfrProfileAnalyzer.summarize(
            "serialize",
            "text-enum",
            10000,
            List.of(sample(BENCHMARK + ".writeTextEnum-jmh-worker-2", parser)),
            List.of());

    assertEquals(1, profile.getSampleCount());
    HotspotProfile.Method method = profile.getMethods().get(0);
    assertEquals(
        "domino-jackson/src/main/java/org/dominokit/jackson/utils/DefaultDateFormat.java",
        method.getSourcePath());
    assertNull(method.getSourceLine());
  }

  @Test
  public void writerIgnoresFilesOutsideTheGeneratedWorkloadLayout() throws Exception {
    Path root = temporary.newFolder("profiles").toPath();
    Path output = temporary.getRoot().toPath().resolve("jvm-hotspots.json");
    Files.writeString(root.resolve("profile.jfr"), "outside a JMH trial directory");
    Path unknown = Files.createDirectories(root.resolve("1000/unknown/serialize/trial"));
    Files.writeString(unknown.resolve("profile.jfr"), "unknown scenario");

    ProfileReportWriter.write(root, output);

    ObjectMapper json = new ObjectMapper();
    assertEquals(json.createArrayNode(), json.readTree(output.toFile()));
  }

  private static ProfileSample sample(String threadName, Frame... frames) {
    return new ProfileSample(threadName, List.of(frames));
  }

  private static AllocationSample allocation(
      String threadName, String objectType, long weight, Frame... frames) {
    return new AllocationSample(threadName, List.of(frames), objectType, weight);
  }
}
