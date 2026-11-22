package org.dominokit.jackson.benchmarks.model;
import org.dominokit.jackson.annotation.JSONMapper;
@JSONMapper
public class TemporalBenchmarkBean {
  public java.math.BigInteger bigInteger;
  public java.math.BigDecimal bigDecimal;
  public java.util.Date date;
  public java.sql.Date sqlDate;
  public java.sql.Time sqlTime;
  public java.sql.Timestamp timestamp;;
}
