"use strict";

const byId = id => document.getElementById(id);
const settings = byId("run-settings");
const sizeInputs = [...settings.querySelectorAll('input[name="size"]')];
const rerunButton = byId("rerun");
const clearButton = byId("clear-report");
const scenarios = new Map([
  ["numeric", "Numeric"],
  ["text-enum", "Text and enum"],
  ["string-edge", "String edge cases"],
  ["temporal", "Temporal and big numbers"],
  ["containers", "Containers"],
  ["nested", "Nested objects"],
  ["mixed", "Mixed fields"],
  ["issue-67-dataset", "Issue #67 homes dataset"],
  ["issue-67-jsonparser-tree-parse", "Issue #67 generic JSON tree parse only"],
]);
const jmhScenarios = new Map([
  ["Numeric", "numeric"],
  ["TextEnum", "text-enum"],
  ["StringEdge", "string-edge"],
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
  ["browser-profile", "GWT CPU profiles"],
]);
const jvmStages = ["build", "jvm", "payload", "gc", "jfr"];
const artifactLabels = new Map([
  ["jvm-results.json", "JMH baseline JSON"],
  ["jvm-hotspots.json", "JVM source-attributed hotspot summaries"],
  ["browser-hotspots.json", "GWT source-attributed hotspot summaries"],
  ["mixed-gc-results.json", "Mixed workload GC results JSON"],
  ["read-mixed.jfr", "Mixed deserialization JFR recording"],
  ["browser-results.json", "GWT browser results JSON"],
  ["payload-sizes-1000.csv", "JVM payload CSV (1,000 objects)"],
  ["payload-sizes-10000.csv", "JVM payload CSV (10,000 objects)"],
  ["payload-sizes-20000.csv", "JVM payload CSV (20,000 objects)"],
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
let browserFrameStage;
let profileQueue = [];
let processingProfileQueue = false;
let profileQueueGeneration = 0;
let profileSeen = new Set();
let hotspotProfiles = [];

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
  browserFrameStage = undefined;
}

function resetReport() {
  byId("report").hidden = true;
  byId("empty-report").hidden = false;
  for (const id of ["run-summary", "highlight-list", "artifacts", "report-path", "profile-notes", "hotspot-tables"]) {
    byId(id).replaceChildren();
  }
  for (const id of ["jvm-results", "browser-results", "gc-results", "hotspot-results"]) {
    byId(id).hidden = true;
    byId(id).querySelector("tbody")?.replaceChildren();
  }
  for (const id of ["hotspot-runtime", "hotspot-operation", "hotspot-scenario", "hotspot-size"]) {
    if (byId(id)) byId(id).value = "";
  }
  byId("hotspot-coverage").textContent = "";
  byId("hotspot-status").textContent = "";
  byId("no-hotspots").hidden = true;
  hotspotProfiles = [];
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
  profileQueue = [];
  profileSeen = new Set();
  processingProfileQueue = false;
  profileQueueGeneration++;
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
  const previous = currentRun;
  const stageOrder = { build: 0, jvm: 1, payload: 2, gc: 3, jfr: 4, browser: 5,
    "browser-profile": 6, complete: 7 };
  if (previous?.runId === run.runId) {
    if (previous.status !== "running" && run.status !== previous.status) return;
    if (previous.status === "running" && run.status === "running"
        && (stageOrder[run.stage] ?? -1) < (stageOrder[previous.stage] ?? -1)) return;
    if (previous.stage === "browser-profile" && run.stage === "browser-profile"
        && (run.browserProfileReceived || 0) < (previous.browserProfileReceived || 0)) return;
  }
  currentRun = run;
  updateControls();
  const stage = stageLabels.get(run.stage) || run.stage;
  const messages = {
    running: run.stage === "browser-profile"
      ? "GWT CPU profiles received " + (run.browserProfileReceived || 0) + " / "
        + (run.browserProfileExpected || 0) + (run.browserProfileWorkload ? " · " + run.browserProfileWorkload : "")
      : stage + " in progress…",
    complete: "Run complete.",
    partial: run.stage === "complete" ? "Partial report. Some profiles could not be collected."
      : "Partial report. " + stage + " stopped.",
    failed: "Run stopped at " + stage + ".",
  };
  status(messages[run.status], run.status);
  showMessage("run-error", [run.error || ((run.stage === "browser" || run.stage === "browser-profile") && browserIssue),
    run.exitCode > 0 ? "Process exit code " + run.exitCode + "." : ""]
    .filter(Boolean).join(" "));
  updateStages(run);
  byId("process-output").hidden = !run.outputTail;
  const log = byId("output-tail");
  if (log.textContent !== run.outputTail) log.textContent = run.outputTail;

  if (run.status === "running") {
    if (browserFrame && browserFrameStage !== run.stage
        && (run.stage === "browser" || run.stage === "browser-profile")) removeBrowserFrame();
    if (run.mode !== "JVM" && !browserFrame && !loadingFrame
        && (run.stage === "browser" || run.stage === "browser-profile")) {
      prepareBrowserFrame(run, run.stage);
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
  const stages = [...(run.mode === "GWT" ? [] : jvmStages),
    ...(run.mode === "JVM" ? [] : ["browser", "browser-profile"])];
  const active = stages.indexOf(run.stage);
  const items = stages.map((step, index) => {
    const complete = run.status === "complete" || run.stage === "complete" || index < active;
    const isActive = index === active;
    let state = "Pending";
    const profileError = step === "browser-profile" && run.stage === "complete" && run.browserProfileError;
    if (profileError && !run.browserProfileReceived) state = "Unavailable";
    else if (profileError || (step === "browser-profile" && run.browserProfileFailures?.length)) state = "Partial";
    else if (complete) state = "Done";
    else if (isActive) state = run.status === "running" ? "In progress" : "Stopped";
    const item = makeElement("li", stageLabels.get(step) + " · " + state);
    if (state === "Done") item.dataset.state = "done";
    if (state === "Partial" || state === "Unavailable") item.dataset.state = "failed";
    if (isActive) item.setAttribute("aria-current", "step");
    return item;
  });
  list.replaceChildren(...items);
  list.hidden = false;
}

async function prepareBrowserFrame(run, stage) {
  loadingFrame = true;
  try {
    const profile = stage === "browser-profile";
    if (profile && !run.browserProfilePermutation) {
      browserIssue = run.browserProfileError || "GWT profile assets are unavailable in this build.";
      showMessage("run-error", browserIssue);
      return;
    }
    const page = profile
      ? "/gwt-profile/" + run.runId + "/" + run.browserProfilePermutation + "/"
      : "/gwt/";
    await request(page);
    if (!isBrowserRunStage(run.runId, stage)) return;
    const query = new URLSearchParams({
      runId: run.runId, sizes: run.sizes.join(","), warmups: run.warmups, iterations: run.iterations,
    });
    browserIssue = "";
    showMessage("run-error", "");
    browserFrame = document.createElement("iframe");
    browserFrameStage = stage;
    browserFrame.title = profile ? "GWT CPU profile runner" : "GWT benchmark runner";
    browserFrame.src = page + "?" + query;
    byId("browser-frame").append(browserFrame);
  } catch (error) {
    if (isBrowserRunStage(run.runId, stage)) {
      browserIssue = "Could not load the GWT " + (stage === "browser-profile" ? "profile" : "benchmark")
        + ". " + error.message;
      showMessage("run-error", browserIssue);
    }
  } finally {
    loadingFrame = false;
  }
}

function isBrowserRunStage(runId, stage) {
  return currentRun?.runId === runId && currentRun.status === "running"
    && currentRun.stage === stage && currentRun.mode !== "JVM";
}

function inRange(number, maximum) {
  return Number.isFinite(number) && number >= 0 && number <= maximum;
}

function validTiming(duration, through) {
  return inRange(duration, 3600000) && ((duration === 0 && through === null) || inRange(through, 1e12));
}

function validBrowserRows(rows, run) {
  const expectedRows = run.sizes.reduce(
    (count, size) => count + (size === 20000 ? 0 : 7)
      + ((size === 4400 || size === 10000 || size === 20000) ? 2 : 0), 0);
  if (!Array.isArray(rows) || rows.length !== expectedRows) return false;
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

function profileMessage(message, run) {
  if (!message || typeof message !== "object" || Array.isArray(message)
      || message.type !== "benchmark-profile" || message.runId !== run.runId
      || !scenarios.has(message.scenario)
      || !["serialize", "deserialize"].includes(message.operation)
      || !Number.isInteger(message.size) || !run.sizes.includes(message.size)) return undefined;
  const key = rowKey(message.scenario, message.size) + "/" + message.operation;
  if (profileSeen.has(key)) return undefined;
  if (typeof message.error === "string") {
    if (Object.keys(message).length !== 6 || !message.error.trim() || message.error.length > 512) return undefined;
    return { key, body: { scenario: message.scenario, operation: message.operation,
      size: message.size, error: message.error } };
  }
  if (Object.keys(message).length !== 7 || message.permutation !== run.browserProfilePermutation
      || !message.trace || typeof message.trace !== "object" || Array.isArray(message.trace)) return undefined;
  return { key, body: { scenario: message.scenario, operation: message.operation,
    size: message.size, permutation: message.permutation, trace: message.trace } };
}

window.addEventListener("message", event => {
  if (event.origin !== location.origin || !browserFrame || event.source !== browserFrame.contentWindow) return;
  const message = event.data;
  const run = currentRun;
  if (!run || message?.runId !== run.runId) return;
  if (message.type === "benchmark-results") {
    if (uploading || !isBrowserRunStage(run.runId, "browser")
        || Object.keys(message).length !== 3 || !validBrowserRows(message.results, run)) return;
    saveBrowserReport(run, message.results);
    return;
  }
  if (!isBrowserRunStage(run.runId, "browser-profile")) return;
  const accepted = profileMessage(message, run);
  if (!accepted) return;
  profileSeen.add(accepted.key);
  profileQueue.push({ ...accepted, runId: run.runId });
  processProfileQueue();
});

async function saveBrowserReport(run, results) {
  uploading = true;
  try {
    const response = await request(runUrl(run.runId) + "/browser-report", jsonOptions({
      results,
      userAgent: navigator.userAgent.slice(0, 512),
    }));
    const result = await response.json();
    if (currentRun?.runId === run.runId && result.runId === run.runId) applySnapshot(result);
  } catch (error) {
    if (isBrowserRunStage(run.runId, "browser")) {
      browserIssue = "Could not save the GWT report. " + error.message;
      showMessage("run-error", browserIssue);
    }
  } finally {
    uploading = false;
  }
}

async function processProfileQueue() {
  if (processingProfileQueue) return;
  processingProfileQueue = true;
  const generation = profileQueueGeneration;
  while (generation === profileQueueGeneration && profileQueue.length) {
    const item = profileQueue.shift();
    if (currentRun?.runId !== item.runId || currentRun.stage !== "browser-profile") continue;
    try {
      const response = await request(runUrl(item.runId) + "/browser-profile", jsonOptions(item.body));
      const result = await response.json();
      if (currentRun?.runId === item.runId && result.runId === item.runId) applySnapshot(result);
    } catch (error) {
      const fallback = { scenario: item.body.scenario, operation: item.body.operation,
        size: item.body.size, error: ("Could not upload Chrome profile: " + error.message).slice(0, 500) };
      try {
        const response = await request(runUrl(item.runId) + "/browser-profile", jsonOptions(fallback));
        const result = await response.json();
        if (currentRun?.runId === item.runId && result.runId === item.runId) applySnapshot(result);
      } catch (fallbackError) {
        browserIssue = "Could not save a GWT profile. " + fallbackError.message;
        showMessage("run-error", browserIssue);
      }
    }
  }
  if (generation === profileQueueGeneration) processingProfileQueue = false;
}

function artifactLabel(name) {
  if (artifactLabels.has(name)) return artifactLabels.get(name);
  if (/^jvm-profile-(1000|4400|10000|20000)-(numeric|text-enum|string-edge|temporal|containers|nested|mixed|issue-67-dataset|issue-67-jsonparser-tree-parse)-(serialize|deserialize)\.jfr$/.test(name)) {
    return "JVM raw profile · " + name.slice("jvm-profile-".length).replaceAll("-", " ");
  }
  if (/^gwt-profile-(1000|4400|10000|20000)-(numeric|text-enum|string-edge|temporal|containers|nested|mixed|issue-67-dataset|issue-67-jsonparser-tree-parse)-(serialize|deserialize)\.json$/.test(name)) {
    return "GWT raw trace · " + name.slice("gwt-profile-".length, -".json".length).replaceAll("-", " ");
  }
  if (/^gwt-profile-[0-9A-F]{32}\.symbolMap$/.test(name)) return "GWT diagnostic symbol map";
  return undefined;
}

function presentArtifacts(run) {
  const names = run.artifacts.filter(name => artifactLabel(name));
  const links = names.map(name => {
    const link = makeElement("a", artifactLabel(name));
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
    if ((name === "jvm-hotspots.json" || name === "browser-hotspots.json") && !Array.isArray(data)) {
      throw new Error("Expected source-attributed hotspot rows.");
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

function populateFilter(selectId, values, formatter = value => value) {
  const select = byId(selectId);
  const selected = select.value;
  select.replaceChildren(new Option("All", ""), ...values.map(value => new Option(formatter(value), String(value))));
  if ([...select.options].some(option => option.value === selected)) select.value = selected;
}

function renderHotspotProfile(profile) {
  const card = makeElement("details");
  card.className = "hotspot-profile";
  const summary = HotspotView.profileSummary(profile);
  const title = [profile.runtime, scenarios.get(profile.scenario) || profile.scenario,
    profile.operation === "serialize" ? "Serialize" : "Deserialize", format(profile.size, integers)].join(" · ");
  const heading = makeElement("summary");
  heading.append(makeElement("span", title));
  const overview = makeElement("span", summary.methodCount + " methods · " + summary.sampleCount
    + " samples · " + format(summary.libraryPercent) + "% mapped");
  overview.className = "hotspot-profile-overview";
  heading.append(overview);
  card.append(heading);

  const sampleCount = summary.sampleCount;
  const content = makeElement("div");
  content.className = "hotspot-profile-content";
  content.append(makeElement("p", "Library-attributed: " + summary.librarySampleCount + " / " + sampleCount
    + " samples (" + format(summary.libraryPercent) + "%). Unmapped or external: "
    + summary.unmappedSampleCount + " / " + sampleCount + " samples. This coverage measures how much of the sampled work maps to library methods."));
  content.lastElementChild.className = "hotspot-detail";
  if (summary.exploratory) {
    const note = makeElement("p", "Exploratory only: fewer than 100 samples were collected.");
    note.className = "hotspot-exploratory";
    content.append(note);
  }
  const methods = HotspotView.methodRows(profile);
  if (methods.length) {
    content.append(makeElement("p", "Self samples ended in that method. Inclusive samples passed through it and overlap between methods. Both percentages use all samples."));
    content.lastElementChild.className = "hotspot-detail";
    const list = makeElement("ol");
    list.className = "hotspot-method-list";
    for (const method of methods) {
      const row = makeElement("li");
      row.className = "hotspot-method";
      const methodName = (method.className || "") + "." + (method.methodName || "");
      row.append(makeElement("h5", methodName));
      const source = (method.sourcePath || "Source line unavailable")
        + (Number.isInteger(method.sourceLine) ? ":" + method.sourceLine : "");
      row.append(makeElement("p", method.sourceLabel + ": " + source));
      row.lastElementChild.className = "hotspot-method-source";
      const counts = makeElement("div");
      counts.className = "hotspot-method-counts";
      counts.append(makeElement("span", "Self " + method.selfSamples + " / " + sampleCount
        + " (" + format(method.selfPercent) + "%)"));
      counts.append(makeElement("span", "Inclusive " + method.inclusiveSamples + " / " + sampleCount
        + " (" + format(method.inclusivePercent) + "%)"));
      row.append(counts);
      if (Array.isArray(method.exampleStack) && method.exampleStack.length) {
        const path = makeElement("details");
        path.className = "hotspot-call-path";
        path.append(makeElement("summary", "Example call path"));
        const frames = makeElement("ol");
        method.exampleStack.forEach(frame => frames.append(makeElement("li", frame)));
        path.append(frames);
        row.append(path);
      }
      if (method.methodDescriptor) {
        const signature = makeElement("details");
        signature.className = "hotspot-signature";
        signature.append(makeElement("summary", "Method signature"), makeElement("code", method.methodDescriptor));
        row.append(signature);
      }
      list.append(row);
    }
    content.append(list);
  } else {
    content.append(makeElement("p", "No Domino Jackson method was attributed in this profile. Check the unmapped share and raw trace."));
  }

  if (profile.runtime === "JVM") {
    const allocations = Array.isArray(profile.allocations) ? profile.allocations : [];
    content.append(makeElement("h5", "Sampled allocation sites"));
    if (profile.allocationAvailable && allocations.length) {
      content.append(makeElement("p", "Weighted sampled estimates, not exact allocation totals."));
      content.lastElementChild.className = "hotspot-detail";
      const list = makeElement("ul");
      allocations.forEach(allocation => {
        const site = (allocation.className || "") + "." + (allocation.methodName || "")
          + (allocation.methodDescriptor || "")
          + (allocation.sourcePath ? " · " + allocation.sourcePath : "")
          + (Number.isInteger(allocation.sourceLine) ? ":" + allocation.sourceLine : "");
        list.append(makeElement("li", (allocation.allocatedType || "Object") + " at " + site
          + " — estimated " + format(allocation.estimatedBytes, integers) + " bytes from "
          + format(allocation.sampleCount, integers) + " samples"));
      });
      content.append(list);
    } else {
      content.append(makeElement("p", "Allocation sampling was unavailable for this JVM profile."));
      content.lastElementChild.className = "hotspot-detail";
    }
  } else {
    content.append(makeElement("p", "GWT allocation profiling is unavailable; this profile reports CPU samples only."));
    content.lastElementChild.className = "hotspot-detail";
  }
  card.append(content);
  return card;
}

function renderHotspots(run, profiles, profileErrors) {
  hotspotProfiles = profiles;
  const section = byId("hotspot-results");
  section.hidden = false;
  const statuses = [];
  const jvmExpected = run.sizes.length * (scenarios.size - 2) * 2;
  const jvmProfiles = profiles.filter(profile => profile.runtime === "JVM").length;
  if (run.mode !== "GWT") {
    statuses.push("JVM profiles: " + jvmProfiles + " / " + jvmExpected + " summarized.");
    if (run.jvmProfileError) statuses.push(run.jvmProfileError);
    if (run.jvmProfileFailures?.length) statuses.push("Failed JVM workloads: " + run.jvmProfileFailures.join(", ") + ".");
  }
  if (run.mode !== "JVM") {
    const expected = run.browserProfileExpected ?? jvmExpected;
    statuses.push("GWT profiles: " + (run.browserProfileReceived || 0) + " / " + expected + " workloads received.");
    if (run.browserProfileError) statuses.push("GWT profiling unavailable or incomplete: " + run.browserProfileError + ".");
    if (run.browserProfileFailures?.length) statuses.push("Failed GWT workloads: " + run.browserProfileFailures.join(", ") + ".");
    if (profileErrors.length) statuses.push("Capture or upload messages: " + profileErrors.join("; "));
  }
  if (!profiles.length) statuses.push("No source-attributed hotspot summaries were saved.");
  byId("hotspot-status").textContent = statuses.join(" ");

  const allSamples = profiles.reduce((sum, profile) => sum + (Number.isFinite(profile.sampleCount) ? profile.sampleCount : 0), 0);
  const allLibrary = profiles.reduce((sum, profile) => sum + (Number.isFinite(profile.librarySampleCount) ? profile.librarySampleCount : 0), 0);
  const allUnmapped = profiles.reduce((sum, profile) => sum + (Number.isFinite(profile.unmappedSampleCount)
    ? profile.unmappedSampleCount : Math.max(0, (profile.sampleCount || 0) - (profile.librarySampleCount || 0))), 0);
  byId("hotspot-coverage").textContent = profiles.length
    ? "Combined coverage: " + allLibrary + " of " + allSamples + " samples map to library methods; "
      + allUnmapped + " are unmapped or outside the library. Inclusive method counts overlap."
    : "Profiles can be unavailable when Chrome does not support sampling or the diagnostic build is missing.";

  populateFilter("hotspot-scenario", [...new Set(profiles.map(profile => profile.scenario))],
    value => scenarios.get(value) || value);
  populateFilter("hotspot-size", [...new Set(profiles.map(profile => profile.size))].sort((a, b) => a - b),
    value => format(value, integers));
  renderHotspotSelection();
}

function renderHotspotSelection() {
  const filtered = HotspotView.filterProfiles(hotspotProfiles, {
    runtime: byId("hotspot-runtime").value,
    operation: byId("hotspot-operation").value,
    scenario: byId("hotspot-scenario").value,
    size: byId("hotspot-size").value,
  });
  byId("no-hotspots").hidden = filtered.length > 0;
  byId("hotspot-tables").replaceChildren(...filtered.map(renderHotspotProfile));
}

for (const id of ["hotspot-runtime", "hotspot-operation", "hotspot-scenario", "hotspot-size"]) {
  byId(id).addEventListener("change", renderHotspotSelection);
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
  if (gwt.length) evidence.push("Use the source-attributed CPU profiles below to investigate browser hot spots.");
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
  const profiles = [
    ...(data.get("jvm-hotspots.json") || []),
    ...(data.get("browser-hotspots.json") || []),
  ];
  const profileErrors = await readBrowserProfileErrors(run);
  if (currentRun !== run) return;
  renderHotspots(run, profiles, profileErrors);
}

async function readBrowserProfileErrors(run) {
  const failures = Array.isArray(run.browserProfileFailures) ? run.browserProfileFailures : [];
  const errors = await Promise.all(failures.map(async key => {
    const [size, scenario, operation] = key.split(":");
    if (!run.sizes.includes(Number(size)) || !scenarios.has(scenario)
        || !["serialize", "deserialize"].includes(operation)) return key;
    const name = "gwt-profile-" + size + "-" + scenario + "-" + operation + ".json";
    try {
      const response = await request(artifactUrl(run.runId, name));
      const data = await response.json();
      return key + (typeof data.error === "string" ? ": " + data.error : "");
    } catch (_) {
      return key;
    }
  }));
  return errors;
}
