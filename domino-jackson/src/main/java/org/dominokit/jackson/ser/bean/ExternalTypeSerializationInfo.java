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
package org.dominokit.jackson.ser.bean;

import com.fasterxml.jackson.annotation.JsonTypeInfo.As;
import java.util.HashMap;
import java.util.Map;
import org.dominokit.jackson.JsonSerializer;

/** Generated subtype IDs and serializers for a property with external type information. */
public class ExternalTypeSerializationInfo<T> extends TypeSerializationInfo<T> {

  private final Map<Class<? extends T>, JsonSerializer<?>> serializers = new HashMap<>();

  public ExternalTypeSerializationInfo(String propertyName) {
    super(As.EXTERNAL_PROPERTY, propertyName);
  }

  public <S extends T> ExternalTypeSerializationInfo<T> addTypeInfo(
      Class<S> type, String typeId, JsonSerializer<? extends S> serializer) {
    super.addTypeInfo(type, typeId);
    serializers.put(type, serializer);
    return this;
  }

  public JsonSerializer<?> getSerializer(Class<?> type) {
    return serializers.get(type);
  }
}
