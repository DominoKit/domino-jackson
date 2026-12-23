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
import org.dominokit.jackson.ObjectMapper;
import org.dominokit.jackson.benchmarks.model.*;
import org.dominokit.jackson.benchmarks.model.BenchmarkMappers_ContainerMapperImpl;
import org.dominokit.jackson.benchmarks.model.BenchmarkMappers_LargeMapperImpl;
import org.dominokit.jackson.benchmarks.model.BenchmarkMappers_NestedMapperImpl;
import org.dominokit.jackson.benchmarks.model.BenchmarkMappers_NumericMapperImpl;
import org.dominokit.jackson.benchmarks.model.BenchmarkMappers_TemporalMapperImpl;
import org.dominokit.jackson.benchmarks.model.BenchmarkMappers_TextEnumMapperImpl;

/** Emits input payload sizes separately so this accounting is outside JMH timing. */
public final class BenchmarkPayloadReport {
  private BenchmarkPayloadReport() {}

  public static void main(String[] args) {
    int size = args.length == 0 ? 1000 : Integer.parseInt(args[0]);
    System.out.println("scenario,size,jsonCharacters");
    row(
        "numeric",
        size,
        BenchmarkDataFactory.numericBeans(size, 1),
        BenchmarkMappers_NumericMapperImpl.INSTANCE);
    row(
        "text-enum",
        size,
        BenchmarkDataFactory.textEnumBeans(size, 2),
        BenchmarkMappers_TextEnumMapperImpl.INSTANCE);
    row(
        "string-edge",
        size,
        BenchmarkDataFactory.stringEdgeBeans(size, 7),
        BenchmarkMappers_TextEnumMapperImpl.INSTANCE);
    row(
        "temporal",
        size,
        BenchmarkDataFactory.temporalBeans(size, 3),
        BenchmarkMappers_TemporalMapperImpl.INSTANCE);
    row(
        "containers",
        size,
        BenchmarkDataFactory.containerBeans(size, 4),
        BenchmarkMappers_ContainerMapperImpl.INSTANCE);
    row(
        "nested",
        size,
        BenchmarkDataFactory.nestedBeans(size, 5),
        BenchmarkMappers_NestedMapperImpl.INSTANCE);
    row(
        "mixed",
        size,
        BenchmarkDataFactory.mixedBeans(size, 6),
        BenchmarkMappers_LargeMapperImpl.INSTANCE);
  }

  private static <T> void row(
      String scenario, int size, List<T> beans, ObjectMapper<List<T>> mapper) {
    System.out.println(scenario + "," + size + "," + mapper.write(beans).length());
  }
}
