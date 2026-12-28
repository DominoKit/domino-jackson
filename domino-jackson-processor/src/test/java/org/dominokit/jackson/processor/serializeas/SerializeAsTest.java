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

import static org.junit.Assert.assertEquals;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.Test;

public class SerializeAsTest {

  private static AsBean bean() {
    AsBean bean = new AsBean();
    bean.setNarrowed(new AsSub(1L, "one", "x1"));
    bean.setBase(new AsSub(2L, "two", "x2"));
    bean.setPlain(new AsSub(3L, "three", "x3"));
    bean.setSummary(new AsDetail(4L, "d4"));
    return bean;
  }

  @Test
  public void asWritesPropertiesOfTheAsTypeWithTheRuntimeTypeId() {
    assertEquals(
        "{\"narrowed\":{\"type\":\"sub\",\"id\":1,\"name\":\"one\"},"
            + "\"base\":{\"type\":\"sub\",\"id\":2,\"name\":\"two\"},"
            + "\"plain\":{\"type\":\"sub\",\"extra\":\"x3\",\"id\":3,\"name\":\"three\"},"
            + "\"summary\":{\"id\":4}}",
        AsBean_MapperImpl.INSTANCE.write(bean()));
  }

  @Test
  public void dominoOutputMatchesJackson() throws Exception {
    AsBean bean = bean();
    ObjectMapper jackson = new ObjectMapper();
    assertEquals(
        jackson.readTree(jackson.writeValueAsString(bean)),
        jackson.readTree(AsBean_MapperImpl.INSTANCE.write(bean)));
  }
}
