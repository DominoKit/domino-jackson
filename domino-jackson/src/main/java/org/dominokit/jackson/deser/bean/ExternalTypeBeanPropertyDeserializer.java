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

import org.dominokit.jackson.JsonDeserializationContext;
import org.dominokit.jackson.JsonDeserializer;
import org.dominokit.jackson.stream.JsonReader;

/** Deserializes a bean property using a sibling external type ID. */
public abstract class ExternalTypeBeanPropertyDeserializer<T, V>
    extends BeanPropertyDeserializer<T, V> {

  private final String propertyName;
  private final ExternalTypeDeserializationInfo<V> typeInfo;

  protected ExternalTypeBeanPropertyDeserializer(
      String propertyName, ExternalTypeDeserializationInfo<V> typeInfo) {
    this.propertyName = propertyName;
    this.typeInfo = typeInfo;
  }

  @Override
  protected JsonDeserializer<?> newDeserializer() {
    return null;
  }

  public String getExternalTypePropertyName() {
    return typeInfo.getPropertyName();
  }

  public String getPropertyName() {
    return propertyName;
  }

  public V deserializeExternal(JsonReader reader, String typeId, JsonDeserializationContext ctx) {
    if (reader.peek() == org.dominokit.jackson.stream.JsonToken.NULL) {
      reader.nextNull();
      return null;
    }
    Class<?> type = typeInfo.getTypeClass(typeId);
    if (null == type) {
      type = typeInfo.getDefaultImpl();
      if (null == type) {
        throw ctx.traceError("Could not find the type associated to " + typeId, reader);
      }
    }
    if (Void.class.equals(type)) {
      reader.skipValue();
      return null;
    }
    SubtypeDeserializer deserializer = typeInfo.getDeserializer(type);
    if (null == deserializer) {
      throw ctx.traceError("No deserializer found for the type " + type.getName(), reader);
    }
    return (V)
        deserializer.deserializeWrapped(reader, ctx, getParameters(), null, typeInfo, typeId);
  }
}
