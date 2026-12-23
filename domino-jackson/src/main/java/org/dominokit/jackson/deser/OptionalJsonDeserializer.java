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
package org.dominokit.jackson.deser;

import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.OptionalLong;
import org.dominokit.jackson.JsonDeserializationContext;
import org.dominokit.jackson.JsonDeserializer;
import org.dominokit.jackson.JsonDeserializerParameters;
import org.dominokit.jackson.stream.JsonReader;

/** Deserializes JSON values into {@link Optional} values. */
public final class OptionalJsonDeserializer<T> extends JsonDeserializer<Optional<T>> {

  private final JsonDeserializer<T> deserializer;

  private OptionalJsonDeserializer(JsonDeserializer<T> deserializer) {
    if (deserializer == null) {
      throw new IllegalArgumentException("deserializer cannot be null");
    }
    this.deserializer = deserializer;
  }

  /** Creates a deserializer that delegates contained values to {@code deserializer}. */
  public static <T> OptionalJsonDeserializer<T> newInstance(JsonDeserializer<T> deserializer) {
    return new OptionalJsonDeserializer<>(deserializer);
  }

  @Override
  protected Optional<T> deserializeNullValue(
      JsonReader reader, JsonDeserializationContext ctx, JsonDeserializerParameters params) {
    reader.skipValue();
    return Optional.empty();
  }

  @Override
  public Optional<T> doDeserialize(
      JsonReader reader, JsonDeserializationContext ctx, JsonDeserializerParameters params) {
    return Optional.ofNullable(deserializer.deserialize(reader, ctx, params));
  }

  /** Deserializes JSON values into {@link OptionalInt}. */
  public static final class OptionalIntJsonDeserializer extends JsonDeserializer<OptionalInt> {
    private final JsonDeserializer<Integer> deserializer;

    private OptionalIntJsonDeserializer(JsonDeserializer<Integer> deserializer) {
      if (deserializer == null) {
        throw new IllegalArgumentException("deserializer cannot be null");
      }
      this.deserializer = deserializer;
    }

    public static OptionalIntJsonDeserializer newInstance(JsonDeserializer<Integer> deserializer) {
      return new OptionalIntJsonDeserializer(deserializer);
    }

    @Override
    protected OptionalInt deserializeNullValue(
        JsonReader reader, JsonDeserializationContext ctx, JsonDeserializerParameters params) {
      reader.skipValue();
      return OptionalInt.empty();
    }

    @Override
    public OptionalInt doDeserialize(
        JsonReader reader, JsonDeserializationContext ctx, JsonDeserializerParameters params) {
      Integer value = deserializer.deserialize(reader, ctx, params);
      return value == null ? OptionalInt.empty() : OptionalInt.of(value);
    }
  }

  /** Deserializes JSON values into {@link OptionalLong}. */
  public static final class OptionalLongJsonDeserializer extends JsonDeserializer<OptionalLong> {
    private final JsonDeserializer<Long> deserializer;

    private OptionalLongJsonDeserializer(JsonDeserializer<Long> deserializer) {
      if (deserializer == null) {
        throw new IllegalArgumentException("deserializer cannot be null");
      }
      this.deserializer = deserializer;
    }

    public static OptionalLongJsonDeserializer newInstance(JsonDeserializer<Long> deserializer) {
      return new OptionalLongJsonDeserializer(deserializer);
    }

    @Override
    protected OptionalLong deserializeNullValue(
        JsonReader reader, JsonDeserializationContext ctx, JsonDeserializerParameters params) {
      reader.skipValue();
      return OptionalLong.empty();
    }

    @Override
    public OptionalLong doDeserialize(
        JsonReader reader, JsonDeserializationContext ctx, JsonDeserializerParameters params) {
      Long value = deserializer.deserialize(reader, ctx, params);
      return value == null ? OptionalLong.empty() : OptionalLong.of(value);
    }
  }

  /** Deserializes JSON values into {@link OptionalDouble}. */
  public static final class OptionalDoubleJsonDeserializer
      extends JsonDeserializer<OptionalDouble> {
    private final JsonDeserializer<Double> deserializer;

    private OptionalDoubleJsonDeserializer(JsonDeserializer<Double> deserializer) {
      if (deserializer == null) {
        throw new IllegalArgumentException("deserializer cannot be null");
      }
      this.deserializer = deserializer;
    }

    public static OptionalDoubleJsonDeserializer newInstance(
        JsonDeserializer<Double> deserializer) {
      return new OptionalDoubleJsonDeserializer(deserializer);
    }

    @Override
    protected OptionalDouble deserializeNullValue(
        JsonReader reader, JsonDeserializationContext ctx, JsonDeserializerParameters params) {
      reader.skipValue();
      return OptionalDouble.empty();
    }

    @Override
    public OptionalDouble doDeserialize(
        JsonReader reader, JsonDeserializationContext ctx, JsonDeserializerParameters params) {
      Double value = deserializer.deserialize(reader, ctx, params);
      return value == null ? OptionalDouble.empty() : OptionalDouble.of(value);
    }
  }
}
