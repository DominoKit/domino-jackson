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

import java.util.List;
import org.dominokit.jackson.ObjectMapper;
import org.dominokit.jackson.annotation.JSONMapper;

public class BenchmarkMappers {
  @JSONMapper
  public interface NumericMapper extends ObjectMapper<List<NumericBenchmarkBean>> {}

  @JSONMapper
  public interface TextEnumMapper extends ObjectMapper<List<TextEnumBenchmarkBean>> {}

  @JSONMapper
  public interface TemporalMapper extends ObjectMapper<List<TemporalBenchmarkBean>> {}

  @JSONMapper
  public interface ContainerMapper extends ObjectMapper<List<ContainerBenchmarkBean>> {}

  @JSONMapper
  public interface NestedMapper extends ObjectMapper<List<NestedBenchmarkBean>> {}

  @JSONMapper
  public interface LargeMapper extends ObjectMapper<List<LargeBenchmarkBean>> {}

  @JSONMapper
  public interface Issue67Mapper extends ObjectMapper<Issue67Results> {}
}
