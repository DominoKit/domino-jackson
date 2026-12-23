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

import org.dominokit.jackson.annotation.JSONMapper;

@JSONMapper
public class LargeBenchmarkBean {
  public byte byteValue;
  public Byte boxedByte;
  public short shortValue;
  public Short boxedShort;
  public int intValue;
  public Integer boxedInt;
  public long longValue;
  public Long boxedLong;
  public float floatValue;
  public Float boxedFloat;
  public double doubleValue;
  public Double boxedDouble;
  public boolean booleanValue;
  public Boolean boxedBoolean;
  public char charValue;
  public Character boxedChar;
  public String text;
  public String description;
  public BenchmarkEnum state;
  public String[] tags;
  public java.math.BigInteger bigInteger;
  public java.math.BigDecimal bigDecimal;
  public java.util.Date date;
  public java.sql.Date sqlDate;
  public java.sql.Time sqlTime;
  public java.sql.Timestamp timestamp;
  public int[] numbers;
  public String[] labels;
  public java.util.List<Integer> values;
  public java.util.Map<String, String> attributes;
  public NestedBenchmarkBean nested;
  ;
}
