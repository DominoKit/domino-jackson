package org.dominokit.jackson.benchmarks.model;

import static org.junit.Assert.*;
import java.util.List;
import org.junit.Test;

public class BenchmarkDataFactoryTest {
  @Test public void mixedBeansArePopulatedAndRepeatableForSameSeed() {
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
