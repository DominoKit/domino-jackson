"use strict";

const byId = id => document.getElementById(id);
const settings = byId("run-settings");
const sizeInputs = [...settings.querySelectorAll('input[name="size"]')];
const rerunButton = byId("rerun");
const clearButton = byId("clear-report");
const scenarios = new Map([
  ["numeric", "Numeric"],
  ["text-enum", "Text and enum"],
  ["temporal", "Temporal and big numbers"],
  ["containers", "Containers"],
  ["nested", "Nested objects"],
  ["mixed", "Mixed fields"],
]);
const jmhScenarios = new Map([
  ["Numeric", "numeric"],
  ["TextEnum", "text-enum"],
  ["Temporal", "temporal"],
  ["Containers", "containers"],
  ["Nested", "nested"],
  ["Mixed", "mixed"],
]);
const modeLabels = { BOTH: "JVM and GWT", JVM: "JVM only", GWT: "GWT only" };
const stageLabels = new Map([
  ["build", "Build benchmark artifacts"],
  ["jvm", "JMH baseline"],
  ["payload", "JVM payload sizes"],
  ["gc", "Mixed workload GC profile"],
  ["jfr", "Mixed deserialization JFR profile"],
  ["browser", "GWT browser timings"],
]);
const jvmStages = ["build", "jvm", "payload", "gc", "jfr"];
const artifactLabels = new Map([
  ["jvm-results.json", "JMH baseline JSON"],
  ["mixed-gc-results.json", "Mixed workload GC results JSON"],
  ["read-mixed.jfr", "Mixed deserialization JFR recording"],
  ["browser-results.json", "GWT browser results JSON"],
  ["payload-sizes-1000.csv", "JVM payload CSV (1,000 objects)"],
  ["payload-sizes-10000.csv", "JVM payload CSV (10,000 objects)"],
  ["process.log", "Full process log"],
  ["build.log", "Maven build log"],
  ["jvm-results.log", "JMH baseline log"],
  ["mixed-gc-results.log", "GC profile log"],
  ["jfr-read-mixed.log", "JFR profile log"],
]);
const browserFields = [
  "scenario", "size", "warmups", "iterations", "writeMsPerList", "readMsPerList",
  "jsonChars", "writeObjectsPerSecond", "readObjectsPerSecond",
];
const runIdPattern = /^[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}$/;
const integers = new Intl.NumberFormat(undefined, { maximumFractionDigits: 0 });
const measurements = new Intl.NumberFormat(undefined, { maximumSignificantDigits: 5 });

let currentRun;
let starting = false;
let uploading = false;
let lastMode;
let pollTimer;
let browserFrame;
let visibleStage;
let loadingFrame = false;
let browserIssue = "";

function isRunning() {
  return starting || currentRun?.status === "running";
}

function updateControls() {
  byId("settings-fields").disabled = isRunning();
  rerunButton.disabled = isRunning() || !lastMode;
  clearButton.disabled = isRunning() || !currentRun;
}

function status(text, type) {
  const element = byId("run-status");
  if (element.textContent !== text) element.textContent = text;
  element.dataset.status = type;
}

function showMessage(id, message) {
  const element = byId(id);
  if (element.textContent !== message) element.textContent = message;
  element.hidden = !message;
}

function format(value, formatter = measurements) {
  return Number.isFinite(value) ? formatter.format(value) : "—";
}

function makeElement(tag, value) {
  const element = document.createElement(tag);
  if (value !== undefined) element.textContent = value;
  return element;
}

function runUrl(runId) {
  return "/api/runs/" + runId;
}

function artifactUrl(runId, name) {
  return runUrl(runId) + "/artifacts/" + name;
}

function jsonOptions(body) {
  return {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(body),
  };
}

async function request(url, options) {
  const response = await fetch(url, options);
  if (!response.ok) {
    const problem = await response.json().catch(() => ({}));
    const error = new Error(problem.error || "Request failed (HTTP " + response.status + ").");
    error.status = response.status;
    throw error;
  }
  return response;
}

function removeBrowserFrame() {
  browserFrame?.remove();
  browserFrame = undefined;
  browserIssue = "";
}

