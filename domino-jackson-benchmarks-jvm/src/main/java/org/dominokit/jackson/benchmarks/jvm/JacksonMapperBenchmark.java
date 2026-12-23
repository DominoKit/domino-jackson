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
package org.dominokit.jackson.benchmarks.jvm;

import java.util.List;
import java.util.concurrent.TimeUnit;
import org.dominokit.jackson.benchmarks.model.*;
import org.dominokit.jackson.benchmarks.model.BenchmarkMappers_ContainerMapperImpl;
import org.dominokit.jackson.benchmarks.model.BenchmarkMappers_LargeMapperImpl;
import org.dominokit.jackson.benchmarks.model.BenchmarkMappers_NestedMapperImpl;
import org.dominokit.jackson.benchmarks.model.BenchmarkMappers_NumericMapperImpl;
import org.dominokit.jackson.benchmarks.model.BenchmarkMappers_TemporalMapperImpl;
import org.dominokit.jackson.benchmarks.model.BenchmarkMappers_TextEnumMapperImpl;
import org.openjdk.jmh.annotations.*;

@BenchmarkMode({Mode.AverageTime, Mode.Throughput})
@OutputTimeUnit(TimeUnit.MILLISECONDS)
@Warmup(iterations = 1, time = 500, timeUnit = TimeUnit.MILLISECONDS)
@Measurement(iterations = 2, time = 500, timeUnit = TimeUnit.MILLISECONDS)
@Fork(1)
@State(Scope.Thread)
public class JacksonMapperBenchmark {
  @Param({"1000", "10000", "20000"})
  public int size;

  private List<NumericBenchmarkBean> numeric;
  private String numericJson;
  private List<TextEnumBenchmarkBean> text;
  private String textJson;
  private List<TextEnumBenchmarkBean> stringEdge;
  private String stringEdgeJson;
  private List<TemporalBenchmarkBean> temporal;
  private String temporalJson;
  private List<ContainerBenchmarkBean> containers;
  private String containersJson;
  private List<NestedBenchmarkBean> nested;
  private String nestedJson;
  private List<LargeBenchmarkBean> mixed;
  private String mixedJson;

  @Setup(Level.Trial)
  public void setup() {
    numeric = BenchmarkDataFactory.numericBeans(size, 1);
    numericJson = BenchmarkMappers_NumericMapperImpl.INSTANCE.write(numeric);
    text = BenchmarkDataFactory.textEnumBeans(size, 2);
    textJson = BenchmarkMappers_TextEnumMapperImpl.INSTANCE.write(text);
    stringEdge = BenchmarkDataFactory.stringEdgeBeans(size, 7);
    stringEdgeJson = BenchmarkMappers_TextEnumMapperImpl.INSTANCE.write(stringEdge);
    temporal = BenchmarkDataFactory.temporalBeans(size, 3);
    temporalJson = BenchmarkMappers_TemporalMapperImpl.INSTANCE.write(temporal);
    containers = BenchmarkDataFactory.containerBeans(size, 4);
    containersJson = BenchmarkMappers_ContainerMapperImpl.INSTANCE.write(containers);
    nested = BenchmarkDataFactory.nestedBeans(size, 5);
    nestedJson = BenchmarkMappers_NestedMapperImpl.INSTANCE.write(nested);
    mixed = BenchmarkDataFactory.mixedBeans(size, 6);
    mixedJson = BenchmarkMappers_LargeMapperImpl.INSTANCE.write(mixed);
  }

  @Benchmark
  public String writeNumeric() {
    return BenchmarkMappers_NumericMapperImpl.INSTANCE.write(numeric);
  }

  @Benchmark
  public Object readNumeric() {
    return BenchmarkMappers_NumericMapperImpl.INSTANCE.read(numericJson);
  }

  @Benchmark
  public String writeTextEnum() {
    return BenchmarkMappers_TextEnumMapperImpl.INSTANCE.write(text);
  }

  @Benchmark
  public Object readTextEnum() {
    return BenchmarkMappers_TextEnumMapperImpl.INSTANCE.read(textJson);
  }

  @Benchmark
  public String writeStringEdge() {
    return BenchmarkMappers_TextEnumMapperImpl.INSTANCE.write(stringEdge);
  }

  @Benchmark
  public Object readStringEdge() {
    return BenchmarkMappers_TextEnumMapperImpl.INSTANCE.read(stringEdgeJson);
  }

  @Benchmark
  public String writeTemporal() {
    return BenchmarkMappers_TemporalMapperImpl.INSTANCE.write(temporal);
  }

  @Benchmark
  public Object readTemporal() {
    return BenchmarkMappers_TemporalMapperImpl.INSTANCE.read(temporalJson);
  }

  @Benchmark
  public String writeContainers() {
    return BenchmarkMappers_ContainerMapperImpl.INSTANCE.write(containers);
  }

  @Benchmark
  public Object readContainers() {
    return BenchmarkMappers_ContainerMapperImpl.INSTANCE.read(containersJson);
  }

  @Benchmark
  public String writeNested() {
    return BenchmarkMappers_NestedMapperImpl.INSTANCE.write(nested);
  }

  @Benchmark
  public Object readNested() {
    return BenchmarkMappers_NestedMapperImpl.INSTANCE.read(nestedJson);
  }

  @Benchmark
  public String writeMixed() {
    return BenchmarkMappers_LargeMapperImpl.INSTANCE.write(mixed);
  }

  @Benchmark
  public Object readMixed() {
    return BenchmarkMappers_LargeMapperImpl.INSTANCE.read(mixedJson);
  }
}
