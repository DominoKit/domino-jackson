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
package org.dominokit.jackson.teavm;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.math.BigDecimal;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.teavm.junit.TeaVMTestRunner;

@RunWith(TeaVMTestRunner.class)
public class TeaVMConversionsTest {
  private final TeaVMJacksonContext context = new TeaVMJacksonContext();

  @Test
  public void roundTripsSubnormals() {
    for (double value :
        new double[] {-Double.MIN_VALUE, 1e-320, -1.25e-311, 2.225073858507201E-308}) {
      String text = context.formatNumber(value);
      assertEquals(text, Double.valueOf(value), Double.valueOf(context.parseDouble(text)));
    }
    for (float value : new float[] {-Float.MIN_VALUE, 1.1e-42f, -1e-39f, 1.1754942e-38f}) {
      String text = context.formatNumber(value);
      assertEquals(text, Float.valueOf(value), Float.valueOf(context.parseFloat(text)));
    }
  }

  @Test
  public void parsesSignedZeroAndUnderflow() {
    assertEquals(Double.valueOf(-0.0), Double.valueOf(context.parseDouble("-0.0e0")));
    assertEquals(Double.valueOf(-0.0), Double.valueOf(context.parseDouble("-1e-325")));
    assertEquals(Float.valueOf(-0.0f), Float.valueOf(context.parseFloat("-1e-50")));
  }

  @Test
  public void roundsSubnormalFloatsOnce() {
    assertEquals(
        Float.valueOf(Float.MIN_VALUE),
        Float.valueOf(context.parseFloat("7.0064923216240853547e-46")));
    assertEquals(
        Float.valueOf(-Float.MIN_VALUE),
        Float.valueOf(context.parseFloat("-7.0064923216240853547e-46")));
    assertEquals(
        Float.valueOf(0.0f), Float.valueOf(context.parseFloat("7.0064923216240853546e-46")));
    BigDecimal half = new BigDecimal(Float.MIN_VALUE).divide(BigDecimal.valueOf(2));
    assertEquals(Float.valueOf(0.0f), Float.valueOf(context.parseFloat(half.toString())));
    assertEquals(
        Float.valueOf(2 * Float.MIN_VALUE),
        Float.valueOf(context.parseFloat(half.multiply(BigDecimal.valueOf(3)).toString())));
  }

  @Test
  public void preservesSignedZeroForExtremeExponents() {
    assertEquals(Double.valueOf(0.0), Double.valueOf(context.parseDouble("1e-2147483648")));
    assertEquals(Double.valueOf(-0.0), Double.valueOf(context.parseDouble("-1e-2147483648")));
    assertEquals(Float.valueOf(-0.0f), Float.valueOf(context.parseFloat("-1e-2147483648")));
    assertEquals(Float.valueOf(0.0f), Float.valueOf(context.parseFloat("1e-2147483647")));
    assertEquals(Double.valueOf(0.0), Double.valueOf(context.parseDouble("1e-4294967296")));
    assertEquals(Double.valueOf(-0.0), Double.valueOf(context.parseDouble("-1e-4294967296")));
    assertEquals(Float.valueOf(0.0f), Float.valueOf(context.parseFloat("1e-4294967296")));
    assertEquals(Float.valueOf(-0.0f), Float.valueOf(context.parseFloat("-1e-4294967296")));
    assertEquals(
        Double.valueOf(Double.POSITIVE_INFINITY),
        Double.valueOf(context.parseDouble("1e4294967296")));
    assertEquals(
        Float.valueOf(Float.NEGATIVE_INFINITY), Float.valueOf(context.parseFloat("-1e4294967296")));
    assertEquals(Double.valueOf(0.0), Double.valueOf(context.parseDouble("0e4294967296")));
    assertEquals(Float.valueOf(-0.0f), Float.valueOf(context.parseFloat(" -0.000E+4294967296f ")));
  }

  @Test
  public void parsesSuffixedSubnormals() {
    for (String suffix : new String[] {"f", "F", "d", "D"}) {
      assertEquals(
          Float.valueOf(Float.MIN_VALUE), Float.valueOf(context.parseFloat("1e-45" + suffix)));
      assertEquals(
          Double.valueOf(-Double.MIN_VALUE),
          Double.valueOf(context.parseDouble(" -5e-324" + suffix + " ")));
    }
  }

  @Test
  public void parsesHexadecimalFloats() {
    assertEquals(Float.valueOf(Float.MIN_VALUE), Float.valueOf(context.parseFloat("0x1p-149")));
    assertEquals(
        Float.valueOf(-Float.MIN_VALUE), Float.valueOf(context.parseFloat(" -0X.8P-148f ")));
    assertEquals(Float.valueOf(0.0f), Float.valueOf(context.parseFloat("0x1p-150")));
    assertEquals(
        Float.valueOf(Float.MIN_VALUE),
        Float.valueOf(context.parseFloat("0x1.00000000000001p-150D")));
    assertEquals(Float.valueOf(3.0f), Float.valueOf(context.parseFloat("+0x1.8p+1")));
    assertEquals(
        Float.valueOf(Float.MAX_VALUE), Float.valueOf(context.parseFloat("0x1.fffffep127")));
    assertEquals(
        Float.valueOf(Float.POSITIVE_INFINITY),
        Float.valueOf(context.parseFloat("0x1.ffffffp127")));
    assertEquals(
        Float.valueOf(-0.0f), Float.valueOf(context.parseFloat("-0x1p-999999999999999999999")));
    assertEquals(
        Double.valueOf(Double.MIN_VALUE), Double.valueOf(context.parseDouble("0x1p-1074")));
    assertEquals(
        Double.valueOf(Double.MAX_VALUE),
        Double.valueOf(context.parseDouble("0x1.fffffffffffffp1023")));
    assertThrows(NumberFormatException.class, () -> context.parseFloat("0x1"));
    assertThrows(NumberFormatException.class, () -> context.parseFloat("0x.p1"));
  }

  @Test
  public void rejectsNullSqlTime() {
    assertThrows(IllegalArgumentException.class, () -> context.dateFormat().parseSqlTime(null));
  }

  @Test
  public void parsesLocalSqlTime() {
    assertEquals("00:01:02", context.dateFormat().parseSqlTime("0:1:2").toString());
    assertThrows(IllegalArgumentException.class, () -> context.dateFormat().parseSqlTime("00:01"));
    assertThrows(
        IllegalArgumentException.class, () -> context.dateFormat().parseSqlTime("00:01:xx"));
  }
}
