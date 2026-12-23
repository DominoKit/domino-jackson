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

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Random;

/** Builds deterministic, populated benchmark fixtures outside measured operations. */
public final class BenchmarkDataFactory {
  private static final String ISSUE_67_DESCRIPTION =
      "A spacious home with a bright living area, updated kitchen, established landscaping, "
          + "nearby schools, local shops, public transit, and convenient access to parks. ";
  private static final String[] STRING_EDGE_VALUES = {
    "",
    "plain text",
    "quote: \"",
    "backslash: \\",
    "controls: \t\n\r\b\f",
    "Unicode: café € \u2603 \uD83D\uDE80"
  };
  private static final String LONG_PLAIN_TEXT = longPlainText();

  private BenchmarkDataFactory() {}

  public static List<NumericBenchmarkBean> numericBeans(int size, long seed) {
    Random random = new Random(seed);
    List<NumericBenchmarkBean> result = new ArrayList<>(size);
    for (int i = 0; i < size; i++) {
      NumericBenchmarkBean bean = new NumericBenchmarkBean();
      bean.byteValue = (byte) random.nextInt();
      bean.boxedByte = bean.byteValue;
      bean.shortValue = (short) random.nextInt();
      bean.boxedShort = bean.shortValue;
      bean.intValue = random.nextInt();
      bean.boxedInt = bean.intValue;
      bean.longValue = random.nextLong();
      bean.boxedLong = bean.longValue;
      bean.floatValue = random.nextFloat();
      bean.boxedFloat = bean.floatValue;
      bean.doubleValue = random.nextDouble();
      bean.boxedDouble = bean.doubleValue;
      bean.booleanValue = random.nextBoolean();
      bean.boxedBoolean = bean.booleanValue;
      bean.charValue = (char) ('a' + random.nextInt(26));
      bean.boxedChar = bean.charValue;
      result.add(bean);
    }
    return result;
  }

  public static List<TextEnumBenchmarkBean> textEnumBeans(int size, long seed) {
    Random random = new Random(seed);
    List<TextEnumBenchmarkBean> result = new ArrayList<>(size);
    for (int i = 0; i < size; i++) {
      TextEnumBenchmarkBean b = new TextEnumBenchmarkBean();
      b.text = "record-" + random.nextInt(1_000_000);
      b.description = "Benchmark record with a repeatable payload value " + i;
      b.state = BenchmarkEnum.values()[random.nextInt(BenchmarkEnum.values().length)];
      b.tags = new String[] {"alpha", "beta", "item-" + i};
      result.add(b);
    }
    return result;
  }

  /** Builds a string-focused payload with escapes, controls, Unicode, empty, and long values. */
  public static List<TextEnumBenchmarkBean> stringEdgeBeans(int size, long seed) {
    Random random = new Random(seed);
    List<TextEnumBenchmarkBean> result = new ArrayList<>(size);
    for (int i = 0; i < size; i++) {
      TextEnumBenchmarkBean bean = new TextEnumBenchmarkBean();
      bean.text = i % 9 == 6 ? LONG_PLAIN_TEXT : STRING_EDGE_VALUES[i % STRING_EDGE_VALUES.length];
      bean.description =
          i % 5 == 0 ? LONG_PLAIN_TEXT : "string edge record " + i + ": " + bean.text;
      bean.state = BenchmarkEnum.values()[random.nextInt(BenchmarkEnum.values().length)];
      bean.tags =
          i % 11 == 0
              ? null
              : (i % 11 == 1
                  ? new String[0]
                  : new String[] {bean.text, "tail \\ value", "unicode \uD83D\uDE80"});
      result.add(bean);
    }
    return result;
  }

  private static String longPlainText() {
    StringBuilder value = new StringBuilder(640);
    for (int i = 0; i < 16; i++) {
      value.append(
          "long plain string segment with ordinary punctuation, spaces, and digits 0123456789. ");
    }
    return value.toString();
  }

  public static List<TemporalBenchmarkBean> temporalBeans(int size, long seed) {
    Random random = new Random(seed);
    List<TemporalBenchmarkBean> result = new ArrayList<>(size);
    for (int i = 0; i < size; i++) {
      long n = Math.abs(random.nextLong() % 1_000_000_000_000L);
      TemporalBenchmarkBean b = new TemporalBenchmarkBean();
      b.bigInteger = BigInteger.valueOf(n).pow(2);
      b.bigDecimal = BigDecimal.valueOf(random.nextInt(100_000), 5);
      b.date = new Date(n);
      b.sqlDate = new java.sql.Date(n);
      b.sqlTime = new java.sql.Time(n);
      b.timestamp = new java.sql.Timestamp(n);
      result.add(b);
    }
    return result;
  }

