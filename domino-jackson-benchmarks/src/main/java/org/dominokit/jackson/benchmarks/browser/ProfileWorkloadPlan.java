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

package org.dominokit.jackson.benchmarks.browser;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Ordered browser profiling operations for the selected list sizes. */
final class ProfileWorkloadPlan {
  static final String SERIALIZE = "serialize";
  static final String DESERIALIZE = "deserialize";

  private static final String[] SCENARIOS = {
    "numeric", "text-enum", "string-edge", "temporal", "containers", "nested", "mixed"
  };

  private ProfileWorkloadPlan() {}

  static List<ProfileWorkload> forSizes(List<Integer> sizes) {
    List<ProfileWorkload> workloads = new ArrayList<>();
    for (int size : sizes) {
      if (size != 20000) {
        for (String scenario : SCENARIOS) {
          workloads.add(new ProfileWorkload(size, scenario, SERIALIZE));
          workloads.add(new ProfileWorkload(size, scenario, DESERIALIZE));
        }
      }
      if (size == 4400 || size == 10000 || size == 20000) {
        workloads.add(new ProfileWorkload(size, "issue-67-dataset", SERIALIZE));
        workloads.add(new ProfileWorkload(size, "issue-67-dataset", DESERIALIZE));
        workloads.add(new ProfileWorkload(size, "issue-67-jsonparser-tree-parse", DESERIALIZE));
      }
    }
    return Collections.unmodifiableList(workloads);
  }

  static final class ProfileWorkload {
    private final int size;
    private final String scenario;
    private final String operation;

    private ProfileWorkload(int size, String scenario, String operation) {
      this.size = size;
      this.scenario = scenario;
      this.operation = operation;
    }

    int getSize() {
      return size;
    }

    String getScenario() {
      return scenario;
    }

    String getOperation() {
      return operation;
    }
  }
}
