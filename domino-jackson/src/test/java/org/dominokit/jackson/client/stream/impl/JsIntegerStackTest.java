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
package org.dominokit.jackson.client.stream.impl;

import org.dominokit.jackson.client.JacksonTestCase;
import org.dominokit.jackson.stream.impl.JsIntegerStack;

public class JsIntegerStackTest extends JacksonTestCase {

  public void testPeekAndReplaceTopKeepStackSizeAndEarlierValues() {
    JsIntegerStack stack = new JsIntegerStack();
    stack.push(10);
    stack.push(20);

    assertEquals(Integer.valueOf(20), stack.peek());
    assertEquals(2, stack.size());

    stack.replaceTop(30);

    assertEquals(2, stack.size());
    assertEquals(Integer.valueOf(30), stack.peek());
    assertEquals(Integer.valueOf(30), stack.pop());
    assertEquals(Integer.valueOf(10), stack.pop());
    assertEquals(0, stack.size());
  }

  public void testReplaceTopRepeatedlyAtSingleElementDepth() {
    JsIntegerStack stack = new JsIntegerStack();
    stack.push(-1);

    for (int value = 0; value < 128; value++) {
      stack.replaceTop(value);
      assertEquals(1, stack.size());
      assertEquals(Integer.valueOf(value), stack.peek());
    }

    assertEquals(Integer.valueOf(127), stack.pop());
  }

  public void testInsertFirstRemainsBelowPushedValues() {
    JsIntegerStack stack = new JsIntegerStack();
    stack.insertFirst(1);
    stack.push(2);
    stack.push(3);

    assertEquals(3, stack.size());
    assertEquals(Integer.valueOf(3), stack.peek());
    assertEquals(Integer.valueOf(3), stack.pop());
    assertEquals(Integer.valueOf(2), stack.pop());
    assertEquals(Integer.valueOf(1), stack.pop());
  }

  public void testClearAllowsStackToBeReused() {
    JsIntegerStack stack = new JsIntegerStack();
    stack.push(1);
    stack.push(2);
    stack.clear();

    assertEquals(0, stack.size());
    stack.push(7);
    assertEquals(1, stack.size());
    assertEquals(Integer.valueOf(7), stack.peek());
  }

  public void testStackGrowsAndInsertFirstShiftsExistingValues() {
    JsIntegerStack stack = new JsIntegerStack();
    for (int value = 0; value < 257; value++) {
      stack.push(value - 128);
    }

    stack.insertFirst(1000);
    assertEquals(258, stack.size());
    assertEquals(Integer.valueOf(128), stack.peek());

    for (int value = 256; value >= 0; value--) {
      assertEquals(Integer.valueOf(value - 128), stack.pop());
    }
    assertEquals(Integer.valueOf(1000), stack.pop());
    assertEquals(0, stack.size());
  }
}
