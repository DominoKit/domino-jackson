package org.dominokit.jackson.teavm;

import com.fasterxml.jackson.annotation.JsonFilter;
import org.dominokit.jackson.annotation.JSONMapper;

@JSONMapper
@JsonFilter("teavm-view")
public class FilteredSample {
  public String name;
  public String secret;
}
