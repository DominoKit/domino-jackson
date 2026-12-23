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

package org.dominokit.jackson.benchmarks.browser;

import com.google.gwt.core.client.EntryPoint;
import com.google.gwt.core.client.GWT;
import com.google.gwt.core.client.JavaScriptObject;
import com.google.gwt.core.client.Scheduler;
import com.google.gwt.dom.client.Document;
import com.google.gwt.dom.client.Element;
import com.google.gwt.json.client.JSONParser;
import com.google.gwt.user.client.Window;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.dominokit.jackson.ObjectMapper;
import org.dominokit.jackson.benchmarks.browser.ProfileWorkloadPlan.ProfileWorkload;
import org.dominokit.jackson.benchmarks.model.BenchmarkDataFactory;
import org.dominokit.jackson.benchmarks.model.BenchmarkMappers_ContainerMapperImpl;
import org.dominokit.jackson.benchmarks.model.BenchmarkMappers_Issue67MapperImpl;
import org.dominokit.jackson.benchmarks.model.BenchmarkMappers_LargeMapperImpl;
import org.dominokit.jackson.benchmarks.model.BenchmarkMappers_NestedMapperImpl;
import org.dominokit.jackson.benchmarks.model.BenchmarkMappers_NumericMapperImpl;
import org.dominokit.jackson.benchmarks.model.BenchmarkMappers_TemporalMapperImpl;
import org.dominokit.jackson.benchmarks.model.BenchmarkMappers_TextEnumMapperImpl;
import org.dominokit.jackson.benchmarks.model.Issue67Results;

/** Samples the two mapper operations separately in the diagnostic GWT build. */
public final class ProfileBenchmarkEntryPoint implements EntryPoint {
  private static final String RUN_ID_PATTERN = "[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}";
  private static final int PROFILE_MILLIS = 1000;

  private String runId;
  private String permutation;
  private int warmups;
  private List<ProfileWorkload> workloads;
  private Element status;
  private int nextWorkload;
  private PreparedWorkload prepared;
  private String preparedWorkloadKey;
  private String fixtureError;

  @Override
  public void onModuleLoad() {
    status = Document.get().getElementById("profile-status");
    runId = Window.Location.getParameter("runId");
    permutation = GWT.getPermutationStrongName();
    List<Integer> sizes = parseSizes(Window.Location.getParameter("sizes"));
    warmups = parameter("warmups");
    int iterations = parameter("iterations");
    if (!isEmbedded()
        || runId == null
        || !runId.matches(RUN_ID_PATTERN)
        || !Window.Location.getPath().equals("/gwt-profile/" + runId + "/" + permutation + "/")
        || sizes.isEmpty()
        || warmups < 1
        || warmups > 10
        || iterations < 1
        || iterations > 20) {
      status.setInnerText("Open the dashboard to run GWT profiles.");
      return;
    }
    workloads = ProfileWorkloadPlan.forSizes(sizes);
    scheduleNext();
  }

  private void scheduleNext() {
    Scheduler.get().scheduleDeferred(this::profileNext);
  }

  private void profileNext() {
    if (nextWorkload == workloads.size()) {
      prepared = null;
      status.setInnerText("GWT profiling complete.");
      return;
    }
    ProfileWorkload workload = workloads.get(nextWorkload++);
    boolean serialize = workload.getOperation().equals(ProfileWorkloadPlan.SERIALIZE);
    String workloadKey = workload.getSize() + ":" + workload.getScenario();
    status.setInnerText(
        "Profiling "
            + workload.getOperation()
            + " for "
            + workload.getScenario()
            + " at "
            + workload.getSize()
            + " objects.");
    if (!profilerAvailable()) {
      finish(workload, null, "This browser does not expose the JavaScript CPU profiler.");
      return;
    }

    try {
      // Workloads are paired: prepare one fixture when each serialize/deserialize pair starts.
      if (serialize || !workloadKey.equals(preparedWorkloadKey)) {
        prepared = null;
        fixtureError = null;
        try {
          prepared = prepare(workload);
          preparedWorkloadKey = workloadKey;
        } catch (RuntimeException error) {
          fixtureError = "Could not prepare the GWT profiling fixture.";
        }
      }
      if (fixtureError != null) {
        finish(workload, null, fixtureError);
        return;
      }
      PreparedWorkload fixture = prepared;
      Runnable operation = serialize ? fixture::serialize : fixture::deserialize;
      for (int i = 0; i < warmups; i++) {
        operation.run();
      }

      capture(
          () -> repeat(operation),
          (trace, error) -> {
            if (error == null && !fixture.validResult(serialize)) {
              error = "The mapper returned an unexpected result.";
            }
            finish(workload, trace, error);
          });
    } catch (RuntimeException error) {
      finish(workload, null, "The GWT profiling workload failed.");
    }
  }

