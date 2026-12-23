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
package org.dominokit.jackson.ser;

import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.OptionalLong;
import org.dominokit.jackson.JsonSerializationContext;
import org.dominokit.jackson.JsonSerializer;
import org.dominokit.jackson.JsonSerializerParameters;
import org.dominokit.jackson.stream.JsonWriter;

/** Serializes an {@link Optional} as its contained value. */
public final class OptionalJsonSerializer<T> extends JsonSerializer<Optional<T>> {

  private final JsonSerializer<T> serializer;

  private OptionalJsonSerializer(JsonSerializer<T> serializer) {
    if (serializer == null) {
      throw new IllegalArgumentException("serializer cannot be null");
    }
    this.serializer = serializer;
  }

  /** Creates a serializer that delegates present values to {@code serializer}. */
  public static <T> OptionalJsonSerializer<T> newInstance(JsonSerializer<T> serializer) {
    return new OptionalJsonSerializer<>(serializer);
  }

  @Override
  protected boolean isEmpty(Optional<T> value) {
    return value == null || !value.isPresent();
  }

  @Override
  protected boolean isAbsent(Optional<T> value) {
    return isEmpty(value);
  }

  @Override
  public void doSerialize(
      JsonWriter writer,
      Optional<T> value,
      JsonSerializationContext ctx,
      JsonSerializerParameters params) {
    if (value.isPresent()) {
      serializer.serialize(writer, value.get(), ctx, params);
    } else {
      writer.nullValue();
    }
  }

  /** Serializes an {@link OptionalInt} as its contained integer. */
  public static final class OptionalIntJsonSerializer extends JsonSerializer<OptionalInt> {
    private final JsonSerializer<Integer> serializer;

    private OptionalIntJsonSerializer(JsonSerializer<Integer> serializer) {
      if (serializer == null) {
        throw new IllegalArgumentException("serializer cannot be null");
      }
      this.serializer = serializer;
    }

    public static OptionalIntJsonSerializer newInstance(JsonSerializer<Integer> serializer) {
      return new OptionalIntJsonSerializer(serializer);
    }

    @Override
    protected boolean isEmpty(OptionalInt value) {
      return value == null || !value.isPresent();
    }

    @Override
    protected boolean isAbsent(OptionalInt value) {
      return isEmpty(value);
    }

    @Override
    public void doSerialize(
        JsonWriter writer,
        OptionalInt value,
        JsonSerializationContext ctx,
        JsonSerializerParameters params) {
      if (value.isPresent()) {
        serializer.serialize(writer, value.getAsInt(), ctx, params);
      } else {
        writer.nullValue();
      }
    }
  }

  /** Serializes an {@link OptionalLong} as its contained long. */
  public static final class OptionalLongJsonSerializer extends JsonSerializer<OptionalLong> {
    private final JsonSerializer<Long> serializer;

    private OptionalLongJsonSerializer(JsonSerializer<Long> serializer) {
      if (serializer == null) {
        throw new IllegalArgumentException("serializer cannot be null");
      }
      this.serializer = serializer;
    }

    public static OptionalLongJsonSerializer newInstance(JsonSerializer<Long> serializer) {
      return new OptionalLongJsonSerializer(serializer);
    }

    @Override
    protected boolean isEmpty(OptionalLong value) {
      return value == null || !value.isPresent();
    }

    @Override
    protected boolean isAbsent(OptionalLong value) {
      return isEmpty(value);
    }

    @Override
    public void doSerialize(
        JsonWriter writer,
        OptionalLong value,
        JsonSerializationContext ctx,
        JsonSerializerParameters params) {
      if (value.isPresent()) {
        serializer.serialize(writer, value.getAsLong(), ctx, params);
      } else {
        writer.nullValue();
      }
    }
  }

  /** Serializes an {@link OptionalDouble} as its contained double. */
  public static final class OptionalDoubleJsonSerializer extends JsonSerializer<OptionalDouble> {
    private final JsonSerializer<Double> serializer;

    private OptionalDoubleJsonSerializer(JsonSerializer<Double> serializer) {
      if (serializer == null) {
        throw new IllegalArgumentException("serializer cannot be null");
      }
      this.serializer = serializer;
    }

    public static OptionalDoubleJsonSerializer newInstance(JsonSerializer<Double> serializer) {
      return new OptionalDoubleJsonSerializer(serializer);
    }

    @Override
    protected boolean isEmpty(OptionalDouble value) {
      return value == null || !value.isPresent();
    }

    @Override
    protected boolean isAbsent(OptionalDouble value) {
      return isEmpty(value);
    }

    @Override
    public void doSerialize(
        JsonWriter writer,
        OptionalDouble value,
        JsonSerializationContext ctx,
        JsonSerializerParameters params) {
      if (value.isPresent()) {
        serializer.serialize(writer, value.getAsDouble(), ctx, params);
      } else {
        writer.nullValue();
      }
    }
  }
}
