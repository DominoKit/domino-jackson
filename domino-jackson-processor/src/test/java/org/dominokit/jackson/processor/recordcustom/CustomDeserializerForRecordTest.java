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
package org.dominokit.jackson.processor.recordcustom;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class CustomDeserializerForRecordTest {

  @Test
  public void customDeserializerWorksForClassAndRecordProperties() {
    ClassDto classResult =
        ClassDto_MapperImpl.INSTANCE.read(
            ClassDto_MapperImpl.INSTANCE.write(new ClassDto(new CustomValue("class"))));
    assertEquals("class", classResult.getValue().getValue());

    RecordDto recordResult =
        RecordDto_MapperImpl.INSTANCE.read(
            RecordDto_MapperImpl.INSTANCE.write(new RecordDto(new CustomValue("record"))));
    assertEquals("record", recordResult.value().getValue());
  }

  @Test
  public void recordCustomDeserializerHandlesNullComponent() {
    RecordDto result = RecordDto_MapperImpl.INSTANCE.read("{\"value\":null}");

    assertNull(result.value());
  }
}
