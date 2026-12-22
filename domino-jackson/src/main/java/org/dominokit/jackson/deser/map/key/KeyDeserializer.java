/*
 * Copyright 2013 Nicolas Morel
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

package org.dominokit.jackson.deser.map.key;

import com.fasterxml.jackson.databind.DeserializationContext;
import java.io.IOException;
import org.dominokit.jackson.DefaultJsonDeserializationContext;
import org.dominokit.jackson.JsonDeserializationContext;
import org.dominokit.jackson.exception.JsonDeserializationException;

/**
 * Base class for all the key deserializer. It handles null values and exceptions. The rest is
 * delegated to implementations.
 */
public abstract class KeyDeserializer<T> extends com.fasterxml.jackson.databind.KeyDeserializer {

  /**
   * Jackson Databind adapter for this Domino key deserializer. Domino's annotation processor calls
   * {@link #deserialize(String, JsonDeserializationContext)} directly; this method also lets the
   * class be selected with Jackson's standard {@code @JsonDeserialize(keyUsing = ...)} annotation.
   */
  @Override
  public T deserializeKey(String key, DeserializationContext context) throws IOException {
    return deserialize(key, DefaultJsonDeserializationContext.builder().build());
  }

  /**
   * Deserializes a key into an object.
   *
   * @param key key to deserialize
   * @param ctx Context for the full deserialization process
   * @return the deserialized object
   * @throws org.dominokit.jackson.exception.JsonDeserializationException if an error occurs during
   *     the deserialization
   */
  public T deserialize(String key, JsonDeserializationContext ctx)
      throws JsonDeserializationException {
    if (null == key) {
      return null;
    }
    return doDeserialize(key, ctx);
  }

  /**
   * Deserializes a non-null key into an object.
   *
   * @param key a {@link String} key to deserialize
   * @param ctx a {@link JsonDeserializationContext} Context for the full deserialization process
   * @return the deserialized object
   */
  protected abstract T doDeserialize(String key, JsonDeserializationContext ctx);
}
