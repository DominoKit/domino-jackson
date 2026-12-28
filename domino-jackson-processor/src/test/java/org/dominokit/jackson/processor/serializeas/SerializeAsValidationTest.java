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
package org.dominokit.jackson.processor.serializeas;

import static com.google.testing.compile.CompilationSubject.assertThat;
import static com.google.testing.compile.Compiler.javac;

import com.google.testing.compile.Compilation;
import com.google.testing.compile.JavaFileObjects;
import org.dominokit.jackson.processor.ObjectMapperProcessor;
import org.junit.Test;

public class SerializeAsValidationTest {

  private static Compilation compile(String property) {
    return javac()
        .withProcessors(new ObjectMapperProcessor())
        .compile(
            JavaFileObjects.forSourceString(
                "test.Holder",
                "package test;\n"
                    + "import com.fasterxml.jackson.databind.annotation.JsonSerialize;\n"
                    + "import org.dominokit.jackson.annotation.JSONMapper;\n"
                    + "@JSONMapper public class Holder {\n"
                    + "  "
                    + property
                    + "\n"
                    + "}\n"
                    + "class Value { public String id; }\n"
                    + "class Other { public String id; }\n"));
  }

  @Test
  public void asOfAnUnrelatedTypeIsAnError() {
    Compilation compilation = compile("@JsonSerialize(as = Other.class) public Value value;");

    assertThat(compilation).failed();
    assertThat(compilation).hadErrorContaining("must name a supertype or a subtype");
  }

  @Test
  public void asOfANonBeanTypeIsIgnoredWithWarning() {
    Compilation compilation =
        compile(
            "@JsonSerialize(as = java.util.ArrayList.class)"
                + " public java.util.List<String> values;");

    assertThat(compilation).succeeded();
    assertThat(compilation).hadWarningContaining("is ignored: only bean types");
  }
}
