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
package org.dominokit.jackson.processor.key;

import static org.junit.Assert.assertEquals;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.LinkedHashMap;
import org.junit.Test;

public class CustomKeyMapTest {

  @Test
  public void customCrossPlatformKeyCodecsRoundTripMapKeys() {
    CustomKeyMap value = new CustomKeyMap();
    value.values = new LinkedHashMap<>();
    value.values.put(new UserKey("user-7"), "Ada");

    String json = CustomKeyMap_MapperImpl.INSTANCE.write(value);

    assertEquals("{\"values\":{\"user-7\":\"Ada\"}}", json);
    assertEquals(value.values, CustomKeyMap_MapperImpl.INSTANCE.read(json).values);
  }

  @Test
  public void jacksonKeyUsingAnnotationsCanUseDominoKeyCodecs() throws Exception {
    CustomKeyMap value = new CustomKeyMap();
    value.values = new LinkedHashMap<>();
    value.values.put(new UserKey("user-7"), "Ada");

    ObjectMapper jacksonMapper = new ObjectMapper();
    String json = jacksonMapper.writeValueAsString(value);

    assertEquals("{\"values\":{\"user-7\":\"Ada\"}}", json);
    assertEquals(value.values, jacksonMapper.readValue(json, CustomKeyMap.class).values);
  }
}
