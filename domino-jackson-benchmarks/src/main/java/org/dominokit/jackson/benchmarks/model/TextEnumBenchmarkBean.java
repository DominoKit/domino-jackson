package org.dominokit.jackson.benchmarks.model;
import org.dominokit.jackson.annotation.JSONMapper;
@JSONMapper
public class TextEnumBenchmarkBean {
  public String text;
  public String description;
  public BenchmarkEnum state;
  public String[] tags;;
}
