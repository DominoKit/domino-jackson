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

import static com.google.testing.compile.CompilationSubject.assertThat;
import static com.google.testing.compile.Compiler.javac;

import com.google.testing.compile.Compilation;
import com.google.testing.compile.JavaFileObjects;
import org.junit.Test;

public class CustomTypeIdSupportTest {

  @Test
  public void customTypeIdsFailWithAnActionableProcessorDiagnostic() {
    Compilation compilation =
        javac()
            .withProcessors(new ObjectMapperProcessor())
            .compile(
                JavaFileObjects.forSourceString(
                    "test.CustomMapper",
                    "package test;\n"
                        + "import com.fasterxml.jackson.annotation.JsonSubTypes;\n"
                        + "import com.fasterxml.jackson.annotation.JsonTypeInfo;\n"
                        + "import org.dominokit.jackson.ObjectMapper;\n"
                        + "import org.dominokit.jackson.annotation.JSONMapper;\n"
                        + "@JsonTypeInfo(use = JsonTypeInfo.Id.CUSTOM, "
                        + "include = JsonTypeInfo.As.PROPERTY, property = \"kind\")\n"
                        + "@JsonSubTypes(@JsonSubTypes.Type(value = Dog.class, name = \"dog\"))\n"
                        + "interface Animal {}\n"
                        + "class Dog implements Animal { public String name; }\n"
                        + "@JSONMapper interface CustomMapper extends ObjectMapper<Animal> {}\n"));

    assertThat(compilation).failed();
    assertThat(compilation).hadErrorContaining("JsonTypeInfo.Id.CUSTOM is not supported");
  }

  @Test
  public void propertyLevelCustomTypeIdsFailWithAnActionableProcessorDiagnostic() {
    Compilation compilation =
        javac()
            .withProcessors(new ObjectMapperProcessor())
            .compile(
                JavaFileObjects.forSourceString(
                    "test.PropertyMapper",
                    "package test;\n"
                        + "import com.fasterxml.jackson.annotation.JsonSubTypes;\n"
                        + "import com.fasterxml.jackson.annotation.JsonTypeInfo;\n"
                        + "import org.dominokit.jackson.ObjectMapper;\n"
                        + "import org.dominokit.jackson.annotation.JSONMapper;\n"
                        + "interface Animal {}\n"
                        + "class Dog implements Animal { public String name; }\n"
                        + "class Zoo {\n"
                        + "  @JsonTypeInfo(use = JsonTypeInfo.Id.CUSTOM, "
                        + "include = JsonTypeInfo.As.PROPERTY, property = \"kind\")\n"
                        + "  @JsonSubTypes(@JsonSubTypes.Type(value = Dog.class, name = \"dog\"))\n"
                        + "  public Animal animal;\n"
                        + "}\n"
                        + "@JSONMapper interface PropertyMapper extends ObjectMapper<Zoo> {}\n"));

    assertThat(compilation).failed();
    assertThat(compilation).hadErrorContaining("JsonTypeInfo.Id.CUSTOM is not supported");
  }
}
