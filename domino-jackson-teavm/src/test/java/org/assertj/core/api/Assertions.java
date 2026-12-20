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
package org.assertj.core.api;

import java.util.Objects;
import org.junit.Assert;

/** Browser-compatible implementation of the AssertJ operations used by the core runtime tests. */
public final class Assertions {
  private Assertions() {}

  public static ValueAssertion assertThat(Object actual) {
    return new ValueAssertion(actual);
  }

  public static final class ValueAssertion {
    private final Object actual;

    private ValueAssertion(Object actual) {
      this.actual = actual;
    }

    public void isEqualTo(Object expected) {
      if (!Objects.deepEquals(actual, expected)) {
        Assert.fail("Expected <" + expected + "> but was <" + actual + ">");
      }
    }

    public void isNull() {
      Assert.assertNull(actual);
    }

    public void isTrue() {
      Assert.assertEquals(Boolean.TRUE, actual);
    }

    public void isFalse() {
      Assert.assertEquals(Boolean.FALSE, actual);
    }
  }
}
