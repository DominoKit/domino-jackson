package org.dominokit.jackson.benchmarks.model;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Builds deterministic, populated benchmark fixtures outside measured operations. */
public final class BenchmarkDataFactory {
  private BenchmarkDataFactory() {}

  public static List<NumericBenchmarkBean> numericBeans(int size, long seed) {
    Random random = new Random(seed);
    List<NumericBenchmarkBean> result = new ArrayList<>(size);
    for (int i = 0; i < size; i++) {
      NumericBenchmarkBean bean = new NumericBenchmarkBean();
      bean.byteValue = (byte) random.nextInt(); bean.boxedByte = bean.byteValue;
      bean.shortValue = (short) random.nextInt(); bean.boxedShort = bean.shortValue;
      bean.intValue = random.nextInt(); bean.boxedInt = bean.intValue;
      bean.longValue = random.nextLong(); bean.boxedLong = bean.longValue;
      bean.floatValue = random.nextFloat(); bean.boxedFloat = bean.floatValue;
      bean.doubleValue = random.nextDouble(); bean.boxedDouble = bean.doubleValue;
      bean.booleanValue = random.nextBoolean(); bean.boxedBoolean = bean.booleanValue;
      bean.charValue = (char) ('a' + random.nextInt(26)); bean.boxedChar = bean.charValue;
      result.add(bean);
    }
    return result;
  }

  public static List<TextEnumBenchmarkBean> textEnumBeans(int size, long seed) {
    Random random = new Random(seed); List<TextEnumBenchmarkBean> result = new ArrayList<>(size);
    for (int i=0;i<size;i++) { TextEnumBenchmarkBean b=new TextEnumBenchmarkBean(); b.text="record-"+random.nextInt(1_000_000); b.description="Benchmark record with a repeatable payload value "+i; b.state=BenchmarkEnum.values()[random.nextInt(BenchmarkEnum.values().length)]; b.tags=new String[]{"alpha","beta","item-"+i}; result.add(b); } return result;
  }

  public static List<TemporalBenchmarkBean> temporalBeans(int size, long seed) {
    Random random=new Random(seed); List<TemporalBenchmarkBean> result=new ArrayList<>(size);
    for(int i=0;i<size;i++){ long n=Math.abs(random.nextLong() % 1_000_000_000_000L); TemporalBenchmarkBean b=new TemporalBenchmarkBean(); b.bigInteger=BigInteger.valueOf(n).pow(2); b.bigDecimal=BigDecimal.valueOf(random.nextInt(100_000), 5); b.date=new Date(n); b.sqlDate=new java.sql.Date(n); b.sqlTime=new java.sql.Time(n); b.timestamp=new java.sql.Timestamp(n); result.add(b);} return result;
  }

  public static List<ContainerBenchmarkBean> containerBeans(int size, long seed) {
    Random random=new Random(seed); List<ContainerBenchmarkBean> result=new ArrayList<>(size);
    for(int i=0;i<size;i++){ ContainerBenchmarkBean b=new ContainerBenchmarkBean(); b.numbers=new int[]{random.nextInt(1000),random.nextInt(1000),random.nextInt(1000),random.nextInt(1000)}; b.labels=new String[]{"red","green","blue"}; b.values=new ArrayList<>(); b.attributes=new HashMap<>(); for(int j=0;j<8;j++){b.values.add(random.nextInt());b.attributes.put("key-"+j,"value-"+random.nextInt(100000));} result.add(b);} return result;
  }

  public static List<NestedBenchmarkBean> nestedBeans(int size, long seed) {
    List<NestedBenchmarkBean> result=new ArrayList<>(size); Random random=new Random(seed);
    for(int i=0;i<size;i++){ NestedBenchmarkBean b=new NestedBenchmarkBean(); b.name="parent-"+i; b.numbers=numericBeans(1,random.nextLong()).get(0); b.details=textEnumBeans(1,random.nextLong()).get(0); b.related=textEnumBeans(4,random.nextLong()); result.add(b);} return result;
  }

  public static List<LargeBenchmarkBean> mixedBeans(int size, long seed) {
    Random random=new Random(seed); List<LargeBenchmarkBean> result=new ArrayList<>(size);
    for(int i=0;i<size;i++){ NumericBenchmarkBean n=numericBeans(1,random.nextLong()).get(0); TextEnumBenchmarkBean t=textEnumBeans(1,random.nextLong()).get(0); TemporalBenchmarkBean d=temporalBeans(1,random.nextLong()).get(0); ContainerBenchmarkBean c=containerBeans(1,random.nextLong()).get(0); LargeBenchmarkBean b=new LargeBenchmarkBean();
      b.byteValue=n.byteValue;b.boxedByte=n.boxedByte;b.shortValue=n.shortValue;b.boxedShort=n.boxedShort;b.intValue=n.intValue;b.boxedInt=n.boxedInt;b.longValue=n.longValue;b.boxedLong=n.boxedLong;b.floatValue=n.floatValue;b.boxedFloat=n.boxedFloat;b.doubleValue=n.doubleValue;b.boxedDouble=n.boxedDouble;b.booleanValue=n.booleanValue;b.boxedBoolean=n.boxedBoolean;b.charValue=n.charValue;b.boxedChar=n.boxedChar;
      b.text=t.text;b.description=t.description;b.state=t.state;b.tags=t.tags;b.bigInteger=d.bigInteger;b.bigDecimal=d.bigDecimal;b.date=d.date;b.sqlDate=d.sqlDate;b.sqlTime=d.sqlTime;b.timestamp=d.timestamp;b.numbers=c.numbers;b.labels=c.labels;b.values=c.values;b.attributes=c.attributes;b.nested=nestedBeans(1,random.nextLong()).get(0); result.add(b);
    } return result;
  }
}
