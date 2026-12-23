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
import com.google.gwt.core.client.Scheduler;
import com.google.gwt.dom.client.Document;
import com.google.gwt.dom.client.Element;
import com.google.gwt.json.client.JSONParser;
import com.google.gwt.user.client.Window;
import com.google.gwt.user.client.ui.Button;
import com.google.gwt.user.client.ui.RootPanel;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.dominokit.jackson.ObjectMapper;
import org.dominokit.jackson.benchmarks.model.BenchmarkDataFactory;
import org.dominokit.jackson.benchmarks.model.BenchmarkMappers_ContainerMapperImpl;
import org.dominokit.jackson.benchmarks.model.BenchmarkMappers_Issue67MapperImpl;
import org.dominokit.jackson.benchmarks.model.BenchmarkMappers_LargeMapperImpl;
import org.dominokit.jackson.benchmarks.model.BenchmarkMappers_NestedMapperImpl;
import org.dominokit.jackson.benchmarks.model.BenchmarkMappers_NumericMapperImpl;
import org.dominokit.jackson.benchmarks.model.BenchmarkMappers_TemporalMapperImpl;
import org.dominokit.jackson.benchmarks.model.BenchmarkMappers_TextEnumMapperImpl;
import org.dominokit.jackson.benchmarks.model.Issue67Results;

/** Production compiled GWT benchmark. Input preparation happens outside timed sections. */
public class BrowserBenchmarkEntryPoint implements EntryPoint {
  private static final String RUN_ID_PATTERN = "[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}";

  private final List<String> rows = new ArrayList<>();
  private Element tableBody;
  private int warmups;
  private int iterations;

  @Override
  public void onModuleLoad() {
    Element report = RootPanel.get("report").getElement();
    String runId = Window.Location.getParameter("runId");
    boolean dashboardRun = isEmbedded() && runId != null;
    warmups = parameter("warmups", 2);
    iterations = parameter("iterations", 5);
    List<Integer> sizes =
        dashboardRun
            ? dashboardSizes(Window.Location.getParameter("sizes"))
            : Collections.singletonList(parameter("size", 1000));
    if (dashboardRun
        && (!runId.matches(RUN_ID_PATTERN)
            || sizes.isEmpty()
            || warmups < 1
            || warmups > 10
            || iterations < 1
            || iterations > 20)) {
      report.setInnerText("Invalid dashboard benchmark settings.");
      return;
    }

    if (dashboardRun) {
      Document.get().getElementById("benchmark-title").setAttribute("hidden", "");
      report.removeAttribute("aria-labelledby");
      report.setAttribute("role", "status");
    }
    report.setInnerText("Running the GWT benchmark…");
    Scheduler.get().scheduleDeferred(() -> measure(report, dashboardRun ? runId : null, sizes));
  }

  private void measure(Element report, String runId, List<Integer> sizes) {
    if (runId == null) {
      report.setInnerText("");
      appendText(
          report,
          "p",
          "Warmup iterations: " + warmups + ". Measured iterations: " + iterations + ".");
      prepareTable(report);
    }
    try {
      for (int size : sizes) {
        runSize(size);
      }
      String json = "[" + String.join(",", rows) + "]";
      if (runId != null) {
        report.setInnerText("GWT benchmark complete.");
        sendReport(runId, json);
      } else {
        installReport(json);
        Button download = new Button("Download JSON report");
        download.addClickHandler(event -> downloadReport());
        RootPanel.get("report").add(download);
      }
    } catch (RuntimeException error) {
      appendText(report, "p", "GWT benchmark stopped: " + error.getMessage());
      throw error;
    }
  }

