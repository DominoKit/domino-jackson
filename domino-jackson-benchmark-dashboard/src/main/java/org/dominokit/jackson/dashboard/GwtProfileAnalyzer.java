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

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Expands a Chrome sampled-stack trie and resolves frames through one GWT permutation map. */
final class GwtProfileAnalyzer {
  private static final int MAX_SAMPLES = 3000;
  private static final int MAX_FRAMES = 10000;
  private static final int MAX_STACKS = 20000;
  private static final int MAX_STACK_DEPTH = 512;
  private static final String LIBRARY_PREFIX = "org.dominokit.jackson.";

  private GwtProfileAnalyzer() {}

  static Map<String, Object> analyze(Map<String, Object> envelope, Path symbolMap)
      throws IOException {
    Map<String, Object> trace = object(envelope.get("trace"), "trace");
    List<?> resources = array(trace.get("resources"), "resources");
    List<?> frameValues = boundedArray(trace.get("frames"), "frames", MAX_FRAMES);
    List<?> stackValues = boundedArray(trace.get("stacks"), "stacks", MAX_STACKS);
    List<?> sampleValues = boundedArray(trace.get("samples"), "samples", MAX_SAMPLES);
    validateResources(resources);
    Map<String, List<Symbol>> symbolsByName = readSymbolMap(symbolMap);

    List<Frame> frames = new ArrayList<>(frameValues.size());
    int unknownFrameCount = 0;
    int ambiguousFrameCount = 0;
    for (Object value : frameValues) {
      Map<String, Object> item = object(value, "frame");
      String name = string(item.get("name"), "frame.name");
      if (name.length() > 512) {
        throw invalid("frame.name is too long");
      }
      Integer resourceId = optionalInteger(item.get("resourceId"), "frame.resourceId");
      if (resourceId != null && (resourceId < 0 || resourceId >= resources.size())) {
        throw invalid("frame.resourceId is outside resources");
      }
      List<Symbol> candidates = symbolsByName.getOrDefault(name, List.of());
      Symbol symbol = candidates.size() == 1 ? candidates.get(0) : null;
      if (candidates.isEmpty()) {
        unknownFrameCount++;
      } else if (candidates.size() > 1) {
        ambiguousFrameCount++;
      }
      frames.add(new Frame(name, symbol));
    }

    List<StackNode> stacks = new ArrayList<>(stackValues.size());
    for (Object value : stackValues) {
      Map<String, Object> item = object(value, "stack");
      int frameId = integer(item.get("frameId"), "stack.frameId");
      Integer parentId = optionalInteger(item.get("parentId"), "stack.parentId");
      if (frameId < 0 || frameId >= frames.size()) {
        throw invalid("stack.frameId is outside frames");
      }
      if (parentId != null && (parentId < 0 || parentId >= stackValues.size())) {
        throw invalid("stack.parentId is outside stacks");
      }
      stacks.add(new StackNode(frameId, parentId));
    }
    validateAcyclic(stacks);

    Map<MethodKey, MutableMethod> methods = new HashMap<>();
    int librarySamples = 0;
    int unmappedSamples = 0;
    for (Object sampleValue : sampleValues) {
      Map<String, Object> sample = object(sampleValue, "sample");
      Integer stackId = optionalInteger(sample.get("stackId"), "sample.stackId");
      if (stackId == null) {
        unmappedSamples++;
        continue;
      }
      if (stackId < 0 || stackId >= stacks.size()) {
        throw invalid("sample.stackId is outside stacks");
      }
      List<Symbol> path = stackPath(stackId, stacks, frames);
      Set<MethodKey> inPath = new LinkedHashSet<>();
      for (Symbol symbol : path) {
        if (symbol != null) {
          inPath.add(symbol.key);
        }
      }
      if (inPath.isEmpty()) {
        unmappedSamples++;
      } else {
        librarySamples++;
        for (MethodKey key : inPath) {
          methods.computeIfAbsent(key, ignored -> new MutableMethod(key)).inclusiveSamples++;
        }
        Symbol leaf = path.isEmpty() ? null : path.get(0);
        if (leaf != null) {
          MutableMethod method =
              methods.computeIfAbsent(leaf.key, ignored -> new MutableMethod(leaf.key));
          method.selfSamples++;
        }
        for (MethodKey key : inPath) {
          MutableMethod method = methods.get(key);
          if (method.exampleStack.isEmpty()) {
            for (Symbol symbol : path) {
              if (symbol != null) {
                method.exampleStack.add(symbol.key.className + "." + symbol.key.methodName);
              }
            }
          }
        }
      }
    }

    List<Map<String, Object>> rows = new ArrayList<>();
    methods.values().stream()
        .sorted(
            Comparator.comparingInt((MutableMethod method) -> method.selfSamples)
                .reversed()
                .thenComparing(method -> method.key.className)
                .thenComparing(method -> method.key.methodName)
                .thenComparingInt(
                    method -> method.key.sourceLine == null ? -1 : method.key.sourceLine))
        .forEach(method -> rows.add(method.toMap()));

    Map<String, Object> result = new LinkedHashMap<>();
    result.put("runtime", "GWT");
    result.put("operation", string(envelope.get("operation"), "operation"));
    result.put("scenario", string(envelope.get("scenario"), "scenario"));
    result.put("size", integer(envelope.get("size"), "size"));
    result.put("permutation", string(envelope.get("permutation"), "permutation"));
    result.put("sampleCount", sampleValues.size());
    result.put("librarySampleCount", librarySamples);
    result.put("unmappedSampleCount", unmappedSamples);
    result.put("unknownFrameCount", unknownFrameCount);
    result.put("ambiguousFrameCount", ambiguousFrameCount);
    result.put("allocationAvailable", false);
    result.put("allocationSampleCount", 0);
    result.put("allocations", List.of());
    result.put("methods", rows);
    return result;
  }

