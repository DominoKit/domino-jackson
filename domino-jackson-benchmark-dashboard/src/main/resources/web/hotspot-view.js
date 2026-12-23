"use strict";

(function (root, factory) {
  const api = factory();
  if (typeof module === "object" && module.exports) module.exports = api;
  if (root) root.HotspotView = api;
})(typeof window === "undefined" ? globalThis : window, function () {
  function methodRows(profile) {
    if (!profile || !Array.isArray(profile.methods)) return [];
    const sampleCount = Number.isFinite(profile.sampleCount) && profile.sampleCount > 0
      ? profile.sampleCount : 0;
    const runtime = profile.runtime;
    return profile.methods.map(method => {
      const selfSamples = Number.isFinite(method.selfSamples) ? method.selfSamples : 0;
      const inclusiveSamples = Number.isFinite(method.inclusiveSamples) ? method.inclusiveSamples : 0;
      return {
        ...method,
        sampleCount,
        selfPercent: sampleCount ? selfSamples * 100 / sampleCount : 0,
        inclusivePercent: sampleCount ? inclusiveSamples * 100 / sampleCount : 0,
        exploratory: sampleCount < 100,
        sourceLabel: runtime === "GWT" ? "Java declaration line" : "Sampled source line",
      };
    }).sort((left, right) => right.selfSamples - left.selfSamples
      || right.inclusiveSamples - left.inclusiveSamples
      || String(left.className).localeCompare(String(right.className))
      || String(left.methodName).localeCompare(String(right.methodName)));
  }

  function filterProfiles(profiles, filters = {}) {
    if (!Array.isArray(profiles)) return [];
    return profiles.filter(profile =>
      (!filters.runtime || profile.runtime === filters.runtime)
      && (!filters.operation || profile.operation === filters.operation)
      && (!filters.scenario || profile.scenario === filters.scenario)
      && (filters.size === undefined || filters.size === "" || String(profile.size) === String(filters.size)));
  }

  function profileSummary(profile) {
    const sampleCount = Number.isFinite(profile?.sampleCount) && profile.sampleCount > 0
      ? profile.sampleCount : 0;
    const librarySampleCount = Number.isFinite(profile?.librarySampleCount)
      ? profile.librarySampleCount : 0;
    const unmappedSampleCount = Number.isFinite(profile?.unmappedSampleCount)
      ? profile.unmappedSampleCount : Math.max(0, sampleCount - librarySampleCount);
    return {
      sampleCount,
      librarySampleCount,
      unmappedSampleCount,
      libraryPercent: sampleCount ? librarySampleCount * 100 / sampleCount : 0,
      methodCount: Array.isArray(profile?.methods) ? profile.methods.length : 0,
      exploratory: sampleCount < 100,
    };
  }

  return { methodRows, filterProfiles, profileSummary };
});
