/*
 * Copyright © 2026 Dominokit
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
package org.dominokit.jackson.client.ser;

import static org.junit.Assert.assertEquals;

import com.fasterxml.jackson.annotation.JsonFilter;
import org.dominokit.jackson.DefaultJsonSerializationContext;
import org.dominokit.jackson.JsonSerializationContext;
import org.dominokit.jackson.client.JacksonTestCase;
import org.dominokit.jackson.ser.StringJsonSerializer;
import org.dominokit.jackson.ser.bean.AbstractBeanJsonSerializer;
import org.dominokit.jackson.ser.bean.BeanPropertySerializer;
import org.dominokit.jackson.stream.JsonWriter;

public class JsonFilterRuntimeTest extends JacksonTestCase {

  public void testFilterSelectsPropertiesBeforeReadingTheirValues() {
    FilteredBean bean = new FilteredBean("public", "private");
    JsonSerializationContext context =
        DefaultJsonSerializationContext.builder()
            .filterProvider(
                id ->
                    "view".equals(id)
                        ? (value, propertyName, ctx) -> "name".equals(propertyName)
                        : null)
            .build();

    assertEquals("{\"name\":\"public\"}", serialize(bean, context));
    assertEquals(0, bean.secretReads);
  }

  public void testMissingFilterIdFailsSerialization() {
    try {
      serialize(new FilteredBean("public", "private"), newDefaultSerializationContext());
      fail("Expected an unresolved filter ID to fail serialization");
    } catch (org.dominokit.jackson.exception.JsonSerializationException expected) {
      assertEquals("No JsonPropertyFilter configured for id 'view'", expected.getMessage());
    }
  }

  private String serialize(FilteredBean bean, JsonSerializationContext context) {
    JsonWriter writer = context.newJsonWriter();
    FilteredBeanSerializer.INSTANCE.serialize(writer, bean, context);
    return writer.getOutput();
  }

  @JsonFilter("view")
  private static class FilteredBean {
    private final String name;
    private final String secret;
    private int secretReads;

    private FilteredBean(String name, String secret) {
      this.name = name;
      this.secret = secret;
    }

    private String getName() {
      return name;
    }

    private String getSecret() {
      secretReads++;
      return secret;
    }
  }

  private static class FilteredBeanSerializer extends AbstractBeanJsonSerializer<FilteredBean> {
    private static final FilteredBeanSerializer INSTANCE = new FilteredBeanSerializer();

    @Override
    protected BeanPropertySerializer[] initSerializers() {
      return new BeanPropertySerializer[] {property("name", false), property("secret", true)};
    }

    private BeanPropertySerializer<FilteredBean, String> property(
        String propertyName, boolean secret) {
      return new BeanPropertySerializer<FilteredBean, String>(propertyName) {
        @Override
        protected org.dominokit.jackson.JsonSerializer<?> newSerializer() {
          return StringJsonSerializer.getInstance();
        }

        @Override
        public String getValue(FilteredBean bean, JsonSerializationContext context) {
          return secret ? bean.getSecret() : bean.getName();
        }
      };
    }

    @Override
    protected String initFilterId() {
      return "view";
    }

    @Override
    public Class getSerializedType() {
      return FilteredBean.class;
    }
  }
}
