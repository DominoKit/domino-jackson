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
package org.dominokit.jackson.client;

import static org.junit.Assert.assertEquals;

import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.OptionalLong;
import org.dominokit.jackson.JsonDeserializationContext;
import org.dominokit.jackson.JsonSerializationContext;
import org.dominokit.jackson.deser.BaseNumberJsonDeserializer;
import org.dominokit.jackson.deser.OptionalJsonDeserializer;
import org.dominokit.jackson.deser.StringJsonDeserializer;
import org.dominokit.jackson.ser.BaseNumberJsonSerializer;
import org.dominokit.jackson.ser.OptionalJsonSerializer;
import org.dominokit.jackson.ser.StringJsonSerializer;
import org.dominokit.jackson.stream.JsonReader;
import org.dominokit.jackson.stream.JsonWriter;

public class OptionalJsonCodecTest extends JacksonTestCase {

  public void testOptionalSerializesAndDeserializesItsValue() {
    JsonSerializationContext serializationContext = newDefaultSerializationContext();
    JsonWriter writer = serializationContext.newJsonWriter();
    OptionalJsonSerializer<String> serializer =
        OptionalJsonSerializer.newInstance(StringJsonSerializer.getInstance());
    serializer.serialize(writer, Optional.of("value"), serializationContext);
    assertEquals("\"value\"", writer.getOutput());

    JsonDeserializationContext deserializationContext = newDefaultDeserializationContext();
    JsonReader reader = deserializationContext.newJsonReader("\"value\"");
    OptionalJsonDeserializer<String> deserializer =
        OptionalJsonDeserializer.newInstance(StringJsonDeserializer.getInstance());
    assertEquals(Optional.of("value"), deserializer.deserialize(reader, deserializationContext));
    assertEquals(
        Optional.<String>empty(),
        deserializer.deserialize(
            deserializationContext.newJsonReader("null"), deserializationContext));
  }

  public void testPrimitiveOptionalsSerializeAndDeserializeTheirValues() {
    JsonSerializationContext serializationContext = newDefaultSerializationContext();
    JsonDeserializationContext deserializationContext = newDefaultDeserializationContext();

    JsonWriter intWriter = serializationContext.newJsonWriter();
    OptionalJsonSerializer.OptionalIntJsonSerializer.newInstance(
            BaseNumberJsonSerializer.IntegerJsonSerializer.getInstance())
        .serialize(intWriter, OptionalInt.of(0), serializationContext);
    assertEquals("0", intWriter.getOutput());
    assertEquals(
        OptionalInt.of(0),
        OptionalJsonDeserializer.OptionalIntJsonDeserializer.newInstance(
                BaseNumberJsonDeserializer.IntegerJsonDeserializer.getInstance())
            .deserialize(deserializationContext.newJsonReader("0"), deserializationContext));

    JsonWriter longWriter = serializationContext.newJsonWriter();
    OptionalJsonSerializer.OptionalLongJsonSerializer.newInstance(
            BaseNumberJsonSerializer.LongJsonSerializer.getInstance())
        .serialize(longWriter, OptionalLong.of(9000000000L), serializationContext);
    assertEquals("9000000000", longWriter.getOutput());
    assertEquals(
        OptionalLong.of(9000000000L),
        OptionalJsonDeserializer.OptionalLongJsonDeserializer.newInstance(
                BaseNumberJsonDeserializer.LongJsonDeserializer.getInstance())
            .deserialize(
                deserializationContext.newJsonReader("9000000000"), deserializationContext));

    JsonWriter doubleWriter = serializationContext.newJsonWriter();
    OptionalJsonSerializer.OptionalDoubleJsonSerializer.newInstance(
            BaseNumberJsonSerializer.DoubleJsonSerializer.getInstance())
        .serialize(doubleWriter, OptionalDouble.of(1.25), serializationContext);
    assertEquals("1.25", doubleWriter.getOutput());
    assertEquals(
        OptionalDouble.of(1.25),
        OptionalJsonDeserializer.OptionalDoubleJsonDeserializer.newInstance(
                BaseNumberJsonDeserializer.DoubleJsonDeserializer.getInstance())
            .deserialize(deserializationContext.newJsonReader("1.25"), deserializationContext));
  }
}
