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
package org.dominokit.jackson.stream.impl;

import org.dominokit.jackson.stream.Stack;

/**
 * A wrapper for an Integer Stack implementation that works in the browser. for the JVM
 * implementation please check {@link DefaultIntegerStack}
 */
public class JsIntegerStack implements Stack<Integer> {

  private static final int INITIAL_CAPACITY = 8;

  private int[] stack = new int[INITIAL_CAPACITY];
  private int size;

  /** {@inheritDoc} */
  @Override
  public Integer pop() {
    return stack[--size];
  }

  /** {@inheritDoc} */
  @Override
  public void push(Integer value) {
    ensureCapacity(size + 1);
    stack[size++] = value;
  }

  /** {@inheritDoc} */
  @Override
  public void replaceTop(Integer newTop) {
    if (size == 0) {
      push(newTop);
    } else {
      stack[size - 1] = newTop;
    }
  }

  /** {@inheritDoc} */
  @Override
  public void insertFirst(Integer value) {
    ensureCapacity(size + 1);
    for (int i = size; i > 0; i--) {
      stack[i] = stack[i - 1];
    }
    stack[0] = value;
    size++;
  }

  /** {@inheritDoc} */
  @Override
  public Integer peek() {
    return stack[size - 1];
  }

  /** {@inheritDoc} */
  @Override
  public int size() {
    return size;
  }

  /** {@inheritDoc} */
  @Override
  public void clear() {
    size = 0;
  }

  private void ensureCapacity(int capacity) {
    if (capacity <= stack.length) {
      return;
    }
    int[] grown = new int[Math.max(capacity, stack.length * 2)];
    for (int i = 0; i < size; i++) {
      grown[i] = stack[i];
    }
    stack = grown;
  }
}
