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

import java.util.List;

/** Validated settings for one benchmark run. */
public final class RunRequest {
  private final RunMode mode;
  private final List<Integer> sizes;
  private final int warmups;
  private final int iterations;

  RunRequest(RunMode mode, List<Integer> sizes, int warmups, int iterations) {
    this.mode = mode;
    this.sizes = List.copyOf(sizes);
    this.warmups = warmups;
    this.iterations = iterations;
  }

  /**
   * @return the environments selected for this run
   */
  public RunMode getMode() {
    return mode;
  }

  /**
   * @return the unmodifiable list of selected input sizes in request order
   */
  public List<Integer> getSizes() {
    return sizes;
  }

  /**
   * @return the number of warmup iterations
   */
  public int getWarmups() {
    return warmups;
  }

  /**
   * @return the number of measured iterations
   */
  public int getIterations() {
    return iterations;
  }
}