  private static void repeat(Runnable operation) {
    double end = now() + PROFILE_MILLIS;
    do {
      operation.run();
    } while (now() < end);
  }

  private void finish(ProfileWorkload workload, JavaScriptObject trace, String error) {
    send(
        runId,
        workload.getScenario(),
        workload.getOperation(),
        workload.getSize(),
        permutation,
        trace,
        error);
    scheduleNext();
  }

  private static PreparedWorkload prepare(ProfileWorkload workload) {
    int size = workload.getSize();
    switch (workload.getScenario()) {
      case "numeric":
        return new PreparedScenario<>(
            BenchmarkDataFactory.numericBeans(size, 1),
            BenchmarkMappers_NumericMapperImpl.INSTANCE);
      case "text-enum":
        return new PreparedScenario<>(
            BenchmarkDataFactory.textEnumBeans(size, 2),
            BenchmarkMappers_TextEnumMapperImpl.INSTANCE);
      case "string-edge":
        return new PreparedScenario<>(
            BenchmarkDataFactory.stringEdgeBeans(size, 7),
            BenchmarkMappers_TextEnumMapperImpl.INSTANCE);
      case "temporal":
        return new PreparedScenario<>(
            BenchmarkDataFactory.temporalBeans(size, 3),
            BenchmarkMappers_TemporalMapperImpl.INSTANCE);
      case "containers":
        return new PreparedScenario<>(
            BenchmarkDataFactory.containerBeans(size, 4),
            BenchmarkMappers_ContainerMapperImpl.INSTANCE);
      case "nested":
        return new PreparedScenario<>(
            BenchmarkDataFactory.nestedBeans(size, 5), BenchmarkMappers_NestedMapperImpl.INSTANCE);
      case "mixed":
        return new PreparedScenario<>(
            BenchmarkDataFactory.mixedBeans(size, 6), BenchmarkMappers_LargeMapperImpl.INSTANCE);
      case "issue-67-dataset":
        return new Issue67PreparedScenario(BenchmarkDataFactory.issue67Results(size));
      case "issue-67-jsonparser-tree-parse":
        return new Issue67TreeParsePreparedScenario(BenchmarkDataFactory.issue67Results(size));
      default:
        throw new IllegalArgumentException("Unknown GWT profiling scenario");
    }
  }

  private static int parameter(String name) {
    try {
      return Integer.parseInt(Window.Location.getParameter(name));
    } catch (NumberFormatException error) {
      return 0;
    }
  }

  private static List<Integer> parseSizes(String value) {
    List<Integer> sizes = new ArrayList<>();
    if (value == null) {
      return sizes;
    }
    for (String part : value.split(",", -1)) {
      if (!part.equals("1000")
          && !part.equals("4400")
          && !part.equals("10000")
          && !part.equals("20000")) {
        return Collections.emptyList();
      }
      int size = Integer.parseInt(part);
      if (sizes.contains(size)) {
        return Collections.emptyList();
      }
      sizes.add(size);
    }
    return sizes;
  }

  private interface PreparedWorkload {
    void serialize();

    void deserialize();

    boolean validResult(boolean serialize);
  }

  private static final class PreparedScenario<T> implements PreparedWorkload {
    private final List<T> data;
    private final ObjectMapper<List<T>> mapper;
    private final String json;
    private String written;
    private List<T> decoded;

