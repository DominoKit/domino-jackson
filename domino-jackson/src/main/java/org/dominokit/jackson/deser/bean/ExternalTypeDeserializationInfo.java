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
package org.dominokit.jackson.deser.bean;

import com.fasterxml.jackson.annotation.JsonTypeInfo.As;
import java.util.HashMap;
import java.util.Map;

/** Generated subtype IDs and deserializers for a property with external type information. */
public class ExternalTypeDeserializationInfo<T> extends TypeDeserializationInfo<T> {

  private final Map<Class<? extends T>, SubtypeDeserializer> deserializers = new HashMap<>();

  public ExternalTypeDeserializationInfo(
      String propertyName, boolean visible, Class<? extends T> defaultImpl) {
    super(As.EXTERNAL_PROPERTY, propertyName, visible, defaultImpl);
  }

  public <S extends T> ExternalTypeDeserializationInfo<T> addTypeInfo(
      Class<S> type, String typeId, SubtypeDeserializer deserializer) {
    super.addTypeInfo(type, typeId);
    deserializers.put(type, deserializer);
    return this;
  }

  public SubtypeDeserializer getDeserializer(Class<?> type) {
    return deserializers.get(type);
  }
}