  public static List<ContainerBenchmarkBean> containerBeans(int size, long seed) {
    Random random = new Random(seed);
    List<ContainerBenchmarkBean> result = new ArrayList<>(size);
    for (int i = 0; i < size; i++) {
      ContainerBenchmarkBean b = new ContainerBenchmarkBean();
      b.numbers =
          new int[] {
            random.nextInt(1000), random.nextInt(1000), random.nextInt(1000), random.nextInt(1000)
          };
      b.labels = new String[] {"red", "green", "blue"};
      b.values = new ArrayList<>();
      b.attributes = new HashMap<>();
      for (int j = 0; j < 8; j++) {
        b.values.add(random.nextInt());
        b.attributes.put("key-" + j, "value-" + random.nextInt(100000));
      }
      result.add(b);
    }
    return result;
  }

  public static List<NestedBenchmarkBean> nestedBeans(int size, long seed) {
    List<NestedBenchmarkBean> result = new ArrayList<>(size);
    Random random = new Random(seed);
    for (int i = 0; i < size; i++) {
      NestedBenchmarkBean b = new NestedBenchmarkBean();
      b.name = "parent-" + i;
      b.numbers = numericBeans(1, random.nextLong()).get(0);
      b.details = textEnumBeans(1, random.nextLong()).get(0);
      b.related = textEnumBeans(4, random.nextLong());
      result.add(b);
    }
    return result;
  }

  public static List<LargeBenchmarkBean> mixedBeans(int size, long seed) {
    Random random = new Random(seed);
    List<LargeBenchmarkBean> result = new ArrayList<>(size);
    for (int i = 0; i < size; i++) {
      NumericBenchmarkBean n = numericBeans(1, random.nextLong()).get(0);
      TextEnumBenchmarkBean t = textEnumBeans(1, random.nextLong()).get(0);
      TemporalBenchmarkBean d = temporalBeans(1, random.nextLong()).get(0);
      ContainerBenchmarkBean c = containerBeans(1, random.nextLong()).get(0);
      LargeBenchmarkBean b = new LargeBenchmarkBean();
      b.byteValue = n.byteValue;
      b.boxedByte = n.boxedByte;
      b.shortValue = n.shortValue;
      b.boxedShort = n.boxedShort;
      b.intValue = n.intValue;
      b.boxedInt = n.boxedInt;
      b.longValue = n.longValue;
      b.boxedLong = n.boxedLong;
      b.floatValue = n.floatValue;
      b.boxedFloat = n.boxedFloat;
      b.doubleValue = n.doubleValue;
      b.boxedDouble = n.boxedDouble;
      b.booleanValue = n.booleanValue;
      b.boxedBoolean = n.boxedBoolean;
      b.charValue = n.charValue;
      b.boxedChar = n.boxedChar;
      b.text = t.text;
      b.description = t.description;
      b.state = t.state;
      b.tags = t.tags;
      b.bigInteger = d.bigInteger;
      b.bigDecimal = d.bigDecimal;
      b.date = d.date;
      b.sqlDate = d.sqlDate;
      b.sqlTime = d.sqlTime;
      b.timestamp = d.timestamp;
      b.numbers = c.numbers;
      b.labels = c.labels;
      b.values = c.values;
      b.attributes = c.attributes;
      b.nested = nestedBeans(1, random.nextLong()).get(0);
      result.add(b);
    }
    return result;
  }

  /** Creates a deterministic 4,400-home payload with mixed field types and about 8 MB of JSON. */
  public static Issue67Results issue67Results(int size) {
    Issue67Results results = new Issue67Results();
    results.success = true;
    results.homes = new ArrayList<>(size);
    for (int i = 0; i < size; i++) {
      Issue67Home home = new Issue67Home();
      home.id = 9_000_000_000L + i;
      home.bedrooms = 1 + i % 6;
      home.bathrooms = 1 + i % 4;
      home.yearBuilt = 1920 + i % 105;
      home.price = 125_000L + i * 137L;
      home.latitude = 30.0 + (i % 6000) / 10000.0;
      home.longitude = -90.0 - (i % 8000) / 10000.0;
      home.lotSize = 0.1 + (i % 500) / 100.0;
      home.active = i % 7 != 0;
      home.featured = i % 19 == 0;
      home.address = (100 + i) + " Example Street";
      home.city = "City " + (i % 140);
      home.postalCode = String.valueOf(10000 + i % 89999);
      // GWT's JSON number formatting differs slightly from the JVM; this keeps both near 8.5 MB.
      int descriptionLength = i < 1533 ? 1528 : 1527;
      StringBuilder description = new StringBuilder(descriptionLength);
      while (description.length() < descriptionLength) {
        description.append(ISSUE_67_DESCRIPTION);
      }
      description.setLength(descriptionLength);
      home.description = description.append(" Listing ").append(i).toString();
      home.imageUrls =
          new String[] {
            "https://images.example.test/home/" + i + "/front.jpg",
            "https://images.example.test/home/" + i + "/interior.jpg"
          };
      home.features = new int[] {home.bedrooms, home.bathrooms, home.yearBuilt, i % 1000};
      results.homes.add(home);
    }
    return results;
  }
}
