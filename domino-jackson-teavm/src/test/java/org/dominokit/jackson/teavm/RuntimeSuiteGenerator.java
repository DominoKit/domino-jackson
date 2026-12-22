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
package org.dominokit.jackson.teavm;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import javax.tools.ToolProvider;
import org.dominokit.jackson.client.GwtJacksonAptSuite;
import org.dominokit.jackson.server.JacksonAptSuite;
import org.dominokit.jackson.server.JacksonContextProviderTest;
import org.dominokit.jackson.server.deser.map.key.DefaultDateKeyParserTest;
import org.junit.runner.Description;
import org.junit.runner.Request;

/** Host-side discovery. Each generated browser test calls exactly one original test method. */
public final class RuntimeSuiteGenerator {
  private static final String PACKAGE = "org.dominokit.jackson.teavm.runtime";
  private static final String SMOKE_SUFFIX = ".ser.BooleanJsonSerializerTest#testSerializeValue";

  public static void main(String[] args) throws IOException {
    Path build = Path.of(args[0]);
    Path sources = build.resolve("generated-test-sources/teavm-runtime");
    Files.createDirectories(sources);
    Map<String, String> cases = new TreeMap<>();
    collectSuite(JacksonAptSuite.class, "Server", 482, cases);
    collectSuite(GwtJacksonAptSuite.class, "Gwt", 491, cases);
    collectSuite(JacksonContextProviderTest.class, "Standalone", 2, cases);
    collectSuite(DefaultDateKeyParserTest.class, "Standalone", 1, cases);

    Map<String, StringBuilder> groups = new TreeMap<>();
    List<String> inventory = new ArrayList<>();
    cases.forEach(
        (id, suite) -> {
          String group = id.endsWith(SMOKE_SUFFIX) ? "Smoke" : suite;
          String wrapper = "Runtime" + group + "Test";
          String[] parts = id.split("#");
          String method =
              id.substring("org.dominokit.jackson.".length()).replace('.', '_').replace('#', '_');
          String body =
              String.format(
                  "  @org.junit.Test public void %s() throws Throwable {%n"
                      + "    org.dominokit.jackson.teavm.TeaVMJackson.install();%n"
                      // TeaVM uses Java number formatting, including the GWT suite's float limits.
                      + ("Gwt".equals(suite)
                          ? "    System.setProperty(\"superdevmode\", \"on\");%n"
                          : "")
                      + "    new %s().%s();%n  }%n",
                  method,
                  parts[0],
                  parts[1]);
          groups.computeIfAbsent(wrapper, ignored -> new StringBuilder()).append(body);
          inventory.add(id + "\t" + PACKAGE + "." + wrapper + "#" + method);
        });
    Files.write(build.resolve("teavm-runtime-inventory.tsv"), inventory);

    List<String> compilerArgs =
        new ArrayList<>(List.of("--release", "11", "-proc:none", "-d", args[1]));
    for (Map.Entry<String, StringBuilder> group : groups.entrySet()) {
      String name = group.getKey();
      Path file = sources.resolve(name + ".java");
      Files.writeString(
          file,
          "package "
              + PACKAGE
              + ";\n"
              + "@org.teavm.junit.SkipJVM\n@org.junit.runner.RunWith(org.teavm.junit.TeaVMTestRunner.class)\n"
              + "public class "
              + name
              + " {\n"
              + group.getValue()
              + "}\n");
      compilerArgs.add(file.toString());
    }
    if (ToolProvider.getSystemJavaCompiler()
            .run(null, null, null, compilerArgs.toArray(new String[0]))
        != 0) {
      throw new IllegalStateException("Could not compile TeaVM runtime suite wrappers");
    }
  }

  private static void collectSuite(
      Class<?> testClass, String suite, int expected, Map<String, String> cases) {
    Description root = Request.aClass(testClass).getRunner().getDescription();
    int before = cases.size();
    collect(root, suite, cases);
    int count = cases.size() - before;
    if (count != expected) {
      throw new IllegalStateException(root + " has " + count + " cases, expected " + expected);
    }
    System.out.println(root + ": " + count + " TeaVM runtime cases");
  }

  private static void collect(Description node, String suite, Map<String, String> cases) {
    if (!node.isTest()) {
      for (Description child : node.getChildren()) {
        collect(child, suite, cases);
      }
      return;
    }
    String id = node.getClassName() + "#" + node.getMethodName();
    if (cases.put(id, suite) != null) {
      throw new IllegalStateException("Duplicate runtime test: " + id);
    }
  }

  private RuntimeSuiteGenerator() {}
}
