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
public class NumericBenchmarkBean {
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
  ;
}