  private static List<Symbol> stackPath(int start, List<StackNode> stacks, List<Frame> frames) {
    List<Symbol> path = new ArrayList<>();
    Integer cursor = start;
    int depth = 0;
    while (cursor != null) {
      if (++depth > MAX_STACK_DEPTH) {
        throw invalid("stack depth exceeds limit");
      }
      StackNode node = stacks.get(cursor);
      path.add(frames.get(node.frameId).symbol);
      cursor = node.parentId;
    }
    return path;
  }

  private static void validateAcyclic(List<StackNode> stacks) {
    byte[] state = new byte[stacks.size()];
    for (int i = 0; i < stacks.size(); i++) {
      int cursor = i;
      List<Integer> chain = new ArrayList<>();
      while (cursor >= 0 && state[cursor] == 0) {
        state[cursor] = 1;
        chain.add(cursor);
        Integer parent = stacks.get(cursor).parentId;
        cursor = parent == null ? -1 : parent;
      }
      if (cursor >= 0 && state[cursor] == 1) {
        throw invalid("stack parent references contain a cycle");
      }
      for (int node : chain) {
        state[node] = 2;
      }
    }
  }

  private static Map<String, List<Symbol>> readSymbolMap(Path path) throws IOException {
    if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) {
      throw invalid("staged GWT symbol map is unavailable");
    }
    Map<String, Map<MethodKey, Symbol>> unique = new HashMap<>();
    for (String line : Files.readAllLines(path, StandardCharsets.UTF_8)) {
      if (line.isEmpty() || line.charAt(0) == '#') {
        continue;
      }
      String[] columns = line.split(",", -1);
      if (columns.length < 7 || !columns[2].startsWith(LIBRARY_PREFIX)) {
        continue;
      }
      try {
        String jsName = columns[0];
        String className = columns[2];
        String methodName = columns[3];
        String sourcePath = columns[4];
        Integer sourceLine = columns[5].isEmpty() ? null : Integer.valueOf(columns[5]);
        String descriptor = descriptor(columns[1]);
        MethodKey key = new MethodKey(className, methodName, descriptor, sourcePath, sourceLine);
        unique.computeIfAbsent(jsName, ignored -> new LinkedHashMap<>()).put(key, new Symbol(key));
      } catch (NumberFormatException ignored) {
        // Ignore malformed rows from a damaged map; other valid symbols remain useful.
      }
    }
    Map<String, List<Symbol>> symbols = new HashMap<>();
    unique.forEach((name, entries) -> symbols.put(name, List.copyOf(entries.values())));
    return symbols;
  }

  private static String descriptor(String jsniIdent) {
    int separator = jsniIdent.indexOf("::");
    if (separator < 0) {
      return "";
    }
    int args = jsniIdent.indexOf('(', separator + 2);
    return args < 0 ? "" : jsniIdent.substring(args);
  }

  private static void validateResources(List<?> resources) {
    if (resources.size() > 256) {
      throw invalid("resources exceeds limit");
    }
    for (Object value : resources) {
      String resource = string(value, "resource");
      if (resource.length() > 4096) {
        throw invalid("resource URL is too long");
      }
    }
  }

  private static List<?> boundedArray(Object value, String name, int max) {
    List<?> list = array(value, name);
    if (list.size() > max) {
      throw invalid(name + " exceeds limit");
    }
    return list;
  }

  private static List<?> array(Object value, String field) {
    if (value instanceof List<?>) {
      return (List<?>) value;
    }
    throw invalid(field + " must be an array");
  }

  @SuppressWarnings("unchecked")
  private static Map<String, Object> object(Object value, String field) {
    if (value instanceof Map<?, ?>) {
      return (Map<String, Object>) value;
    }
    throw invalid(field + " must be an object");
  }

  private static String string(Object value, String field) {
    if (value instanceof String) {
      return (String) value;
    }
    throw invalid(field + " must be a string");
  }

  private static int integer(Object value, String field) {
    Integer integer = optionalInteger(value, field);
    if (integer == null) {
      throw invalid(field + " must be an integer");
    }
    return integer;
  }

  private static Integer optionalInteger(Object value, String field) {
    if (value == null) {
      return null;
    }
    if (value instanceof Integer) {
      return (Integer) value;
    }
    if (value instanceof Long) {
      long number = (Long) value;
      if (number >= Integer.MIN_VALUE && number <= Integer.MAX_VALUE) {
        return (int) number;
      }
    }
    throw invalid(field + " must be an integer");
  }

  private static IllegalArgumentException invalid(String message) {
    return new IllegalArgumentException("Invalid GWT profile: " + message);
  }

  private static final class Frame {
    private final String name;
    private final Symbol symbol;

    private Frame(String name, Symbol symbol) {
      this.name = name;
      this.symbol = symbol;
    }
  }

  private static final class StackNode {
    private final int frameId;
    private final Integer parentId;

    private StackNode(int frameId, Integer parentId) {
      this.frameId = frameId;
      this.parentId = parentId;
    }
  }

  private static final class Symbol {
    private final MethodKey key;

    private Symbol(MethodKey key) {
      this.key = key;
    }
  }

  private static final class MethodKey {
    private final String className;
    private final String methodName;
    private final String methodDescriptor;
    private final String sourcePath;
    private final Integer sourceLine;

    private MethodKey(
        String className,
        String methodName,
        String methodDescriptor,
        String sourcePath,
        Integer sourceLine) {
      this.className = className;
      this.methodName = methodName;
      this.methodDescriptor = methodDescriptor;
      this.sourcePath = sourcePath;
      this.sourceLine = sourceLine;
    }

    @Override
    public boolean equals(Object other) {
      if (!(other instanceof MethodKey)) return false;
      MethodKey that = (MethodKey) other;
      return className.equals(that.className)
          && methodName.equals(that.methodName)
          && methodDescriptor.equals(that.methodDescriptor)
          && sourcePath.equals(that.sourcePath)
          && java.util.Objects.equals(sourceLine, that.sourceLine);
    }

    @Override
    public int hashCode() {
      return java.util.Objects.hash(
          className, methodName, methodDescriptor, sourcePath, sourceLine);
    }
  }

  private static final class MutableMethod {
    private final MethodKey key;
    private final List<String> exampleStack = new ArrayList<>();
    private int selfSamples;
    private int inclusiveSamples;

    private MutableMethod(MethodKey key) {
      this.key = key;
    }

    private Map<String, Object> toMap() {
      Map<String, Object> row = new LinkedHashMap<>();
      row.put("className", key.className);
      row.put("methodName", key.methodName);
      row.put("methodDescriptor", key.methodDescriptor);
      row.put("sourcePath", key.sourcePath);
      row.put("sourceLine", key.sourceLine);
      row.put("sourceLineType", "declaration");
      row.put("selfSamples", selfSamples);
      row.put("inclusiveSamples", inclusiveSamples);
      row.put("exampleStack", List.copyOf(exampleStack));
      return row;
    }
  }
}
