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

import java.util.ArrayList;
import java.util.List;

/** Validates the dashboard settings before a benchmark run is created. */
public final class RunRequestValidator {
  private static final List<Integer> DEFAULT_SIZES = List.of(1000, 10000);
  private static final List<Integer> SUPPORTED_SIZES = List.of(1000, 4400, 10000, 20000);

  private RunRequestValidator() {}

  /**
   * Creates a validated request, using both supported sizes when sizes are omitted or empty.
   *
   * @param mode the exact name of a {@link RunMode}
   * @param sizes the requested input sizes, each 1000, 4400, 10000, or 20000
   * @param warmups the number of warmup iterations, from 1 through 10
   * @param iterations the number of measured iterations, from 1 through 20
   * @return the validated run settings
   * @throws IllegalArgumentException if a setting is unsupported
   */
  public static RunRequest validate(String mode, List<Integer> sizes, int warmups, int iterations) {
    if (mode == null) {
      throw new IllegalArgumentException("mode is required");
    }

    RunMode runMode;
    try {
      runMode = RunMode.valueOf(mode);
    } catch (IllegalArgumentException exception) {
      throw new IllegalArgumentException("mode must be BOTH, JVM, or GWT", exception);
    }

    if (warmups < 1 || warmups > 10) {
      throw new IllegalArgumentException("warmups must be between 1 and 10");
    }
    if (iterations < 1 || iterations > 20) {
      throw new IllegalArgumentException("iterations must be between 1 and 20");
    }

    List<Integer> runSizes =
        sizes == null || sizes.isEmpty() ? DEFAULT_SIZES : new ArrayList<>(sizes);
    for (Integer size : runSizes) {
      if (size == null || !SUPPORTED_SIZES.contains(size)) {
        throw new IllegalArgumentException("sizes must contain only 1000, 4400, 10000, or 20000");
      }
    }

    return new RunRequest(runMode, runSizes, warmups, iterations);
  }
}
