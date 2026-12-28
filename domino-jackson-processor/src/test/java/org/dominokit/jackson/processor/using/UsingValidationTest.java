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
package org.dominokit.jackson.processor.using;

import static com.google.testing.compile.CompilationSubject.assertThat;
import static com.google.testing.compile.Compiler.javac;

import com.google.testing.compile.Compilation;
import com.google.testing.compile.JavaFileObjects;
import javax.tools.JavaFileObject;
import org.dominokit.jackson.processor.ObjectMapperProcessor;
import org.junit.Test;

public class UsingValidationTest {

  private static final JavaFileObject SERVER_SERIALIZER =
      JavaFileObjects.forSourceString(
          "test.ServerSerializer",
          "package test;\n"
              + "import com.fasterxml.jackson.core.JsonGenerator;\n"
              + "import com.fasterxml.jackson.databind.JsonSerializer;\n"
              + "import com.fasterxml.jackson.databind.SerializerProvider;\n"
              + "public class ServerSerializer extends JsonSerializer<Value> {\n"
              + "  @Override public void serialize(Value v, JsonGenerator g, SerializerProvider p) {}\n"
              + "}\n"
              + "class Value { public String id; }\n");

  private static final JavaFileObject SERVER_DESERIALIZER =
      JavaFileObjects.forSourceString(
          "test.ServerDeserializer",
          "package test;\n"
              + "import com.fasterxml.jackson.core.JsonParser;\n"
              + "import com.fasterxml.jackson.databind.DeserializationContext;\n"
              + "import com.fasterxml.jackson.databind.JsonDeserializer;\n"
              + "public class ServerDeserializer extends JsonDeserializer<Value> {\n"
              + "  @Override public Value deserialize(JsonParser p, DeserializationContext c) {\n"
              + "    return null;\n"
              + "  }\n"
              + "}\n"
              + "class Value { public String id; }\n");

  @Test
  public void unregisteredDeserializeUsingIsIgnoredWithWarning() {
    Compilation compilation =
        javac()
            .withProcessors(new ObjectMapperProcessor())
            .compile(
                SERVER_DESERIALIZER,
                JavaFileObjects.forSourceString(
                    "test.Holder",
                    "package test;\n"
                        + "import com.fasterxml.jackson.databind.annotation.JsonDeserialize;\n"
                        + "import org.dominokit.jackson.annotation.JSONMapper;\n"
                        + "@JSONMapper public class Holder {\n"
                        + "  @JsonDeserialize(using = ServerDeserializer.class) public Value value;\n"
                        + "}\n"));

    assertThat(compilation).succeeded();
    assertThat(compilation).hadWarningContaining("no Domino deserializer is registered");
  }

  @Test
  public void deserializeContentUsingOnNonContainerIsAnError() {
    Compilation compilation =
        javac()
            .withProcessors(new ObjectMapperProcessor())
            .compile(
                SERVER_DESERIALIZER,
                JavaFileObjects.forSourceString(
                    "test.Holder",
                    "package test;\n"
                        + "import com.fasterxml.jackson.databind.annotation.JsonDeserialize;\n"
                        + "import org.dominokit.jackson.annotation.JSONMapper;\n"
                        + "@JSONMapper public class Holder {\n"
                        + "  @JsonDeserialize(contentUsing = ServerDeserializer.class)"
                        + " public Value value;\n"
                        + "}\n"));

    assertThat(compilation).failed();
    assertThat(compilation)
        .hadErrorContaining("@JsonDeserialize(contentUsing = ...) can only be applied");
  }

  @Test
  public void unregisteredUsingIsIgnoredWithWarning() {
    Compilation compilation =
        javac()
            .withProcessors(new ObjectMapperProcessor())
            .compile(
                SERVER_SERIALIZER,
                JavaFileObjects.forSourceString(
                    "test.Holder",
                    "package test;\n"
                        + "import com.fasterxml.jackson.databind.annotation.JsonSerialize;\n"
                        + "import org.dominokit.jackson.annotation.JSONMapper;\n"
                        + "@JSONMapper public class Holder {\n"
                        + "  @JsonSerialize(using = ServerSerializer.class) public Value value;\n"
                        + "}\n"));

    assertThat(compilation).succeeded();
    assertThat(compilation).hadWarningContaining("no Domino serializer is registered");
  }

  @Test
  public void contentUsingOnNonContainerIsAnError() {
    Compilation compilation =
        javac()
            .withProcessors(new ObjectMapperProcessor())
            .compile(
                SERVER_SERIALIZER,
                JavaFileObjects.forSourceString(
                    "test.Holder",
                    "package test;\n"
                        + "import com.fasterxml.jackson.databind.annotation.JsonSerialize;\n"
                        + "import org.dominokit.jackson.annotation.JSONMapper;\n"
                        + "@JSONMapper public class Holder {\n"
                        + "  @JsonSerialize(contentUsing = ServerSerializer.class) public Value value;\n"
                        + "}\n"));

    assertThat(compilation).failed();
    assertThat(compilation).hadErrorContaining("did you mean using = ...?");
  }
}
