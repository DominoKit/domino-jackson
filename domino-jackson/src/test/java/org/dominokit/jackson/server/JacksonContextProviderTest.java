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
package org.dominokit.jackson.server;

import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;

import org.dominokit.jackson.JacksonContext;
import org.dominokit.jackson.JacksonContextProvider;
import org.dominokit.jackson.ServerJacksonContext;
import org.junit.Test;

public class JacksonContextProviderTest {

  @Test
  public void installReplacesCachedContext() {
    JacksonContext original = JacksonContextProvider.get();
    JacksonContext replacement = new ServerJacksonContext();

    try {
      JacksonContextProvider.install(replacement);
      assertSame(replacement, JacksonContextProvider.get());
    } finally {
      JacksonContextProvider.install(original);
    }
  }

  @Test
  public void installRejectsNullAndPreservesCachedContext() {
    JacksonContext original = JacksonContextProvider.get();

    assertThrows(NullPointerException.class, () -> JacksonContextProvider.install(null));
    assertSame(original, JacksonContextProvider.get());
  }
}
