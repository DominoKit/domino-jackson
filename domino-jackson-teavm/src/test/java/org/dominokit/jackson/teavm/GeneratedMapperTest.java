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

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.Set;
import org.dominokit.jackson.DefaultJsonDeserializationContext;
import org.dominokit.jackson.DefaultJsonSerializationContext;
import org.dominokit.jackson.JacksonContextProvider;
import org.dominokit.jackson.JsonDeserializationContext;
import org.dominokit.jackson.deser.bean.AbstractBeanJsonDeserializer;
import org.dominokit.jackson.deser.bean.BeanPropertyDeserializer;
import org.dominokit.jackson.deser.bean.InstanceBuilder;
import org.dominokit.jackson.deser.bean.MapLike;
import org.dominokit.jackson.exception.JsonDeserializationException;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.teavm.junit.TeaVMTestRunner;

@RunWith(TeaVMTestRunner.class)
public class GeneratedMapperTest {
  @Test
  public void roundTripsGeneratedMapper() {
    TeaVMJackson.install();
    assertTrue(JacksonContextProvider.get() instanceof TeaVMJacksonContext);
    Sample_MapperImpl mapper = new Sample_MapperImpl();
    Sample sample = new Sample();
    sample.count = 42;
    sample.message = "quoted \"text\"\n";
    sample.state = Sample.State.DONE;
    sample.date = new Date(1234L);
    sample.numbers = new int[] {-3, 5};
    sample.labels = Arrays.asList("one", "two");
    sample.values = Collections.singletonMap(new Date(0), 9);
    sample.first = new Sample.Child();
    sample.first.setId(7);
    sample.first.name = "child";
    sample.again = sample.first;

    String json = mapper.write(sample);
    assertEquals(
        "{\"count\":42,\"message\":\"quoted \\\"text\\\"\\n"
            + "\",\"state\":\"DONE\",\"date\":\"1970-01-01T00:00:01.234+0000\",\"numbers\":[-3,5],"
            + "\"labels\":[\"one\",\"two\"],\"values\":{\"1970-01-01T00:00:00.000+0000\":9},\"missing\":null,"
            + "\"first\":{\"id\":7,\"name\":\"child\"},\"again\":7}",
        json);
    Sample copy = mapper.read(json);
    assertEquals(sample.count, copy.count);
    assertEquals(sample.message, copy.message);
    assertEquals(sample.state, copy.state);
    assertEquals(sample.date, copy.date);
    assertArrayEquals(sample.numbers, copy.numbers);
    assertEquals(sample.labels, copy.labels);
    assertEquals(sample.values, copy.values);
    String defaultKey = "1970-01-01T00:00:00.000+0000";
    assertEquals(
        sample.values, mapper.read(json.replace(defaultKey, "1970-01-01T00:00:00Z")).values);
    assertEquals(sample.values, mapper.read(json.replace(defaultKey, "0")).values);
    JsonDeserializationException invalidKey =
        assertThrows(
            JsonDeserializationException.class,
            () -> mapper.read(json.replace(defaultKey, "invalid-key")));
    assertTrue(
        invalidKey.getMessage().contains("Cannot parse the keyValue 'invalid-key' as a date"));
    assertNull(copy.missing);
    assertEquals(7, copy.first.getId());
    assertEquals("child", copy.first.name);
    assertSame(copy.first, copy.again);
  }

  @Test
  public void roundTripsOptionalValuesWithGeneratedMapper() {
    TeaVMJackson.install();
    OptionalSample sample = new OptionalSample();
    sample.text = Optional.of("value");
    sample.count = OptionalInt.of(0);
    sample.total = OptionalLong.of(9000000000L);
    sample.ratio = OptionalDouble.of(1.25);

    OptionalSample_MapperImpl mapper = OptionalSample_MapperImpl.INSTANCE;
    String json = mapper.write(sample);
    assertEquals("{\"text\":\"value\",\"count\":0,\"total\":9000000000,\"ratio\":1.25}", json);

    OptionalSample copy = mapper.read(json);
    assertEquals(Optional.of("value"), copy.text);
    assertEquals(OptionalInt.of(0), copy.count);
    assertEquals(OptionalLong.of(9000000000L), copy.total);
    assertEquals(OptionalDouble.of(1.25), copy.ratio);

    OptionalSample empty =
        mapper.read("{\"text\":null,\"count\":null,\"total\":null,\"ratio\":null}");
    assertEquals(Optional.<String>empty(), empty.text);
    assertEquals(OptionalInt.empty(), empty.count);
    assertEquals(OptionalLong.empty(), empty.total);
    assertEquals(OptionalDouble.empty(), empty.ratio);
  }

  @Test
  public void checksRequiredProperties() {
    TeaVMJackson.install();
    JsonDeserializationContext ctx = DefaultJsonDeserializationContext.builder().build();
    RequiredNameDeserializer deserializer = new RequiredNameDeserializer();
    assertEquals(
        "child", deserializer.deserialize(ctx.newJsonReader("{\"name\":\"child\"}"), ctx).name);
    JsonDeserializationException missing =
        assertThrows(
            JsonDeserializationException.class,
            () -> deserializer.deserialize(ctx.newJsonReader("{}"), ctx));
    assertTrue(missing.getMessage().contains("name"));
  }

  @Test
  public void appliesJsonFilterThroughGeneratedMapper() {
    TeaVMJackson.install();
    FilteredSample sample = new FilteredSample();
    sample.name = "Ada";
    sample.secret = "private";

    String json =
        FilteredSample_MapperImpl.INSTANCE.write(
            sample,
            DefaultJsonSerializationContext.builder()
                .filterProvider(
                    id ->
                        "teavm-view".equals(id)
                            ? (bean, propertyName, context) -> "name".equals(propertyName)
                            : null)
                .build());

    assertEquals("{\"name\":\"Ada\"}", json);
  }

  @Test
  public void appliesJsonPropertyAccessThroughGeneratedMapper() {
    TeaVMJackson.install();
    JsonPropertyAccessTeaVMSample sample = new JsonPropertyAccessTeaVMSample();
    sample.automatic = "auto";
    sample.readOnly = "out";
    sample.writeOnly = "secret";
    sample.readWrite = "both";

    String json = JsonPropertyAccessTeaVMSample_MapperImpl.INSTANCE.write(sample);
    assertEquals("{\"automatic\":\"auto\",\"readOnly\":\"out\",\"readWrite\":\"both\"}", json);

    JsonPropertyAccessTeaVMSample copy =
        JsonPropertyAccessTeaVMSample_MapperImpl.INSTANCE.read(
            "{\"automatic\":\"auto\",\"readOnly\":\"in\",\"writeOnly\":\"secret\","
                + "\"readWrite\":\"both\"}");
    assertEquals("auto", copy.automatic);
    assertNull(copy.readOnly);
    assertEquals("secret", copy.writeOnly);
    assertEquals("both", copy.readWrite);
  }

  private static final class RequiredNameDeserializer
      extends AbstractBeanJsonDeserializer<Sample.Child> {
    @Override
    public Class<Sample.Child> getDeserializedType() {
      return Sample.Child.class;
    }

    @Override
    protected InstanceBuilder<Sample.Child> initInstanceBuilder() {
      return Sample_ChildBeanJsonDeserializerImpl.getInstance().initInstanceBuilder();
    }

    @Override
    protected MapLike<BeanPropertyDeserializer<Sample.Child, ?>> initDeserializers() {
      return Sample_ChildBeanJsonDeserializerImpl.getInstance().initDeserializers();
    }

    @Override
    protected Set<String> initRequiredProperties() {
      return Collections.singleton("name");
    }
  }
}
