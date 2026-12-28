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

import org.dominokit.jackson.JsonSerializationContext;
import org.dominokit.jackson.JsonSerializer;
import org.dominokit.jackson.JsonSerializerParameters;
import org.dominokit.jackson.stream.JsonWriter;

/**
 * Serializer of a property annotated with {@code @JsonSerialize(as = ...)}: writes the value with
 * the properties of the {@code as} bean type only (see {@link
 * AbstractBeanJsonSerializer#serializeAsThisType}).
 *
 * @param <T> the {@code as} bean type
 */
public class AsTypeJsonSerializer<T> extends JsonSerializer<T> {

  /**
   * Creates a serializer that writes values as the type of the given bean serializer.
   *
   * @param serializer the generated serializer of the {@code as} type
   * @param <T> the {@code as} bean type
   * @return a new {@link AsTypeJsonSerializer}
   */
  public static <T> AsTypeJsonSerializer<T> newInstance(AbstractBeanJsonSerializer<T> serializer) {
    return new AsTypeJsonSerializer<>(serializer);
  }

  private final AbstractBeanJsonSerializer<T> serializer;

  private AsTypeJsonSerializer(AbstractBeanJsonSerializer<T> serializer) {
    this.serializer = serializer;
  }

  /** {@inheritDoc} */
  @Override
  protected void doSerialize(
      JsonWriter writer, T value, JsonSerializationContext ctx, JsonSerializerParameters params) {
    serializer.serializeAsThisType(writer, value, ctx, params);
  }
}