  private List<Integer> dashboardSizes(String value) {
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

  private int parameter(String name, int fallback) {
    try {
      return Integer.parseInt(Window.Location.getParameter(name));
    } catch (NumberFormatException error) {
      return fallback;
    }
  }

  private void runSize(int size) {
    if (size == 20000) {
      runIssue67(BenchmarkDataFactory.issue67Results(size));
      return;
    }
    run(
        "numeric",
        BenchmarkDataFactory.numericBeans(size, 1),
        BenchmarkMappers_NumericMapperImpl.INSTANCE);
    run(
        "text-enum",
        BenchmarkDataFactory.textEnumBeans(size, 2),
        BenchmarkMappers_TextEnumMapperImpl.INSTANCE);
    run(
        "string-edge",
        BenchmarkDataFactory.stringEdgeBeans(size, 7),
        BenchmarkMappers_TextEnumMapperImpl.INSTANCE);
    run(
        "temporal",
        BenchmarkDataFactory.temporalBeans(size, 3),
        BenchmarkMappers_TemporalMapperImpl.INSTANCE);
    run(
        "containers",
        BenchmarkDataFactory.containerBeans(size, 4),
        BenchmarkMappers_ContainerMapperImpl.INSTANCE);
    run(
        "nested",
        BenchmarkDataFactory.nestedBeans(size, 5),
        BenchmarkMappers_NestedMapperImpl.INSTANCE);
    run(
        "mixed",
        BenchmarkDataFactory.mixedBeans(size, 6),
        BenchmarkMappers_LargeMapperImpl.INSTANCE);
    if (size == 4400 || size == 10000) {
      runIssue67(BenchmarkDataFactory.issue67Results(size));
    }
  }

  private void runIssue67(Issue67Results data) {
    String json = BenchmarkMappers_Issue67MapperImpl.INSTANCE.write(data);
    for (int i = 0; i < warmups; i++) {
      BenchmarkMappers_Issue67MapperImpl.INSTANCE.write(data);
      BenchmarkMappers_Issue67MapperImpl.INSTANCE.read(json);
      JSONParser.parseStrict(json);
    }

    double write = 0;
    double read = 0;
    double treeParse = 0;
    for (int i = 0; i < iterations; i++) {
      double start = now();
      String output = BenchmarkMappers_Issue67MapperImpl.INSTANCE.write(data);
      double written = now();
      Issue67Results decoded = BenchmarkMappers_Issue67MapperImpl.INSTANCE.read(json);
      double finished = now();
      write += written - start;
      read += finished - written;
      if (decoded.homes.size() != data.homes.size() || output.length() != json.length()) {
        throw new IllegalStateException("Benchmark output changed unexpectedly for issue-67");
      }
      double treeStart = now();
      if (JSONParser.parseStrict(json) == null) {
        throw new IllegalStateException("GWT JSONParser returned no value for issue-67");
      }
      treeParse += now() - treeStart;
    }
    write /= iterations;
    read /= iterations;
    treeParse /= iterations;
    double writeObjectsPerSecond = data.homes.size() * 1000.0 / write;
    double readObjectsPerSecond = data.homes.size() * 1000.0 / read;
    if (tableBody != null) {
      appendRow(
          "issue-67-dataset",
          data.homes.size(),
          json.length(),
          write,
          read,
          writeObjectsPerSecond,
          readObjectsPerSecond);
    }
    rows.add(
        "{\"scenario\":\"issue-67-dataset\",\"size\":"
            + data.homes.size()
            + ",\"warmups\":"
            + warmups
            + ",\"iterations\":"
            + iterations
            + ",\"writeMsPerList\":"
            + jsonNumber(write)
            + ",\"readMsPerList\":"
            + jsonNumber(read)
            + ",\"jsonChars\":"
            + json.length()
            + ",\"writeObjectsPerSecond\":"
            + jsonNumber(writeObjectsPerSecond)
            + ",\"readObjectsPerSecond\":"
            + jsonNumber(readObjectsPerSecond)
            + "}");
    if (tableBody != null) {
      appendRow(
          "issue-67-jsonparser-tree-parse",
          data.homes.size(),
          json.length(),
          0,
          treeParse,
          0,
          data.homes.size() * 1000.0 / treeParse);
    }
    rows.add(
        "{\"scenario\":\"issue-67-jsonparser-tree-parse\",\"size\":"
            + data.homes.size()
            + ",\"warmups\":"
            + warmups
            + ",\"iterations\":"
            + iterations
            + ",\"writeMsPerList\":0,\"readMsPerList\":"
            + jsonNumber(treeParse)
            + ",\"jsonChars\":"
            + json.length()
            + ",\"writeObjectsPerSecond\":0,\"readObjectsPerSecond\":"
            + jsonNumber(data.homes.size() * 1000.0 / treeParse)
            + "}");
  }

  private <T> void run(String scenario, List<T> data, ObjectMapper<List<T>> mapper) {
    String json = mapper.write(data);
    for (int i = 0; i < warmups; i++) {
      mapper.write(data);
      mapper.read(json);
    }

    double write = 0;
    double read = 0;
    for (int i = 0; i < iterations; i++) {
      double start = now();
      String output = mapper.write(data);
      double written = now();
      List<T> decoded = mapper.read(json);
      double finished = now();
      write += written - start;
      read += finished - written;
      if (decoded.size() != data.size() || output.length() != json.length()) {
        throw new IllegalStateException("Benchmark output changed unexpectedly for " + scenario);
      }
    }
    write /= iterations;
    read /= iterations;
    int size = data.size();
    double writeObjectsPerSecond = size * 1000.0 / write;
    double readObjectsPerSecond = size * 1000.0 / read;
    if (tableBody != null) {
      appendRow(
          scenario, size, json.length(), write, read, writeObjectsPerSecond, readObjectsPerSecond);
    }

    rows.add(
        "{\"scenario\":\""
            + scenario
            + "\",\"size\":"
            + size
            + ",\"warmups\":"
            + warmups
            + ",\"iterations\":"
            + iterations
            + ",\"writeMsPerList\":"
            + jsonNumber(write)
            + ",\"readMsPerList\":"
            + jsonNumber(read)
            + ",\"jsonChars\":"
            + json.length()
            + ",\"writeObjectsPerSecond\":"
            + jsonNumber(writeObjectsPerSecond)
            + ",\"readObjectsPerSecond\":"
            + jsonNumber(readObjectsPerSecond)
            + "}");
  }

  private void prepareTable(Element report) {
    Element table = Document.get().createTableElement();
    table.setAttribute("aria-label", "GWT benchmark results");
    report.appendChild(table);
    Element header = Document.get().createTHeadElement();
    table.appendChild(header);
    Element row = Document.get().createTRElement();
    header.appendChild(row);
    for (String name :
        new String[] {
          "Scenario",
          "Size",
          "Write ms/list",
          "Read ms/list",
          "JSON chars",
          "Write objects/s",
          "Read objects/s"
        }) {
      appendText(row, "th", name).setAttribute("scope", "col");
    }
    tableBody = Document.get().createTBodyElement();
    table.appendChild(tableBody);
  }

  private void appendRow(
      String scenario,
      int size,
      int characters,
      double write,
      double read,
      double writeObjectsPerSecond,
      double readObjectsPerSecond) {
    Element row = Document.get().createTRElement();
    tableBody.appendChild(row);
    appendText(row, "th", scenario).setAttribute("scope", "row");
    for (String item :
        new String[] {
          String.valueOf(size),
          jsonNumber(write),
          jsonNumber(read),
          String.valueOf(characters),
          displayNumber(writeObjectsPerSecond),
          displayNumber(readObjectsPerSecond)
        }) {
      appendText(row, "td", item);
    }
  }

  private static Element appendText(Element parent, String tag, String value) {
    Element element = Document.get().createElement(tag);
    element.setInnerText(value);
    parent.appendChild(element);
    return element;
  }

  private static String jsonNumber(double number) {
    return Double.isFinite(number) ? Double.toString(number) : "null";
  }

  private static String displayNumber(double number) {
    return Double.isFinite(number) ? Double.toString(number) : "—";
  }

  private static native double now() /*-{
    return $wnd.performance.now();
  }-*/;

  private static native boolean isEmbedded() /*-{
    return $wnd.parent !== $wnd;
  }-*/;

  private static native void sendReport(String runId, String json) /*-{
    $wnd.dispatchEvent(new $wnd.CustomEvent("domino-benchmark-report", {
      detail: {type: "benchmark-results", runId: runId, results: $wnd.JSON.parse(json)}
    }));
  }-*/;

  private static native void installReport(String json) /*-{
    $wnd.downloadBenchmarkReport = function() {
      var blob = new $wnd.Blob([json], {type: "application/json"});
      var link = $wnd.document.createElement("a");
      var url = $wnd.URL.createObjectURL(blob);
      link.href = url;
      link.download = "domino-jackson-browser-benchmark.json";
      $wnd.document.body.appendChild(link);
      link.click();
      link.parentNode.removeChild(link);
      $wnd.setTimeout(function() { $wnd.URL.revokeObjectURL(url); }, 1000);
    };
  }-*/;

  private static native void downloadReport() /*-{
    $wnd.downloadBenchmarkReport();
  }-*/;
}
