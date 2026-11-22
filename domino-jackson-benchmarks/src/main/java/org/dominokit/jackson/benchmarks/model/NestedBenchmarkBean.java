package org.dominokit.jackson.benchmarks.model;
import org.dominokit.jackson.annotation.JSONMapper;
@JSONMapper
public class NestedBenchmarkBean {
  public String name;
  public NumericBenchmarkBean numbers;
  public TextEnumBenchmarkBean details;
  public java.util.List<TextEnumBenchmarkBean> related;;
}
