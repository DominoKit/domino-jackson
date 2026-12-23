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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.StandardLocation;
import javax.tools.ToolProvider;
import org.dominokit.jackson.annotation.JSONMapper;
import org.junit.Test;

public class Issue86MapperGenerationTest {

  @Test
  public void generatesAndUsesMappersWhenBaseAndEverySubtypeAreAnnotated() {
    Issue86Object1Dto first = new Issue86Object1Dto();
    first.baseValue = "base-one";
    first.object1Value = "one";

    String firstJson = Issue86ObjectDto_MapperImpl.INSTANCE.write(first);
    Issue86ObjectDto firstResult = Issue86ObjectDto_MapperImpl.INSTANCE.read(firstJson);

    assertTrue(firstResult instanceof Issue86Object1Dto);
    assertEquals("base-one", firstResult.baseValue);
    assertEquals("one", ((Issue86Object1Dto) firstResult).object1Value);

    Issue86Object2Dto second = new Issue86Object2Dto();
    second.baseValue = "base-two";
    second.object2Value = "two";

    String secondJson = Issue86ObjectDto_MapperImpl.INSTANCE.write(second);
    Issue86ObjectDto secondResult = Issue86ObjectDto_MapperImpl.INSTANCE.read(secondJson);

    assertTrue(secondResult instanceof Issue86Object2Dto);
    assertEquals("base-two", secondResult.baseValue);
    assertEquals("two", ((Issue86Object2Dto) secondResult).object2Value);
  }

  @Test
  public void compilingBaseAndAnnotatedSubtypesDoesNotAttemptDuplicateGeneration()
      throws IOException {
    JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
    Path output = Files.createTempDirectory("issue-86-compile");
    DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();

    try (StandardJavaFileManager fileManager =
        compiler.getStandardFileManager(diagnostics, null, null)) {
      fileManager.setLocation(
          StandardLocation.CLASS_OUTPUT, Collections.singleton(output.toFile()));
      fileManager.setLocation(
          StandardLocation.SOURCE_OUTPUT, Collections.singleton(output.toFile()));

      JavaCompiler.CompilationTask task =
          compiler.getTask(
              null,
              fileManager,
              diagnostics,
              null,
              null,
              Arrays.asList(
                  source("Object1Dto", object1DtoSource()),
                  source("Object2Dto", object2DtoSource()),
                  source("ObjectDto", objectDtoSource())));
      task.setProcessors(Collections.singletonList(new ObjectMapperProcessor()));

      assertTrue("The annotated inheritance sample should compile", task.call());
    }

    for (Diagnostic<? extends JavaFileObject> diagnostic : diagnostics.getDiagnostics()) {
      assertTrue(
          "Unexpected duplicate mapper generation: " + diagnostic.getMessage(null),
          !diagnostic.getMessage(null).contains("Attempt to recreate a file for type"));
    }

    assertTrue(
        Files.exists(
            output.resolve("org/dominokit/jackson/processor/issue86/ObjectDto_MapperImpl.java")));
    assertTrue(
        Files.exists(
            output.resolve(
                "org/dominokit/jackson/processor/issue86/Object1DtoBeanJsonSerializerImpl.java")));
    assertTrue(
        Files.exists(
            output.resolve(
                "org/dominokit/jackson/processor/issue86/Object1DtoBeanJsonDeserializerImpl.java")));
  }

  @Test
  public void inheritedSubtypeMetadataDoesNotAttemptDuplicateGeneration() throws IOException {
    JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
    Path output = Files.createTempDirectory("issue-86-inherited-subtypes");
    DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
    String packageName = "org.dominokit.jackson.processor.issue86.inherited";

    try (StandardJavaFileManager fileManager =
        compiler.getStandardFileManager(diagnostics, null, null)) {
      fileManager.setLocation(
          StandardLocation.CLASS_OUTPUT, Collections.singleton(output.toFile()));
      fileManager.setLocation(
          StandardLocation.SOURCE_OUTPUT, Collections.singleton(output.toFile()));

      JavaCompiler.CompilationTask task =
          compiler.getTask(
              null,
              fileManager,
              diagnostics,
              null,
              null,
              Arrays.asList(
                  source(packageName, "QueryParam", inheritedQueryParamSource(packageName)),
                  source(
                      packageName, "NamedQueryParam", inheritedNamedQueryParamSource(packageName)),
                  source(
                      packageName,
                      "TableNameQueryParam",
                      inheritedTableNameQueryParamSource(packageName)),
                  source(packageName, "CountRequest", countRequestSource(packageName))));
      task.setProcessors(Collections.singletonList(new ObjectMapperProcessor()));

      assertTrue("The inherited subtype sample should compile", task.call());
    }

    for (Diagnostic<? extends JavaFileObject> diagnostic : diagnostics.getDiagnostics()) {
      assertFalse(
          "Unexpected duplicate mapper generation: " + diagnostic.getMessage(null),
          diagnostic.getMessage(null).contains("Attempt to recreate a file for type"));
    }
  }