    private PreparedScenario(List<T> data, ObjectMapper<List<T>> mapper) {
      this.data = data;
      this.mapper = mapper;
      json = mapper.write(data);
    }

    @Override
    public void serialize() {
      written = mapper.write(data);
    }

    @Override
    public void deserialize() {
      decoded = mapper.read(json);
    }

    @Override
    public boolean validResult(boolean serialize) {
      return serialize
          ? written != null && written.length() == json.length()
          : decoded != null && decoded.size() == data.size();
    }
  }

  private static final class Issue67PreparedScenario implements PreparedWorkload {
    private final Issue67Results data;
    private final String json;
    private String written;
    private Issue67Results decoded;

    private Issue67PreparedScenario(Issue67Results data) {
      this.data = data;
      json = BenchmarkMappers_Issue67MapperImpl.INSTANCE.write(data);
    }

    @Override
    public void serialize() {
      written = BenchmarkMappers_Issue67MapperImpl.INSTANCE.write(data);
    }

    @Override
    public void deserialize() {
      decoded = BenchmarkMappers_Issue67MapperImpl.INSTANCE.read(json);
    }

    @Override
    public boolean validResult(boolean serialize) {
      return serialize
          ? written != null && written.length() == json.length()
          : decoded != null && decoded.homes != null && decoded.homes.size() == data.homes.size();
    }
  }

  private static final class Issue67TreeParsePreparedScenario implements PreparedWorkload {
    private final String json;
    private com.google.gwt.json.client.JSONValue parsed;

    private Issue67TreeParsePreparedScenario(Issue67Results data) {
      json = BenchmarkMappers_Issue67MapperImpl.INSTANCE.write(data);
    }

    @Override
    public void serialize() {
      throw new IllegalStateException("The JSONParser control only measures parsing");
    }

    @Override
    public void deserialize() {
      parsed = JSONParser.parseStrict(json);
    }

    @Override
    public boolean validResult(boolean serialize) {
      return !serialize && parsed != null;
    }
  }

  private interface ProfileResult {
    void accept(JavaScriptObject trace, String error);
  }

  private static native boolean isEmbedded() /*-{
    return $wnd.parent !== $wnd;
  }-*/;

  private static native boolean profilerAvailable() /*-{
    return typeof $wnd.Profiler === "function";
  }-*/;

  private static native double now() /*-{
    return $wnd.performance.now();
  }-*/;

  private static native void capture(Runnable task, ProfileResult result) /*-{
    var done = $entry(function(trace, error) {
      result.@org.dominokit.jackson.benchmarks.browser.ProfileBenchmarkEntryPoint.ProfileResult::accept(Lcom/google/gwt/core/client/JavaScriptObject;Ljava/lang/String;)(trace, error);
    });
    var profiler;
    try {
      profiler = new $wnd.Profiler({sampleInterval: 10, maxBufferSize: 3000});
    } catch (error) {
      done(null, "Chrome could not start the JavaScript CPU profiler.");
      return;
    }
    var runError = null;
    try {
      task.@java.lang.Runnable::run()();
    } catch (error) {
      runError = "The GWT profiling workload failed.";
    }
    profiler.stop().then(function(trace) {
      if (runError !== null) {
        done(null, runError);
      } else if (!trace.samples.length) {
        done(null, "Chrome captured no CPU samples for this workload.");
      } else {
        done(trace, null);
      }
    }, function() {
      done(null, "Chrome could not finish the JavaScript CPU profile.");
    });
  }-*/;

  private static native void send(
      String runId,
      String scenario,
      String operation,
      int size,
      String permutation,
      JavaScriptObject trace,
      String error) /*-{
    var message = {
      type: "benchmark-profile", runId: runId, scenario: scenario, operation: operation, size: size
    };
    if (error === null) {
      message.permutation = permutation;
      message.trace = trace;
    } else {
      message.error = error;
    }
    $wnd.parent.postMessage(message, $wnd.location.origin);
  }-*/;
}
