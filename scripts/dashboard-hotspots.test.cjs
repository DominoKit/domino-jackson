const test = require("node:test");
const assert = require("node:assert/strict");
const HotspotView = require("../domino-jackson-benchmark-dashboard/src/main/resources/web/hotspot-view.js");

test("methodRows calculates self and inclusive percentages over all samples", () => {
  const profile = {
    runtime: "GWT", sampleCount: 100, librarySampleCount: 80, unmappedSampleCount: 20,
    methods: [{
      className: "com.example.Reader", methodName: "read", sourcePath: "Reader.java",
      sourceLine: 41, selfSamples: 10, inclusiveSamples: 45,
    }],
  };
  const [row] = HotspotView.methodRows(profile);
  assert.equal(row.selfPercent, 10);
  assert.equal(row.inclusivePercent, 45);
  assert.equal(row.sampleCount, 100);
  assert.equal(row.exploratory, false);
  assert.equal(row.sourceLabel, "Java declaration line");
});

test("methodRows marks low sample profiles exploratory and preserves unmapped denominator", () => {
  const [row] = HotspotView.methodRows({
    runtime: "JVM", sampleCount: 9, librarySampleCount: 3, unmappedSampleCount: 6,
    methods: [{ selfSamples: 2, inclusiveSamples: 3, sourceLine: 17 }],
  });
  assert.equal(row.exploratory, true);
  assert.ok(Math.abs(row.selfPercent - 2 / 9 * 100) < 1e-10);
  assert.ok(Math.abs(row.inclusivePercent - 3 / 9 * 100) < 1e-10);
  assert.equal(row.sourceLabel, "Sampled source line");
});

test("methodRows handles zero samples without division errors", () => {
  const [row] = HotspotView.methodRows({ sampleCount: 0, methods: [] });
  assert.equal(row, undefined);
});

test("filterProfiles filters runtime, operation, scenario, and size", () => {
  const profiles = [
    { runtime: "GWT", operation: "serialize", scenario: "numeric", size: 1000 },
    { runtime: "JVM", operation: "deserialize", scenario: "mixed", size: 10000 },
  ];
  assert.deepEqual(HotspotView.filterProfiles(profiles, {
    runtime: "GWT", operation: "serialize", scenario: "numeric", size: "1000",
  }), [profiles[0]]);
  assert.equal(HotspotView.filterProfiles(profiles, {}).length, 2);
});

test("profileSummary presents coverage and method count for a collapsed workload", () => {
  const summary = HotspotView.profileSummary({
    sampleCount: 103, librarySampleCount: 79, unmappedSampleCount: 24,
    methods: [{}, {}, {}],
  });
  assert.deepEqual(summary, {
    sampleCount: 103,
    librarySampleCount: 79,
    unmappedSampleCount: 24,
    libraryPercent: 79 / 103 * 100,
    methodCount: 3,
    exploratory: false,
  });
});

test("profileSummary handles zero samples without invalid percentages", () => {
  const summary = HotspotView.profileSummary({ sampleCount: 0, methods: [] });
  assert.equal(summary.libraryPercent, 0);
  assert.equal(summary.unmappedSampleCount, 0);
  assert.equal(summary.exploratory, true);
});
