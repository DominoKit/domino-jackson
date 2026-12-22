/*
 * Copyright © 2026 Dominokit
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
package org.dominokit.jackson.client.deser.array;

import org.dominokit.jackson.JsonDeserializationContext;
import org.dominokit.jackson.JsonDeserializer;
import org.dominokit.jackson.client.JacksonTestCase;
import org.dominokit.jackson.deser.array.cast.PrimitiveDoubleArrayJsonDeserializer;
import org.dominokit.jackson.deser.array.cast.PrimitiveIntegerArrayJsonDeserializer;
import org.dominokit.jackson.deser.array.cast.PrimitiveShortArrayJsonDeserializer;

/** Browser tests for primitive numeric arrays. */
public class PrimitiveNumericArrayJsonDeserializerTest extends JacksonTestCase {

  public void testDoubleArrayReadsFractionalAndExponentValues() {
    double[] actual =
        read(
            PrimitiveDoubleArrayJsonDeserializer.getInstance(),
            "[-100,-0.5365623643346,0,0.5365623643346,1.25e2]");
    double[] expected = {-100, -0.5365623643346, 0, 0.5365623643346, 125};

    assertEquals(expected.length, actual.length);
    for (int i = 0; i < expected.length; i++) {
      assertEquals(expected[i], actual[i], 0.00000000000001);
    }
  }

  public void testEmptyPrimitiveNumericArrays() {
    assertEquals(0, read(PrimitiveDoubleArrayJsonDeserializer.getInstance(), "[]").length);
    assertEquals(0, read(PrimitiveIntegerArrayJsonDeserializer.getInstance(), "[]").length);
    assertEquals(0, read(PrimitiveShortArrayJsonDeserializer.getInstance(), "[]").length);
  }

  public void testPrimitiveNumericArraysGrowPastInitialBufferCapacity() {
    double[] doubles =
        read(PrimitiveDoubleArrayJsonDeserializer.getInstance(), "[0,1,2,3,4,5,6,7,8,9]");
    int[] integers =
        read(PrimitiveIntegerArrayJsonDeserializer.getInstance(), "[0,1,2,3,4,5,6,7,8,9]");
    short[] shorts =
        read(PrimitiveShortArrayJsonDeserializer.getInstance(), "[0,1,2,3,4,5,6,7,8,9]");

    assertEquals(10, doubles.length);
    assertEquals(10, integers.length);
    assertEquals(10, shorts.length);
    for (int i = 0; i < 10; i++) {
      assertEquals(i, doubles[i], 0.0);
      assertEquals(i, integers[i]);
      assertEquals((short) i, shorts[i]);
    }
  }

  public void testIntegerArrayReadsExactIntBoundaries() {
    int[] actual =
        read(
            PrimitiveIntegerArrayJsonDeserializer.getInstance(), "[-2147483648,-1,0,1,2147483647]");
    int[] expected = {Integer.MIN_VALUE, -1, 0, 1, Integer.MAX_VALUE};

    assertEquals(expected.length, actual.length);
    for (int i = 0; i < expected.length; i++) {
      assertEquals(expected[i], actual[i]);
    }
  }

  public void testShortArrayReadsShortBoundaries() {
    short[] actual =
        read(PrimitiveShortArrayJsonDeserializer.getInstance(), "[-32768,-1,0,1,32767]");
    short[] expected = {Short.MIN_VALUE, -1, 0, 1, Short.MAX_VALUE};

    assertEquals(expected.length, actual.length);
    for (int i = 0; i < expected.length; i++) {
      assertEquals(expected[i], actual[i]);
    }
  }

  public void testShortArrayPreservesExistingNarrowingBehavior() {
    short[] actual = read(PrimitiveShortArrayJsonDeserializer.getInstance(), "[32768,-32769]");

    assertEquals(Short.MIN_VALUE, actual[0]);
    assertEquals(Short.MAX_VALUE, actual[1]);
  }

  public void testIntegerArrayRejectsFractionalValues() {
    assertInvalid(PrimitiveIntegerArrayJsonDeserializer.getInstance(), "[1,1.5]");
  }

  public void testIntegerArrayRejectsValuesOutsideIntRange() {
    assertInvalid(PrimitiveIntegerArrayJsonDeserializer.getInstance(), "[2147483648]");
  }

  public void testNumericArraysRejectNullElementsWithoutClassCastException() {
    assertInvalid(PrimitiveDoubleArrayJsonDeserializer.getInstance(), "[1,null,2]");
    assertInvalid(PrimitiveIntegerArrayJsonDeserializer.getInstance(), "[1,null,2]");
    assertInvalid(PrimitiveShortArrayJsonDeserializer.getInstance(), "[1,null,2]");
  }

  private <T> T read(JsonDeserializer<T> deserializer, String json) {
    JsonDeserializationContext context = newDefaultDeserializationContext();
    return deserializer.deserialize(context.newJsonReader(json), context);
  }

  private <T> void assertInvalid(JsonDeserializer<T> deserializer, String json) {
    try {
      read(deserializer, json);
      fail("Expected invalid numeric array input to fail: " + json);
    } catch (ClassCastException e) {
      fail("Numeric array input must not fail with ClassCastException: " + json);
    } catch (RuntimeException expected) {
      // Invalid values should be rejected by normal deserialization validation.
    }
  }
}
