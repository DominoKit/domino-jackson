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

import static org.junit.Assert.assertEquals;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Date;
import org.dominokit.jackson.ServerJacksonContext;
import org.dominokit.jackson.utils.DefaultDateFormat;
import org.junit.Test;

public class JvmDateDispatchTest {
  @Test
  public void serverFormatterUsesOverriddenInstant() {
    Date custom =
        new Date(0) {
          @Override
          public Instant toInstant() {
            return Instant.ofEpochSecond(1);
          }
        };
    assertEquals(
        "1970-01-01T00:00:01.000+0000", new ServerJacksonContext().dateFormat().format(custom));
  }

  @Test
  public void zoneOverloadUsesSqlDateOverride() {
    Date custom =
        new java.sql.Date(0) {
          @Override
          public Instant toInstant() {
            return Instant.ofEpochSecond(2);
          }
        };
    assertEquals(
        "1970-01-01T00:00:02.000+0000", new DefaultDateFormat().format(ZoneOffset.UTC, custom));
  }
}
