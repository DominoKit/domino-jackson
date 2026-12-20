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
package org.dominokit.jackson.server.deser.map.key;

import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;

import java.util.Date;
import org.dominokit.jackson.deser.map.key.DateDeserializer;
import org.dominokit.jackson.deser.map.key.DefaultDateKeyParser;
import org.junit.Test;

public class DefaultDateKeyParserTest {
  @Test
  public void callbackFailuresPropagateForEachSupportedKeyFormat() {
    assertCallbackFailure("1970-01-01T00:00:00Z", new ArithmeticException());
    assertCallbackFailure("1970-01-01T00:00:00.000+0000", new ArithmeticException());
    assertCallbackFailure("0", new NumberFormatException());
    assertCallbackFailure("Thu, 1 Jan 1970 00:00:00 +0000", new IllegalArgumentException());
  }

  private void assertCallbackFailure(String key, RuntimeException failure) {
    DateDeserializer<Date> deserializer =
        new DateDeserializer<Date>() {
          @Override
          public Date deserializeMillis(long millis) {
            throw failure;
          }

          @Override
          public Date deserializeDate(Date date) {
            throw failure;
          }
        };
    DefaultDateKeyParser<Date> parser = new DefaultDateKeyParser<>();
    assertSame(
        failure, assertThrows(RuntimeException.class, () -> parser.parse(key, deserializer)));
  }
}
