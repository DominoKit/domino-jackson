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
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.Test;

public class UsingSerializerTest {

  private static UsingBean bean() {
    UsingBean bean = new UsingBean();
    // left is null: the default bean serializer would call isWide() and fail
    bean.setItem(new Item(1L, "one"));
    bean.setItems(Collections.singletonList(new Item(2L, "two")));
    Map<String, Item> byCode = new LinkedHashMap<>();
    byCode.put("c", new Item(3L, "three"));
    bean.setItemsByCode(byCode);
    Item full = new Item(4L, "four");
    full.setLeft(5L);
    bean.setFull(full);
    return bean;
  }

  @Test
  public void usingAndContentUsingResolveToRegisteredDominoSerializer() {
    assertEquals(
        "{\"item\":{\"id\":1,\"name\":\"one\"},"
            + "\"items\":[{\"id\":2,\"name\":\"two\"}],"
            + "\"itemsByCode\":{\"c\":{\"id\":3,\"name\":\"three\"}},"
            + "\"full\":{\"id\":4,\"name\":\"four\",\"left\":5,\"wide\":true}}",
        UsingBean_MapperImpl.INSTANCE.write(bean()));
  }

  @Test
  public void dominoOutputMatchesJackson() throws Exception {
    UsingBean bean = bean();
    ObjectMapper jackson = new ObjectMapper();
    assertEquals(
        jackson.readTree(jackson.writeValueAsString(bean)),
        jackson.readTree(UsingBean_MapperImpl.INSTANCE.write(bean)));
  }
}
