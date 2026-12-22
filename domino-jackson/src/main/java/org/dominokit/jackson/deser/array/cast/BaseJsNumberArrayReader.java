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
package org.dominokit.jackson.deser.array.cast;

import org.dominokit.jackson.exception.JsonDeserializationException;
import org.dominokit.jackson.stream.JsonReader;
import org.dominokit.jackson.stream.JsonToken;

/** The base implementation for reading a number array json */
public abstract class BaseJsNumberArrayReader {

  protected final double[] readDoubleArray(JsonReader reader) {
    DoubleBuffer values = new DoubleBuffer();
    reader.beginArray();
    while (JsonToken.END_ARRAY != reader.peek()) {
      rejectNullElement(reader);
      values.add(reader.nextDouble());
    }
    reader.endArray();
    return values.toArray();
  }

  protected final int[] readIntegerArray(JsonReader reader) {
    IntBuffer values = new IntBuffer();
    reader.beginArray();
    while (JsonToken.END_ARRAY != reader.peek()) {
      rejectNullElement(reader);
      values.add(reader.nextInt());
    }
    reader.endArray();
    return values.toArray();
  }

  protected final short[] readShortArray(JsonReader reader) {
    ShortBuffer values = new ShortBuffer();
    reader.beginArray();
    while (JsonToken.END_ARRAY != reader.peek()) {
      rejectNullElement(reader);
      values.add((short) reader.nextInt());
    }
    reader.endArray();
    return values.toArray();
  }

  private static void rejectNullElement(JsonReader reader) {
    if (JsonToken.NULL == reader.peek()) {
      reader.skipValue();
      throw new JsonDeserializationException(
          "Cannot deserialize null into a primitive numeric array");
    }
  }

  private static final class DoubleBuffer {
    private double[] values = new double[8];
    private int size;

    private void add(double value) {
      if (size == values.length) {
        double[] grown = new double[values.length * 2];
        System.arraycopy(values, 0, grown, 0, size);
        values = grown;
      }
      values[size++] = value;
    }

    private double[] toArray() {
      if (size == values.length) return values;
      double[] result = new double[size];
      System.arraycopy(values, 0, result, 0, size);
      return result;
    }
  }

  private static final class IntBuffer {
    private int[] values = new int[8];
    private int size;

    private void add(int value) {
      if (size == values.length) {
        int[] grown = new int[values.length * 2];
        System.arraycopy(values, 0, grown, 0, size);
        values = grown;
      }
      values[size++] = value;
    }

    private int[] toArray() {
      if (size == values.length) return values;
      int[] result = new int[size];
      System.arraycopy(values, 0, result, 0, size);
      return result;
    }
  }

  private static final class ShortBuffer {
    private short[] values = new short[8];
    private int size;

    private void add(short value) {
      if (size == values.length) {
        short[] grown = new short[values.length * 2];
        System.arraycopy(values, 0, grown, 0, size);
        values = grown;
      }
      values[size++] = value;
    }

    private short[] toArray() {
      if (size == values.length) return values;
      short[] result = new short[size];
      System.arraycopy(values, 0, result, 0, size);
      return result;
    }
  }
}
