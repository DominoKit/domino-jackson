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

import static com.google.common.truth.Truth.assertThat;
import static com.google.testing.compile.Compiler.javac;
import static org.junit.Assert.fail;

import com.google.testing.compile.Compilation;
import com.google.testing.compile.JavaFileObjects;
import java.util.Date;
import org.dominokit.jackson.JacksonContextProvider;
import org.dominokit.jackson.exception.JsonDeserializationException;
import org.dominokit.jackson.processor.bean.*;
import org.junit.Test;

public class JsonCreatorTest {

  @Test
  public void simple_json_creator() {
    CreatorBean creatorBean = new CreatorBean(1, new Date());
    String json = CreatorBean_MapperImpl.INSTANCE.write(creatorBean);
    CreatorBean result = CreatorBean_MapperImpl.INSTANCE.read(json);

    assertThat(result).isEqualTo(creatorBean);
  }

  @Test
  public void composition_json_creator() {
    CreatorParent creatorParent = new CreatorParent(1, "parentName", new CreatorChild("childName"));
    String json = CreatorParent_MapperImpl.INSTANCE.write(creatorParent);
    CreatorParent result = CreatorParent_MapperImpl.INSTANCE.read(json);

    assertThat(result).isEqualTo(creatorParent);
  }

  @Test
  public void delegating_json_creator_deserializes_scalar_input() {
    DelegatingStringCreator result = DelegatingStringCreator_MapperImpl.INSTANCE.read("\"value\"");

    assertThat(result.getValue()).isEqualTo("value");
  }

  @Test
  public void delegating_json_creator_deserializes_the_whole_object_into_its_argument() {
    DelegatingPayloadCreator result =
        DelegatingPayloadCreator_MapperImpl.INSTANCE.read("{\"name\":\"delegated\"}");

    assertThat(result.getPayload()).isNotNull();
    assertThat(result.getPayload().getName()).isEqualTo("delegated");
  }

  @Test
  public void delegating_json_creator_requires_exactly_one_parameter() {
    Compilation compilation =
        javac()
            .withProcessors(new ObjectMapperProcessor())
            .compile(
                JavaFileObjects.forSourceString(
                    "test.InvalidDelegatingCreator",
                    "package test;\n"
                        + "import com.fasterxml.jackson.annotation.JsonCreator;\n"
                        + "import org.dominokit.jackson.annotation.JSONMapper;\n"
                        + "@JSONMapper class InvalidDelegatingCreator {\n"
                        + "  @JsonCreator(mode = JsonCreator.Mode.DELEGATING)\n"
                        + "  InvalidDelegatingCreator(String first, String second) {}\n"
                        + "}\n"));

    com.google.testing.compile.CompilationSubject.assertThat(compilation).failed();
    com.google.testing.compile.CompilationSubject.assertThat(compilation)
        .hadErrorContaining(
            "@JsonCreator(mode = DELEGATING) requires exactly one creator parameter");
  }

  @Test
  public void creator_rejects_unknown_property_unless_ignore_unknown() {
    CreatorBean creatorBean = new CreatorBean(1, new Date());
    String json = CreatorBean_MapperImpl.INSTANCE.write(creatorBean);
    String beforeLastParameter = "{\"modelText\":\"VAZ\"," + json.substring(1);
    String afterLastParameter =
        json.substring(0, json.lastIndexOf('}')) + ",\"modelText\":\"VAZ\"}";

    assertUnknownProperty(beforeLastParameter);
    assertUnknownProperty(afterLastParameter);

    JacksonContextProvider.get().defaultDeserializerParameters().setIgnoreUnknown(true);
    try {
      assertThat(CreatorBean_MapperImpl.INSTANCE.read(beforeLastParameter)).isEqualTo(creatorBean);
      assertThat(CreatorBean_MapperImpl.INSTANCE.read(afterLastParameter)).isEqualTo(creatorBean);
    } finally {
      JacksonContextProvider.get().defaultDeserializerParameters().setIgnoreUnknown(false);
    }
  }

  private static void assertUnknownProperty(String json) {
    try {
      CreatorBean_MapperImpl.INSTANCE.read(json);
      fail("expected Unknown property");
    } catch (JsonDeserializationException e) {
      assertThat(e.getMessage()).contains("Unknown property 'modelText'");
    }
  }
}
