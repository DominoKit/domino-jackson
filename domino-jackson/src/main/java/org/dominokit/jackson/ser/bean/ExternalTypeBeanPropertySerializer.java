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

import org.dominokit.jackson.JacksonContextProvider;
import org.dominokit.jackson.JsonSerializationContext;
import org.dominokit.jackson.JsonSerializer;
import org.dominokit.jackson.stream.JsonWriter;

/** Serializes an external type ID as a sibling of its bean property. */
public abstract class ExternalTypeBeanPropertySerializer<T, V>
    extends BeanPropertySerializer<T, V> {

  private final ExternalTypeSerializationInfo<V> typeInfo;

  protected ExternalTypeBeanPropertySerializer(
      String propertyName, ExternalTypeSerializationInfo<V> typeInfo) {
    super(propertyName);
    this.typeInfo = typeInfo;
  }

  @Override
  protected org.dominokit.jackson.JsonSerializerParameters newParameters() {
    return JacksonContextProvider.get().newSerializerParameters();
  }

  @Override
  protected JsonSerializer<?> newSerializer() {
    return null;
  }

  @Override
  public void serialize(JsonWriter writer, T bean, JsonSerializationContext ctx) {
    V value = getValue(bean, ctx);
    if (null == value) {
      writer.nullValue();
      return;
    }

    String typeId = typeInfo.getTypeInfo(value.getClass());
    JsonSerializer serializer = typeInfo.getSerializer(value.getClass());
    if (null == typeId || null == serializer) {
      throw ctx.traceError(
          value, "Cannot find external type info for class " + value.getClass(), writer);
    }

    serializer.serialize(writer, value, ctx, getParameters().setTypeInfo(typeInfo));
    writer.name(typeInfo.getPropertyName());
    writer.value(typeId);
  }
}
