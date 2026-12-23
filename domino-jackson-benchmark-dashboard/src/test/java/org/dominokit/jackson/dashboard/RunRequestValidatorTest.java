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

package org.dominokit.jackson.dashboard;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;

public class RunRequestValidatorTest {
  @Test
  public void acceptsBothModeWithExplicitSettings() {
    RunRequest request = RunRequestValidator.validate("BOTH", List.of(10000, 1000), 3, 5);

    assertEquals(RunMode.BOTH, request.getMode());
    assertEquals(List.of(10000, 1000), request.getSizes());
    assertEquals(3, request.getWarmups());
    assertEquals(5, request.getIterations());
  }

  @Test
  public void acceptsJvmModeAtMinimumCounts() {
    RunRequest request = RunRequestValidator.validate("JVM", List.of(1000), 1, 1);

    assertEquals(RunMode.JVM, request.getMode());
    assertEquals(List.of(1000), request.getSizes());
    assertEquals(1, request.getWarmups());
    assertEquals(1, request.getIterations());
  }

  @Test
  public void acceptsGwtModeAtMaximumCounts() {
    RunRequest request = RunRequestValidator.validate("GWT", List.of(10000), 10, 20);

    assertEquals(RunMode.GWT, request.getMode());
    assertEquals(List.of(10000), request.getSizes());
    assertEquals(10, request.getWarmups());
    assertEquals(20, request.getIterations());
  }

  @Test
  public void acceptsIssue67HomeCount() {
    assertEquals(
        List.of(4400), RunRequestValidator.validate("GWT", List.of(4400), 1, 1).getSizes());
  }

  @Test
  public void acceptsLargeStressSize() {
    assertEquals(
        List.of(20000), RunRequestValidator.validate("GWT", List.of(20000), 1, 1).getSizes());
  }

  @Test
  public void defaultsToBothSizesWhenSizesAreOmitted() {
    assertEquals(List.of(1000, 10000), RunRequestValidator.validate("BOTH", null, 1, 1).getSizes());
  }

  @Test
  public void defaultsToBothSizesWhenSizesAreEmpty() {
    assertEquals(
        List.of(1000, 10000), RunRequestValidator.validate("BOTH", List.of(), 1, 1).getSizes());
  }

  @Test
  public void rejectsUnknownOrMissingModes() {
    for (String mode : Arrays.asList("OTHER", "jvm", " JVM ", "", null)) {
      assertThrows(
          IllegalArgumentException.class, () -> RunRequestValidator.validate(mode, null, 1, 1));
    }
  }

  @Test
  public void rejectsUnsupportedOrNullSizes() {
    for (Integer size : Arrays.asList(0, 999, 1001, 4401, 9999, 10001, null)) {
      assertThrows(
          IllegalArgumentException.class,
          () -> RunRequestValidator.validate("BOTH", Arrays.asList(1000, size), 1, 1));
    }
  }

  @Test
  public void rejectsWarmupsOutsideInclusiveRange() {
    for (int warmups : List.of(-1, 0, 11)) {
      assertThrows(
          IllegalArgumentException.class,
          () -> RunRequestValidator.validate("BOTH", null, warmups, 1));
    }
  }

  @Test
  public void rejectsIterationsOutsideInclusiveRange() {
    for (int iterations : List.of(-1, 0, 21)) {
      assertThrows(
          IllegalArgumentException.class,
          () -> RunRequestValidator.validate("BOTH", null, 1, iterations));
    }
  }

  @Test
  public void preservesValidatedSizesWhenCallerChangesItsList() {
    List<Integer> sizes = new ArrayList<>(List.of(1000));

    RunRequest request = RunRequestValidator.validate("BOTH", sizes, 1, 1);
    sizes.set(0, 2000);

    assertEquals(List.of(1000), request.getSizes());
    assertThrows(UnsupportedOperationException.class, () -> request.getSizes().add(2000));
  }
}