function resetReport() {
  byId("report").hidden = true;
  byId("empty-report").hidden = false;
  for (const id of ["run-summary", "highlight-list", "artifacts", "report-path", "profile-notes"]) {
    byId(id).replaceChildren();
  }
  for (const id of ["jvm-results", "browser-results", "gc-results"]) {
    byId(id).hidden = true;
    byId(id).querySelector("tbody").replaceChildren();
  }
  byId("highlights").hidden = true;
  showMessage("report-error", "");
}

function clearReport() {
  currentRun = undefined;
  visibleStage = undefined;
  resetReport();
  byId("stages").hidden = true;
  byId("process-output").hidden = true;
  byId("output-tail").textContent = "";
  showMessage("run-error", "");
  status("Ready to run.", "idle");
  updateControls();
}

async function startRun(mode) {
  if (isRunning() || !settings.reportValidity()) return;
  const sizes = sizeInputs.filter(input => input.checked).map(input => Number(input.value));
  if (!sizes.length) {
    showMessage("run-error", "Select at least one list size.");
    sizeInputs[0].focus();
    return;
  }

  starting = true;
  updateControls();
  showMessage("run-error", "");
  status("Starting benchmark…", "running");
  try {
    const response = await request("/api/runs", jsonOptions({
      mode, sizes, warmups: byId("warmups").valueAsNumber, iterations: byId("iterations").valueAsNumber,
    }));
    const run = await response.json();
    if (!runIdPattern.test(run.runId)) throw new Error("The server returned an invalid run ID.");
    lastMode = mode;
    resetReport();
    applySnapshot(run);
  } catch (error) {
    showMessage("run-error", error.message);
    status("Could not start a run.", "failed");
  } finally {
    starting = false;
    updateControls();
  }
}

settings.addEventListener("submit", event => {
  event.preventDefault();
  startRun(event.submitter?.value || "BOTH");
});
for (const input of sizeInputs) {
  input.addEventListener("change", () => {
    if (byId("run-error").textContent === "Select at least one list size.") showMessage("run-error", "");
  });
}
rerunButton.addEventListener("click", () => startRun(lastMode));
clearButton.addEventListener("click", clearReport);

function pollLater(run) {
  window.clearTimeout(pollTimer);
  pollTimer = window.setTimeout(() => pollRun(run), 1200);
}

async function pollRun(previous) {
  try {
    const response = await request(runUrl(previous.runId));
    const run = await response.json();
    if (currentRun !== previous) return;
    if (run.runId !== previous.runId) throw new Error("The response did not match the current run.");
    applySnapshot(run);
  } catch (error) {
    if (currentRun !== previous) return;
    if (error.status === 404) {
      applySnapshot({ ...previous, status: "failed", error: error.message });
      return;
    }
    showMessage("run-error", "Could not read run progress. Retrying…");
    pollLater(previous);
  }
}

function applySnapshot(run) {
  currentRun = run;
  updateControls();
  const stage = stageLabels.get(run.stage) || run.stage;
  const messages = {
    running: stage + " in progress…",
    complete: "Run complete.",
    partial: "Partial report. " + stage + " stopped.",
    failed: "Run stopped at " + stage + ".",
  };
  status(messages[run.status], run.status);
  showMessage("run-error", [run.error || (run.stage === "browser" && browserIssue),
    run.exitCode > 0 ? "Process exit code " + run.exitCode + "." : ""]
    .filter(Boolean).join(" "));
  updateStages(run);
  byId("process-output").hidden = !run.outputTail;
  const log = byId("output-tail");
  if (log.textContent !== run.outputTail) log.textContent = run.outputTail;

  if (run.status === "running") {
    if (run.stage === "browser" && run.mode !== "JVM" && !browserFrame && !loadingFrame) {
      prepareBrowserFrame(run);
    }
    pollLater(run);
  } else {
    window.clearTimeout(pollTimer);
    removeBrowserFrame();
    renderReport(run);
  }
}

