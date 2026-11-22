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
  public NestedBenchmarkBean nested;;
}