  private static JavaFileObject source(String className, String source) {
    return source("org.dominokit.jackson.processor.issue86", className, source);
  }

  private static JavaFileObject source(String packageName, String className, String source) {
    return new SimpleJavaFileObject(
        URI.create("string:///" + packageName.replace('.', '/') + "/" + className + ".java"),
        JavaFileObject.Kind.SOURCE) {
      @Override
      public CharSequence getCharContent(boolean ignoreEncodingErrors) {
        return source;
      }
    };
  }

  private static String objectDtoSource() {
    return "package org.dominokit.jackson.processor.issue86;\n"
        + "import com.fasterxml.jackson.annotation.JsonSubTypes;\n"
        + "import com.fasterxml.jackson.annotation.JsonTypeInfo;\n"
        + "import org.dominokit.jackson.annotation.JSONMapper;\n"
        + "@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, include = JsonTypeInfo.As.PROPERTY, property = \"objectType\")\n"
        + "@JsonSubTypes({@JsonSubTypes.Type(value = Object1Dto.class, name = \"OBJ1\"), @JsonSubTypes.Type(value = Object2Dto.class, name = \"OBJ2\")})\n"
        + "@JSONMapper public class ObjectDto { public String baseValue; }\n";
  }

  private static String object1DtoSource() {
    return "package org.dominokit.jackson.processor.issue86;\n"
        + "import org.dominokit.jackson.annotation.JSONMapper;\n"
        + "@JSONMapper public class Object1Dto extends ObjectDto { public String object1Value; }\n";
  }

  private static String object2DtoSource() {
    return "package org.dominokit.jackson.processor.issue86;\n"
        + "import org.dominokit.jackson.annotation.JSONMapper;\n"
        + "@JSONMapper public class Object2Dto extends ObjectDto { public String object2Value; }\n";
  }

  private static String inheritedQueryParamSource(String packageName) {
    return "package "
        + packageName
        + ";\n"
        + "import com.fasterxml.jackson.annotation.JsonSubTypes;\n"
        + "import com.fasterxml.jackson.annotation.JsonTypeInfo;\n"
        + "@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = \"type\")\n"
        + "@JsonSubTypes(@JsonSubTypes.Type(value = TableNameQueryParam.class, name = \"table\"))\n"
        + "public interface QueryParam {}\n";
  }

  private static String inheritedNamedQueryParamSource(String packageName) {
    return "package "
        + packageName
        + ";\n"
        + "public interface NamedQueryParam extends QueryParam { String getName(); }\n";
  }

  private static String inheritedTableNameQueryParamSource(String packageName) {
    return "package "
        + packageName
        + ";\n"
        + "public class TableNameQueryParam implements NamedQueryParam {\n"
        + "  private String name;\n"
        + "  public TableNameQueryParam() {}\n"
        + "  public String getName() { return name; }\n"
        + "  public void setName(String name) { this.name = name; }\n"
        + "}\n";
  }

  private static String countRequestSource(String packageName) {
    return "package "
        + packageName
        + ";\n"
        + "import org.dominokit.jackson.annotation.JSONMapper;\n"
        + "@JSONMapper public class CountRequest {\n"
        + "  private TableNameQueryParam queryParam;\n"
        + "  public TableNameQueryParam getQueryParam() { return queryParam; }\n"
        + "  public void setQueryParam(TableNameQueryParam queryParam) { this.queryParam = queryParam; }\n"
        + "}\n";
  }
}

@JSONMapper
@JsonTypeInfo(
    use = JsonTypeInfo.Id.NAME,
    include = JsonTypeInfo.As.PROPERTY,
    property = "objectType")
@JsonSubTypes({
  @JsonSubTypes.Type(value = Issue86Object1Dto.class, name = "OBJ1"),
  @JsonSubTypes.Type(value = Issue86Object2Dto.class, name = "OBJ2")
})
class Issue86ObjectDto {
  public String baseValue;
}

@JSONMapper
class Issue86Object1Dto extends Issue86ObjectDto {
  public String object1Value;
}

@JSONMapper
class Issue86Object2Dto extends Issue86ObjectDto {
  public String object2Value;
}