function updateStages(run) {
  const key = run.runId + "/" + run.stage + "/" + run.status;
  if (key === visibleStage) return;
  visibleStage = key;
  const list = byId("stages");
  const stages = [...(run.mode === "GWT" ? [] : jvmStages), ...(run.mode === "JVM" ? [] : ["browser"])];
  const active = stages.indexOf(run.stage);
  const items = stages.map((step, index) => {
    const complete = run.status === "complete" || index < active;
    const isActive = index === active;
    let state = "Pending";
    if (complete) state = "Done";
    else if (isActive) state = run.status === "running" ? "In progress" : "Stopped";
    const item = makeElement("li", stageLabels.get(step) + " · " + state);
    if (complete) item.dataset.state = "done";
    if (isActive) item.setAttribute("aria-current", "step");
    return item;
  });
  list.replaceChildren(...items);
  list.hidden = false;
}

async function prepareBrowserFrame(run) {
  loadingFrame = true;
  try {
    await request("/gwt/");
    if (!isBrowserStage(run.runId)) return;
    const query = new URLSearchParams({
      runId: run.runId, sizes: run.sizes.join(","), warmups: run.warmups, iterations: run.iterations,
    });
    browserIssue = "";
    showMessage("run-error", "");
    browserFrame = document.createElement("iframe");
    browserFrame.title = "GWT benchmark runner";
    browserFrame.src = "/gwt/?" + query;
    byId("browser-frame").append(browserFrame);
  } catch (error) {
    if (isBrowserStage(run.runId)) {
      browserIssue = "Could not load the GWT benchmark. " + error.message;
      showMessage("run-error", browserIssue);
    }
  } finally {
    loadingFrame = false;
  }
}

function isBrowserStage(runId) {
  return currentRun?.runId === runId && currentRun.status === "running"
    && currentRun.stage === "browser" && currentRun.mode !== "JVM";
}

function inRange(number, maximum) {
  return Number.isFinite(number) && number >= 0 && number <= maximum;
}

function validTiming(duration, through) {
  return inRange(duration, 3600000) && ((duration === 0 && through === null) || inRange(through, 1e12));
}

function validBrowserRows(rows, run) {
  if (!Array.isArray(rows) || rows.length !== scenarios.size * run.sizes.length) return false;
  const seen = new Set();
  return rows.every(row => {
    if (!row || typeof row !== "object" || Array.isArray(row)
        || Object.keys(row).length !== browserFields.length
        || !browserFields.every(field => Object.hasOwn(row, field))) return false;
    if (!scenarios.has(row.scenario) || !run.sizes.includes(row.size)
        || row.warmups !== run.warmups || row.iterations !== run.iterations
        || !Number.isInteger(row.jsonChars) || row.jsonChars < 1 || row.jsonChars > 2147483647
        || !validTiming(row.writeMsPerList, row.writeObjectsPerSecond)
        || !validTiming(row.readMsPerList, row.readObjectsPerSecond)) return false;
    const key = rowKey(row.scenario, row.size);
    if (seen.has(key)) return false;
    seen.add(key);
    return true;
  });
}

window.addEventListener("message", async event => {
  if (event.origin !== location.origin || !browserFrame || event.source !== browserFrame.contentWindow
      || uploading) return;
  const message = event.data;
  if (!message || typeof message !== "object" || Array.isArray(message) || Object.keys(message).length !== 3
      || message.type !== "benchmark-results" || !isBrowserStage(message.runId)) return;
  const run = currentRun;
  if (!validBrowserRows(message.results, run)) return;

  uploading = true;
  try {
    const response = await request(runUrl(run.runId) + "/browser-report", jsonOptions({
      results: message.results,
      userAgent: navigator.userAgent.slice(0, 512),
    }));
    const result = await response.json();
    if (isBrowserStage(run.runId) && result.runId === run.runId) applySnapshot(result);
  } catch (error) {
    if (isBrowserStage(run.runId)) {
      browserIssue = "Could not save the GWT report. " + error.message;
      showMessage("run-error", browserIssue);
    }
  } finally {
    uploading = false;
  }
});

