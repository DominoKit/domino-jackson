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
package org.dominokit.jackson.sample.teavm;

import org.dominokit.jackson.JacksonContextProvider;
import org.dominokit.jackson.teavm.TeaVMJackson;
import org.teavm.jso.dom.html.HTMLDocument;

public final class SampleApp {
  private SampleApp() {}

  public static void main(String[] args) {
    // Install the TeaVM context before the generated mapper or provider is used.
    TeaVMJackson.install();

    Greeting_MapperImpl mapper = new Greeting_MapperImpl();
    Greeting greeting = new Greeting("Hello from TeaVM", 2);
    String json = mapper.write(greeting);
    Greeting restored = mapper.read(json);

    String result =
        "TeaVM context: "
            + JacksonContextProvider.get().getClass().getSimpleName()
            + "\nSerialized: "
            + json
            + "\nDeserialized: "
            + restored.message
            + " (repeat="
            + restored.repeat
            + ")";
    HTMLDocument.current().getElementById("output").setTextContent(result);
  }
}
