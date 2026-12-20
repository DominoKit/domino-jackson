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

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import org.dominokit.jackson.JacksonContext;
import org.dominokit.jackson.JsonDeserializerParameters;
import org.dominokit.jackson.JsonSerializerParameters;
import org.dominokit.jackson.ServerJacksonJsonDeserializerParameters;
import org.dominokit.jackson.ServerJacksonJsonSerializerParameters;
import org.dominokit.jackson.ServerValueStringifier;
import org.dominokit.jackson.deser.array.cast.DefaultDoubleArrayReader;
import org.dominokit.jackson.deser.array.cast.DefaultIntegerArrayReader;
import org.dominokit.jackson.deser.array.cast.DefaultShortArrayReader;
import org.dominokit.jackson.deser.array.cast.DefaultStringArrayReader;
import org.dominokit.jackson.deser.bean.DefaultMapLike;
import org.dominokit.jackson.stream.impl.DefaultIntegerStack;

/** Java implementations used by TeaVM-generated applications. */
public final class TeaVMJacksonContext implements JacksonContext {

  private static final ValueStringifier VALUE_STRINGIFIER = new ServerValueStringifier();

  @Override
  public double parseDouble(String text) {
    double value = Double.parseDouble(text);
    // TeaVM can round subnormals to zero. Preserve the sign of an actual zero.
    if (Math.abs(value) < Double.MIN_NORMAL
        && (text.length() > 308 || text.indexOf('E') >= 0 || text.indexOf('e') >= 0)) {
      long bits = subnormalBits(text, Double.MIN_VALUE);
      return Math.copySign(Double.longBitsToDouble(bits), value);
    }
    return value;
  }

  @Override
  public float parseFloat(String text) {
    float value = Float.parseFloat(text);
    if (Math.abs(value) <= Float.MIN_NORMAL) {
      int bits = (int) subnormalBits(text, Float.MIN_VALUE);
      return Math.copySign(Float.intBitsToFloat(bits), value);
    }
    return value;
  }

  // Each successive subnormal bit pattern adds one MIN_VALUE. Round once in
  // units of that spacing so decimals near a float midpoint never go through double.
  private static long subnormalBits(String text, double spacing) {
    BigDecimal decimal;
    try {
      decimal = new BigDecimal(text.trim());
    } catch (NumberFormatException outOfRange) {
      // The platform parser already accepted the number. A negative exponent
      // outside BigDecimal's scale range underflows even the smallest double.
      return 0;
    }
    // Avoid scaling enormous powers of ten for values below 1e-324.
    if (decimal.signum() == 0
        || decimal.scale() <= 0
        || decimal.scale() - decimal.precision() >= 324) {
      return 0;
    }
    return decimal.abs().divide(new BigDecimal(spacing), 0, RoundingMode.HALF_EVEN).longValue();
  }

  // A cast alone can retain double precision on the JavaScript target.
  private static float asFloat(double value) {
    return Float.intBitsToFloat(Float.floatToIntBits((float) value));
  }

  @Override
  public void appendDouble(StringBuilder out, double value) {
    if (value != 0 && Math.abs(value) < Double.MIN_NORMAL) {
      out.append(formatSubnormal(value, false));
    } else {
      out.append(value);
    }
  }

  @Override
  public String formatNumber(Number value) {
    if (value instanceof Double || value instanceof Float) {
      double number = value.doubleValue();
      boolean single = value instanceof Float;
      if (number != 0 && Math.abs(number) < (single ? Float.MIN_NORMAL : Double.MIN_NORMAL)) {
        return formatSubnormal(number, single);
      }
    }
    return value.toString();
  }

  private static String formatSubnormal(double value, boolean single) {
    // TeaVM prints excess digits for subnormals. Find a round-tripping decimal,
    // with at least two significant digits as required by Java scientific notation.
    BigDecimal exact = new BigDecimal(value);
    int limit = single ? 9 : 17;
    for (int precision = 2; precision <= limit; precision++) {
      BigDecimal rounded = exact.round(new MathContext(precision, RoundingMode.HALF_EVEN));
      double parsed = rounded.doubleValue();
      if ((single ? asFloat(parsed) : parsed) == value) {
        return rounded.toString();
      }
    }
    return Double.toString(value);
  }

  @Override
  public DateFormat dateFormat() {
    return new TeaVMDateFormat();
  }

  @Override
  public IntegerStackFactory integerStackFactory() {
    return DefaultIntegerStack::new;
  }

  @Override
  public MapLikeFactory mapLikeFactory() {
    return DefaultMapLike::new;
  }

  @Override
  public ValueStringifier stringifier() {
    return VALUE_STRINGIFIER;
  }

  @Override
  public StringArrayReader stringArrayReader() {
    return new DefaultStringArrayReader();
  }

  @Override
  public ShortArrayReader shortArrayReader() {
    return new DefaultShortArrayReader();
  }

  @Override
  public IntegerArrayReader integerArrayReader() {
    return new DefaultIntegerArrayReader();
  }

  @Override
  public DoubleArrayReader doubleArrayReader() {
    return new DefaultDoubleArrayReader();
  }

  @Override
  public JsonSerializerParameters defaultSerializerParameters() {
    return ServerJacksonJsonSerializerParameters.DEFAULT;
  }

  @Override
  public JsonDeserializerParameters defaultDeserializerParameters() {
    return ServerJacksonJsonDeserializerParameters.DEFAULT;
  }

  @Override
  public JsonSerializerParameters newSerializerParameters() {
    return new ServerJacksonJsonSerializerParameters();
  }

  @Override
  public JsonDeserializerParameters newDeserializerParameters() {
    return new ServerJacksonJsonDeserializerParameters();
  }
}