function presentArtifacts(run) {
  const names = run.artifacts.filter(name => artifactLabels.has(name));
  const links = names.map(name => {
    const link = makeElement("a", artifactLabels.get(name));
    link.href = artifactUrl(run.runId, name);
    link.title = name;
    const entry = makeElement("li");
    entry.append(link);
    return entry;
  });
  byId("artifacts").replaceChildren(...links);
  byId("no-artifacts").hidden = !!links.length;
  byId("report-path").textContent = "target/performance-reports/" + run.runId + "/";
}

function presentSummary(run, browser, baseline) {
  const started = new Date(run.startedAt);
  const fields = [
    ["Run ID", run.runId],
    ["Started", Number.isNaN(started.valueOf()) ? run.startedAt : started.toLocaleString()],
    ["Status", { complete: "Complete", partial: "Partial", failed: "Failed" }[run.status]],
    ["Mode", modeLabels[run.mode]],
    ["List sizes", run.sizes.map(size => format(size, integers)).join(", ")],
    ["Warmup / measured iterations", run.warmups + " / " + run.iterations],
    ["JDK", baseline?.[0]?.jdkVersion || run.javaVersion],
  ];
  if (browser?.userAgent) fields.push(["Browser", browser.userAgent]);
  byId("run-summary").replaceChildren(...fields.map(([label, value]) => {
    const group = makeElement("div");
    group.append(makeElement("dt", label), makeElement("dd", value));
    return group;
  }));
}

async function readResultFiles(run) {
  const files = run.artifacts.filter(name => artifactLabels.has(name) && /\.(json|csv)$/.test(name));
  const results = await Promise.allSettled(files.map(async name => {
    const response = await request(artifactUrl(run.runId, name));
    const data = name.endsWith(".json") ? await response.json() : await response.text();
    if ((name === "jvm-results.json" || name === "mixed-gc-results.json") && !Array.isArray(data)) {
      throw new Error("Expected JMH result rows.");
    }
    if (name === "browser-results.json" && !validBrowserRows(data?.results, run)) {
      throw new Error("Expected GWT result rows.");
    }
    return data;
  }));
  const data = new Map();
  const errors = [];
  results.forEach((result, index) => {
    if (result.status === "fulfilled") data.set(files[index], result.value);
    else errors.push(files[index]);
  });
  return { data, errors };
}

function rowKey(scenario, size) {
  return scenario + "/" + size;
}

function parseJmhRow(raw, sizes) {
  const method = /\.(write|read)(Numeric|TextEnum|Temporal|Containers|Nested|Mixed)$/.exec(raw?.benchmark);
  const size = Number(raw?.params?.size);
  if (!method || !sizes.includes(size)) return undefined;
  return { scenario: jmhScenarios.get(method[2]), size, operation: method[1] };
}

function jvmRows(run, files) {
  const rows = new Map();
  function getRow(scenario, size) {
    const key = rowKey(scenario, size);
    if (!rows.has(key)) rows.set(key, { scenario, size });
    return rows.get(key);
  }
  for (const source of files.get("jvm-results.json") || []) {
    const parsed = parseJmhRow(source, run.sizes);
    if (!parsed) continue;
    const { scenario, size, operation } = parsed;
    const metric = source.primaryMetric;
    if (!Number.isFinite(metric?.score)) continue;
    if (source.mode === "avgt" && metric.scoreUnit === "ms/op") {
      getRow(scenario, size)[operation + "MsPerList"] = metric.score;
    }
    if (source.mode === "thrpt" && metric.scoreUnit === "ops/ms") {
      getRow(scenario, size)[operation + "ObjectsPerSecond"] = metric.score * 1000 * size;
    }
  }
  for (const size of run.sizes) {
    const csv = files.get("payload-sizes-" + size + ".csv");
    if (!csv) continue;
    for (const line of csv.trim().split(/\r?\n/).slice(1)) {
      const [scenario, sizeValue, jsonChars] = line.split(",");
      if (scenarios.has(scenario) && Number(sizeValue) === size && Number(jsonChars) > 0) {
        getRow(scenario, size).jsonChars = Number(jsonChars);
      }
    }
  }
  return orderedRows(run, rows);
}

