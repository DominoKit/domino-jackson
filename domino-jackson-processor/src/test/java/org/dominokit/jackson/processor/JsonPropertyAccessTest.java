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
import static org.junit.Assert.assertNull;

import org.dominokit.jackson.processor.bean.JsonPropertyAccessSample;
import org.dominokit.jackson.processor.bean.JsonPropertyAccessSample_MapperImpl;
import org.junit.Test;

public class JsonPropertyAccessTest {

  @Test
  public void serializesAutoReadOnlyAndReadWritePropertiesButOmitsWriteOnlyAndIgnored() {
    JsonPropertyAccessSample sample = new JsonPropertyAccessSample();
    sample.setAutomatic("auto");
    sample.setReadOnly("read");
    sample.setWriteOnly("write");
    sample.setReadWrite("both");
    sample.setIgnored("ignored");
    sample.setInheritedWriteOnly("inherited");

    assertEquals(
        "{\"automatic\":\"auto\",\"read-only\":\"read\",\"readWrite\":\"both\"}",
        JsonPropertyAccessSample_MapperImpl.INSTANCE.write(sample));
  }

  @Test
  public void deserializesAutoWriteOnlyAndReadWriteButIgnoresReadOnlyAndIgnored() {
    JsonPropertyAccessSample sample =
        JsonPropertyAccessSample_MapperImpl.INSTANCE.read(
            "{\"automatic\":\"auto\",\"read-only\":\"read\",\"write-only\":\"write\","
                + "\"readWrite\":\"both\",\"ignored\":\"ignored\","
                + "\"inherited-write-only\":\"inherited\"}");

    assertEquals("auto", sample.getAutomatic());
    assertNull(sample.getReadOnly());
    assertEquals("write", sample.getWriteOnly());
    assertEquals("both", sample.getReadWrite());
    assertNull(sample.getIgnored());
    assertEquals("inherited", sample.getInheritedWriteOnly());
  }
}
