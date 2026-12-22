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

import java.util.LinkedHashMap;
import java.util.Map;
import org.dominokit.jackson.JsonDeserializationContext;
import org.dominokit.jackson.JsonSerializationContext;
import org.dominokit.jackson.deser.StringJsonDeserializer;
import org.dominokit.jackson.deser.map.MapJsonDeserializer;
import org.dominokit.jackson.deser.map.key.KeyDeserializer;
import org.dominokit.jackson.ser.StringJsonSerializer;
import org.dominokit.jackson.ser.map.MapJsonSerializer;
import org.dominokit.jackson.ser.map.key.KeySerializer;
import org.dominokit.jackson.stream.JsonReader;
import org.dominokit.jackson.stream.JsonWriter;

public class CustomMapKeyCodecTest extends JacksonTestCase {

  public void testCustomKeyCodecRoundTrip() {
    Map<UserKey, String> original = new LinkedHashMap<>();
    original.put(new UserKey("user-7"), "Ada");

    JsonSerializationContext serializationContext = newDefaultSerializationContext();
    JsonWriter writer = serializationContext.newJsonWriter();
    MapJsonSerializer<Map<UserKey, String>, ?, ?> serializer =
        MapJsonSerializer.newInstance(new UserKeySerializer(), StringJsonSerializer.getInstance());
    serializer.serialize(writer, original, serializationContext);

    assertEquals("{\"user-7\":\"Ada\"}", writer.getOutput());

    JsonDeserializationContext deserializationContext = newDefaultDeserializationContext();
    JsonReader reader = deserializationContext.newJsonReader(writer.getOutput());
    Map<UserKey, String> result =
        MapJsonDeserializer.newInstance(
                new UserKeyDeserializer(), StringJsonDeserializer.getInstance())
            .deserialize(reader, deserializationContext);

    assertEquals(original, result);
  }

  public static class UserKey {
    private final String id;

    public UserKey(String id) {
      this.id = id;
    }

    @Override
    public boolean equals(Object other) {
      return other instanceof UserKey && id.equals(((UserKey) other).id);
    }

    @Override
    public int hashCode() {
      return id.hashCode();
    }
  }

  public static class UserKeySerializer extends KeySerializer<UserKey> {
    @Override
    protected String doSerialize(UserKey value, JsonSerializationContext ctx) {
      return value.id;
    }
  }

  public static class UserKeyDeserializer extends KeyDeserializer<UserKey> {
    @Override
    protected UserKey doDeserialize(String key, JsonDeserializationContext ctx) {
      return new UserKey(key);
    }
  }
}