function orderedRows(run, rows) {
  return run.sizes.flatMap(size => [...scenarios.keys()]
    .map(scenario => rows.get(rowKey(scenario, size))).filter(Boolean));
}

function gcRows(run, source) {
  const rows = [];
  for (const entry of source || []) {
    const parsed = parseJmhRow(entry, run.sizes);
    if (parsed?.scenario !== "mixed") continue;
    const metrics = entry.secondaryMetrics;
    rows.push([
      parsed.operation === "write" ? "Serialize" : "Deserialize",
      format(parsed.size, integers),
      format(metrics?.["gc.alloc.rate.norm"]?.score, integers),
      format(metrics?.["gc.alloc.rate"]?.score),
      format(metrics?.["gc.count"]?.score, integers),
      format(metrics?.["gc.time"]?.score),
    ]);
  }
  return rows;
}

function timingCells(row) {
  return [
    scenarios.get(row.scenario), format(row.size, integers),
    format(row.writeMsPerList), format(row.readMsPerList),
    format(row.writeObjectsPerSecond, integers), format(row.readObjectsPerSecond, integers),
    format(row.jsonChars, integers),
  ];
}

function renderRows(id, rows) {
  const section = byId(id);
  section.hidden = !rows.length;
  section.querySelector("tbody").replaceChildren(...rows.map(([label, ...values]) => {
    const row = makeElement("tr");
    const heading = makeElement("th", label);
    heading.scope = "row";
    row.append(heading, ...values.map(value => makeElement("td", value)));
    return row;
  }));
}

function slowest(rows, size, field) {
  return rows.filter(row => row.size === size && Number.isFinite(row[field]))
    .reduce((max, row) => !max || row[field] > max[field] ? row : max, undefined);
}

function presentHighlights(run, jvm, gwt) {
  const findings = [];
  for (const [name, rows] of [["JVM", jvm], ["GWT", gwt]]) {
    const size = Math.max(...run.sizes.filter(size => rows.some(row => row.size === size)));
    const write = slowest(rows, size, "writeMsPerList");
    const read = slowest(rows, size, "readMsPerList");
    const parts = [];
    if (write) parts.push("slowest write " + scenarios.get(write.scenario) + " (" + format(write.writeMsPerList) + " ms/list)");
    if (read) parts.push("slowest read " + scenarios.get(read.scenario) + " (" + format(read.readMsPerList) + " ms/list)");
    if (parts.length) findings.push(name + ", " + format(size, integers) + " objects: " + parts.join("; ") + ".");
  }
  const hasJfr = run.artifacts.includes("read-mixed.jfr");
  const evidence = [];
  if (hasJfr) evidence.push("Use the JFR recording to inspect CPU and allocation stacks for mixed deserialization.");
  if (gwt.length) evidence.push("Record a separate Chrome DevTools Performance trace to investigate browser hot spots.");
  if (findings.length) evidence.unshift("Elapsed time identifies candidates for investigation. Profile evidence is needed to attribute a cause.");
  byId("highlight-list").replaceChildren(...findings.map(item => makeElement("li", item)));
  byId("profile-notes").textContent = evidence.join(" ");
  byId("highlights").hidden = !findings.length && !evidence.length;
}

async function renderReport(run) {
  byId("empty-report").hidden = true;
  byId("report").hidden = false;
  presentSummary(run);
  presentArtifacts(run);
  const { data, errors } = await readResultFiles(run);
  if (currentRun !== run) return;
  if (errors.length) showMessage("report-error", "Could not display " + errors.join(", ") + ". Check the saved files and logs.");
  const browser = data.get("browser-results.json");
  const browserRows = orderedRows(run, new Map(
    (browser?.results || []).map(row => [rowKey(row.scenario, row.size), row]),
  ));
  const jvm = jvmRows(run, data);
  presentSummary(run, browser, data.get("jvm-results.json"));
  renderRows("jvm-results", jvm.map(timingCells));
  renderRows("browser-results", browserRows.map(timingCells));
  renderRows("gc-results", gcRows(run, data.get("mixed-gc-results.json")));
  presentHighlights(run, jvm, browserRows);
}
