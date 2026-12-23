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
package org.dominokit.jackson.processor;

import static org.junit.Assert.assertTrue;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.eclipse.jdt.core.compiler.batch.BatchCompiler;
import org.junit.Test;

public class RecordCanonicalConstructorEcjTest {

  @Test
  public void findsCanonicalConstructorWhenEcjReordersRecordFields() throws Exception {
    Path root = Files.createTempDirectory("domino-record-ecj");
    Path sourceDirectory = Files.createDirectories(root.resolve("src/repro"));
    Path generatedDirectory = Files.createDirectories(root.resolve("generated"));
    Path classesDirectory = Files.createDirectories(root.resolve("classes"));
    Path sourceFile = sourceDirectory.resolve("Reordered.java");

    Files.write(
        sourceFile,
        ("package repro;\n"
                + "import org.dominokit.jackson.annotation.JSONMapper;\n"
                + "@JSONMapper public record Reordered(String name, int count) {\n"
                + "  public Reordered(int count) { this(\"default\", count); }\n"
                + "}\n")
            .getBytes(StandardCharsets.UTF_8));

    String testClassPath =
        System.getProperty("surefire.test.class.path", System.getProperty("java.class.path"));
    StringWriter compilerOutput = new StringWriter();
    boolean compiled =
        BatchCompiler.compile(
            new String[] {
              "-17",
              "-classpath",
              testClassPath,
              "-processorpath",
              testClassPath,
              "-processor",
              ObjectMapperProcessor.class.getName(),
              "-d",
              classesDirectory.toString(),
              "-s",
              generatedDirectory.toString(),
              sourceFile.toString()
            },
            new PrintWriter(compilerOutput),
            new PrintWriter(compilerOutput),
            null);

    assertTrue("ECJ failed to compile the record:\n" + compilerOutput, compiled);
    assertTrue(
        "ECJ did not generate a deserializer:\n" + compilerOutput,
        Files.exists(generatedDirectory.resolve("repro/ReorderedBeanJsonDeserializerImpl.java")));
  }
}
