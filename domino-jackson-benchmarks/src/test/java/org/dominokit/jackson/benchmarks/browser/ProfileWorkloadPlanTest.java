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
          Arrays.asList(
              "numeric", "text-enum", "string-edge", "temporal", "containers", "nested", "mixed")) {
        expected.add(size + ":" + scenario + ":serialize");
        expected.add(size + ":" + scenario + ":deserialize");
      }
      if (size == 10000) {
        expected.add(size + ":issue-67-dataset:serialize");
        expected.add(size + ":issue-67-dataset:deserialize");
        expected.add(size + ":issue-67-jsonparser-tree-parse:deserialize");
      }
    }
    assertEquals(expected, keys);
  }

  @Test
  public void returnedWorkloadsCannotBeChanged() {
    List<ProfileWorkload> workloads = ProfileWorkloadPlan.forSizes(Arrays.asList(1000));
    assertThrows(UnsupportedOperationException.class, workloads::clear);
  }

  @Test
  public void includesIssue67WorkloadOnlyForTheReportedHomeCount() {
    List<ProfileWorkload> workloads = ProfileWorkloadPlan.forSizes(Arrays.asList(4400));
    List<String> issue67Keys =
        workloads.stream()
            .filter(workload -> workload.getScenario().startsWith("issue-67-"))
            .map(workload -> workload.getSize() + ":" + workload.getOperation())
            .collect(Collectors.toList());
    assertEquals(
        Arrays.asList("4400:serialize", "4400:deserialize", "4400:deserialize"), issue67Keys);
  }

  @Test
  public void includesIssue67WorkloadForLargeStressSize() {
    List<ProfileWorkload> workloads = ProfileWorkloadPlan.forSizes(Arrays.asList(10000));
    List<String> issue67Keys =
        workloads.stream()
            .filter(workload -> workload.getScenario().startsWith("issue-67-"))
            .map(workload -> workload.getSize() + ":" + workload.getOperation())
            .collect(Collectors.toList());
    assertEquals(
        Arrays.asList("10000:serialize", "10000:deserialize", "10000:deserialize"), issue67Keys);
  }

  @Test
  public void includesIssue67WorkloadForMaximumStressSize() {
    List<ProfileWorkload> workloads = ProfileWorkloadPlan.forSizes(Arrays.asList(20000));
    assertEquals(3, workloads.size());
    assertEquals(
        3,
        workloads.stream()
            .filter(workload -> workload.getScenario().startsWith("issue-67-"))
            .count());
  }
}
