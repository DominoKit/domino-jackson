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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import org.dominokit.jackson.benchmarks.browser.ProfileWorkloadPlan.ProfileWorkload;
import org.junit.Test;

public class ProfileWorkloadPlanTest {
  @Test
  public void plansExactlyOneWorkloadForEachOperationInSelectionOrder() {
    List<ProfileWorkload> workloads = ProfileWorkloadPlan.forSizes(Arrays.asList(10000, 1000));
    List<String> keys =
        workloads.stream()
            .map(
                workload ->
                    workload.getSize()
                        + ":"
                        + workload.getScenario()
                        + ":"
                        + workload.getOperation())
            .collect(Collectors.toList());

    List<String> expected = new ArrayList<>();
    for (int size : new int[] {10000, 1000}) {
      for (String scenario :
          Arrays.asList("numeric", "text-enum", "temporal", "containers", "nested", "mixed")) {
        expected.add(size + ":" + scenario + ":serialize");
        expected.add(size + ":" + scenario + ":deserialize");
      }
    }
    assertEquals(expected, keys);
  }

  @Test
  public void returnedWorkloadsCannotBeChanged() {
    List<ProfileWorkload> workloads = ProfileWorkloadPlan.forSizes(Arrays.asList(1000));
    assertThrows(UnsupportedOperationException.class, workloads::clear);
  }
}
