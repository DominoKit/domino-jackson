package org.dominokit.jackson.benchmarks.model;
import org.dominokit.jackson.annotation.JSONMapper;
@JSONMapper
public class ContainerBenchmarkBean {
  public int[] numbers;
  public String[] labels;
  public java.util.List<Integer> values;
  public java.util.Map<String, String> attributes;;
}
