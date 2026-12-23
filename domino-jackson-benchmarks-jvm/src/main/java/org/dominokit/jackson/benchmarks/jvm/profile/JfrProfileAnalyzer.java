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

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import jdk.jfr.consumer.RecordedClass;
import jdk.jfr.consumer.RecordedEvent;
import jdk.jfr.consumer.RecordedMethod;
import jdk.jfr.consumer.RecordedStackTrace;
import jdk.jfr.consumer.RecordedThread;
import jdk.jfr.consumer.RecordingFile;
import org.dominokit.jackson.benchmarks.jvm.profile.ProfileSample.AllocationSample;
import org.dominokit.jackson.benchmarks.jvm.profile.ProfileSample.Frame;

/** Reads JFR samples and attributes them to the library methods in the selected JMH workload. */
public final class JfrProfileAnalyzer {
  private static final String BENCHMARK_CLASS =
      "org.dominokit.jackson.benchmarks.jvm.JacksonMapperBenchmark";
  private static final Map<String, String> OPERATIONS =
      Map.of("serialize", "write", "deserialize", "read");
  private static final Map<String, String> SCENARIOS =
      Map.of(
          "numeric", "Numeric",
          "text-enum", "TextEnum",
          "string-edge", "StringEdge",
          "temporal", "Temporal",
          "containers", "Containers",
          "nested", "Nested",
          "mixed", "Mixed");

  private JfrProfileAnalyzer() {}

  /** Streams one recording into a workload summary. */
  public static HotspotProfile analyze(Path recording, String operation, String scenario, int size)
      throws IOException {
    Aggregation aggregation = new Aggregation(operation, scenario, size);
    try (RecordingFile events = new RecordingFile(recording)) {
      while (events.hasMoreEvents()) {
        RecordedEvent event = events.readEvent();
        switch (event.getEventType().getName()) {
          case "jdk.ExecutionSample":
          case "jdk.NativeMethodSample":
            RecordedThread sampledThread = event.getThread("sampledThread");
            if (aggregation.isWorker(threadName(sampledThread))) {
              aggregation.recordCpu(frames(event.getStackTrace()));
            }
            break;
          case "jdk.ObjectAllocationSample":
            if (aggregation.isWorker(threadName(event.getThread()))) {
              RecordedClass objectClass = event.getClass("objectClass");
              String type = objectClass == null ? "<unknown>" : typeName(objectClass.getName());
              aggregation.recordAllocation(
                  type, event.getLong("weight"), frames(event.getStackTrace()));
            }
            break;
          default:
            break;
        }
      }
    }
    return aggregation.finish();
  }

  /** Applies the same aggregation to leaf-first sample stacks supplied by a caller. */
  public static HotspotProfile summarize(
      String operation,
      String scenario,
      int size,
      List<ProfileSample> cpuSamples,
      List<AllocationSample> allocationSamples) {
    Aggregation aggregation = new Aggregation(operation, scenario, size);
    for (ProfileSample sample : cpuSamples) {
      if (aggregation.isWorker(sample.threadName)) {
        aggregation.recordCpu(sample.frames);
      }
    }
    for (AllocationSample allocation : allocationSamples) {
      if (aggregation.isWorker(allocation.sample.threadName)) {
        aggregation.recordAllocation(
            allocation.allocatedType, allocation.weight, allocation.sample.frames);
      }
    }
    return aggregation.finish();
  }

  static boolean isKnownWorkload(String operation, String scenario) {
    return OPERATIONS.containsKey(operation) && SCENARIOS.containsKey(scenario);
  }

  private static String threadName(RecordedThread thread) {
    return thread == null ? null : thread.getJavaName();
  }

  private static List<Frame> frames(RecordedStackTrace trace) {
    if (trace == null) {
      return List.of();
    }
    List<Frame> frames = new ArrayList<>(trace.getFrames().size());
    trace
        .getFrames()
        .forEach(
            frame -> {
              RecordedMethod method = frame.getMethod();
              frames.add(
                  new Frame(
                      method.getType().getName(),
                      method.getName(),
                      method.getDescriptor(),
                      frame.getLineNumber()));
            });
    return frames;
  }

  private static String typeName(String name) {
    int dimensions = 0;
    while (dimensions < name.length() && name.charAt(dimensions) == '[') {
      dimensions++;
    }
    if (dimensions == 0 || dimensions == name.length()) {
      return name;
    }
    String type = name.substring(dimensions);
    if (type.startsWith("L") && type.endsWith(";")) {
      type = type.substring(1, type.length() - 1);
    } else {
      type =
          Map.of(
                  "Z", "boolean", "B", "byte", "C", "char", "S", "short", "I", "int", "J", "long",
                  "F", "float", "D", "double")
              .getOrDefault(type, type);
    }
    return type + "[]".repeat(dimensions);
  }

