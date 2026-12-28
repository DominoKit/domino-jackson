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
package org.dominokit.jackson.processor.using;

import static org.junit.Assert.assertEquals;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Arrays;
import org.junit.Test;

public class UsingDeserializerTest {

  private static final String JSON =
      "{\"item\":\"1:one\","
          + "\"items\":[\"2:two\"],"
          + "\"itemsByCode\":{\"c\":\"3:three\"},"
          + "\"itemArray\":[\"4:four\"],"
          + "\"full\":{\"id\":5,\"name\":\"five\",\"left\":6,\"wide\":true}}";

  private static String describe(UsingDeserializerBean bean) {
    return "item="
        + bean.getItem()
        + " items="
        + bean.getItems()
        + " itemsByCode="
        + bean.getItemsByCode()
        + " itemArray="
        + Arrays.toString(bean.getItemArray())
        + " full="
        + bean.getFull();
  }

  @Test
  public void usingAndContentUsingResolveToRegisteredDominoDeserializer() {
    assertEquals(
        "item=1:one:null:false items=[2:two:null:false] itemsByCode={c=3:three:null:false}"
            + " itemArray=[4:four:null:false] full=5:five:6:true",
        describe(UsingDeserializerBean_MapperImpl.INSTANCE.read(JSON)));
  }

  @Test
  public void dominoInputMatchesJackson() throws Exception {
    assertEquals(
        describe(new ObjectMapper().readValue(JSON, UsingDeserializerBean.class)),
        describe(UsingDeserializerBean_MapperImpl.INSTANCE.read(JSON)));
  }
}
