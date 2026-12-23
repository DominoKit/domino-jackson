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
package org.dominokit.jackson.benchmarks.model;

import static org.junit.Assert.*;

import java.util.List;
import org.junit.Test;

public class BenchmarkDataFactoryTest {
  @Test
  public void buildsIssue67DatasetWith4400HomesAndManyNumericFields() {
    Issue67Results result = BenchmarkDataFactory.issue67Results(4400);
    assertEquals(4400, result.homes.size());
    assertTrue(result.success);
    assertTrue(result.homes.get(0).id > Integer.MAX_VALUE);
    assertEquals(4, result.homes.get(0).features.length);
    assertTrue(result.homes.get(0).description.length() >= 1527);
    assertTrue(
        Math.abs(BenchmarkMappers_Issue67MapperImpl.INSTANCE.write(result).length() - 8_518_427)
            < 1024);
  }

  @Test
  public void buildsLargerIssue67FixtureForStressRuns() {
    Issue67Results result = BenchmarkDataFactory.issue67Results(10000);
    assertEquals(10000, result.homes.size());
    assertEquals(9_000_009_999L, result.homes.get(9999).id);
    assertTrue(result.homes.get(9999).description.endsWith("Listing 9999"));
  }

  @Test
  public void buildsMaximumIssue67StressFixture() {
    Issue67Results result = BenchmarkDataFactory.issue67Results(20000);
    assertEquals(20000, result.homes.size());
    assertEquals(9_000_019_999L, result.homes.get(19999).id);
    assertTrue(result.homes.get(19999).description.endsWith("Listing 19999"));
  }

  @Test
  public void stringEdgePayloadRoundTripsEscapesUnicodeEmptyNullAndLongStrings() {
    List<TextEnumBenchmarkBean> input = BenchmarkDataFactory.stringEdgeBeans(60, 7);
    String json = BenchmarkMappers_TextEnumMapperImpl.INSTANCE.write(input);
    List<TextEnumBenchmarkBean> decoded = BenchmarkMappers_TextEnumMapperImpl.INSTANCE.read(json);

    assertEquals(input.size(), decoded.size());
    assertTrue(json.contains("\\\\"));
    assertTrue(json.contains("\\t\\n\\r\\b\\f"));
    assertTrue(json.contains("\u2603"));
    assertTrue(decoded.stream().anyMatch(bean -> bean.text.isEmpty()));
    assertTrue(decoded.stream().anyMatch(bean -> bean.text.length() > 500));
    for (int i = 0; i < input.size(); i++) {
      assertEquals("text at " + i, input.get(i).text, decoded.get(i).text);
      assertEquals("description at " + i, input.get(i).description, decoded.get(i).description);
      assertArrayEquals("tags at " + i, input.get(i).tags, decoded.get(i).tags);
      assertEquals("enum at " + i, input.get(i).state, decoded.get(i).state);
    }
  }

  @Test
  public void mixedBeansArePopulatedAndRepeatableForSameSeed() {
    List<LargeBenchmarkBean> first = BenchmarkDataFactory.mixedBeans(12, 42L);
    List<LargeBenchmarkBean> second = BenchmarkDataFactory.mixedBeans(12, 42L);
    assertEquals(12, first.size());
    assertEquals(first.get(0).text, second.get(0).text);
    assertEquals(first.get(0).intValue, second.get(0).intValue);
    assertNotNull(first.get(0).bigInteger);
    assertNotNull(first.get(0).bigDecimal);
    assertNotNull(first.get(0).date);
    assertNotNull(first.get(0).numbers);
    assertNotNull(first.get(0).values);
    assertNotNull(first.get(0).attributes);
    assertNotNull(first.get(0).nested);
    assertNotNull(first.get(0).state);
  }
}
