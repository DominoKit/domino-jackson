package org.dominokit.jackson.benchmarks.model;

import java.util.List;
import org.dominokit.jackson.ObjectMapper;
import org.dominokit.jackson.annotation.JSONMapper;

public class BenchmarkMappers {
  @JSONMapper public interface NumericMapper extends ObjectMapper<List<NumericBenchmarkBean>> {}
  @JSONMapper public interface TextEnumMapper extends ObjectMapper<List<TextEnumBenchmarkBean>> {}
  @JSONMapper public interface TemporalMapper extends ObjectMapper<List<TemporalBenchmarkBean>> {}
  @JSONMapper public interface ContainerMapper extends ObjectMapper<List<ContainerBenchmarkBean>> {}
  @JSONMapper public interface NestedMapper extends ObjectMapper<List<NestedBenchmarkBean>> {}
  @JSONMapper public interface LargeMapper extends ObjectMapper<List<LargeBenchmarkBean>> {}
}