  private static final class Aggregation {
    private final String operation;
    private final String scenario;
    private final int size;
    private final Pattern workerNames;
    private final Map<String, MethodCount> methods = new HashMap<>();
    private final Map<String, AllocationCount> allocations = new HashMap<>();
    private int sampleCount;
    private int librarySampleCount;
    private int allocationSampleCount;

    Aggregation(String operation, String scenario, int size) {
      if (!isKnownWorkload(operation, scenario)) {
        throw new IllegalArgumentException("Unknown JVM workload: " + scenario + " " + operation);
      }
      this.operation = operation;
      this.scenario = scenario;
      this.size = size;
      String method = OPERATIONS.get(operation) + SCENARIOS.get(scenario);
      workerNames =
          Pattern.compile(
              Pattern.quote(BENCHMARK_CLASS + "." + method + "-jmh-worker-") + "[0-9]+");
    }

    boolean isWorker(String threadName) {
      return threadName != null && workerNames.matcher(threadName).matches();
    }

    void recordCpu(List<Frame> frames) {
      sampleCount++;
      Set<String> seen = new HashSet<>();
      for (int index = 0; index < frames.size(); index++) {
        Frame frame = frames.get(index);
        String key = frame.methodId();
        if (frame.isLibrary() && seen.add(key)) {
          methods.computeIfAbsent(key, unused -> new MethodCount()).add(frame, frames, index == 0);
        }
      }
      if (!seen.isEmpty()) {
        librarySampleCount++;
      }
    }

    void recordAllocation(String type, long weight, List<Frame> frames) {
      if (weight <= 0) {
        return;
      }
      allocationSampleCount++;
      for (Frame frame : frames) {
        if (frame.isLibrary()) {
          String key = type + ":" + frame.methodId() + ":" + frame.sourceLine;
          AllocationCount count =
              allocations.computeIfAbsent(key, unused -> new AllocationCount(type, frame));
          count.estimatedBytes += weight;
          count.samples++;
          return;
        }
      }
    }

    HotspotProfile finish() {
      List<HotspotProfile.Method> methodRows =
          methods.values().stream()
              .map(MethodCount::finish)
              .sorted(
                  Comparator.comparingInt(HotspotProfile.Method::getSelfSamples)
                      .reversed()
                      .thenComparing(
                          Comparator.comparingInt(HotspotProfile.Method::getInclusiveSamples)
                              .reversed())
                      .thenComparing(HotspotProfile.Method::getClassName)
                      .thenComparing(HotspotProfile.Method::getMethodName)
                      .thenComparing(HotspotProfile.Method::getMethodDescriptor))
              .collect(Collectors.toList());
      List<HotspotProfile.Allocation> allocationRows =
          allocations.values().stream()
              .map(AllocationCount::finish)
              .sorted(
                  Comparator.comparingLong(HotspotProfile.Allocation::getEstimatedBytes)
                      .reversed()
                      .thenComparing(HotspotProfile.Allocation::getClassName)
                      .thenComparing(HotspotProfile.Allocation::getMethodName)
                      .thenComparing(HotspotProfile.Allocation::getMethodDescriptor)
                      .thenComparing(HotspotProfile.Allocation::getAllocatedType)
                      .thenComparing(
                          HotspotProfile.Allocation::getSourceLine,
                          Comparator.nullsLast(Comparator.naturalOrder())))
              .collect(Collectors.toList());
      return new HotspotProfile(
          operation,
          scenario,
          size,
          sampleCount,
          librarySampleCount,
          allocationSampleCount,
          methodRows,
          allocationRows);
    }
  }

  private static final class MethodCount {
    private int selfSamples;
    private int inclusiveSamples;
    private Frame exampleFrame;
    private List<String> exampleStack;
    private boolean exampleIsSelf;

    void add(Frame frame, List<Frame> stack, boolean self) {
      inclusiveSamples++;
      if (self) {
        selfSamples++;
      }
      if (exampleFrame == null || (self && !exampleIsSelf)) {
        exampleFrame = frame;
        exampleStack = stack.stream().map(Frame::displayName).collect(Collectors.toList());
        exampleIsSelf = self;
      }
    }

    HotspotProfile.Method finish() {
      return new HotspotProfile.Method(exampleFrame, selfSamples, inclusiveSamples, exampleStack);
    }
  }

  private static final class AllocationCount {
    private final String type;
    private final Frame site;
    private long estimatedBytes;
    private int samples;

    AllocationCount(String type, Frame site) {
      this.type = type;
      this.site = site;
    }

    HotspotProfile.Allocation finish() {
      return new HotspotProfile.Allocation(type, site, estimatedBytes, samples);
    }
  }
}
