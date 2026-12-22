package org.dominokit.jackson.processor.bean;

import com.fasterxml.jackson.annotation.JsonFilter;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.dominokit.jackson.annotation.JSONMapper;

@JSONMapper
@JsonFilter("sample-filter")
public class JsonFilterSample {

  private String name;

  @JsonProperty("access_token")
  private String secret;

  @JsonIgnore public int secretReads;

  public String getName() {
    return name;
  }

  public void setName(String name) {
    this.name = name;
  }

  public String getSecret() {
    secretReads++;
    return secret;
  }

  public int getSecretReads() {
    return secretReads;
  }

  public void setSecret(String secret) {
    this.secret = secret;
  }
}
