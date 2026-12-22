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
package org.dominokit.jackson.processor.bean;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.dominokit.jackson.annotation.JSONMapper;

@JSONMapper
public class JsonPropertyAccessSample extends BaseJsonPropertyAccessSample {

  private String automatic;

  @JsonProperty(value = "read-only", access = JsonProperty.Access.READ_ONLY)
  private String readOnly;

  @JsonProperty(value = "write-only", access = JsonProperty.Access.WRITE_ONLY)
  private String writeOnly;

  @JsonProperty(access = JsonProperty.Access.READ_WRITE)
  private String readWrite;

  @JsonIgnore
  @JsonProperty(access = JsonProperty.Access.READ_WRITE)
  private String ignored;

  public String getAutomatic() {
    return automatic;
  }

  public void setAutomatic(String automatic) {
    this.automatic = automatic;
  }

  public String getReadOnly() {
    return readOnly;
  }

  public void setReadOnly(String readOnly) {
    this.readOnly = readOnly;
  }

  public String getWriteOnly() {
    return writeOnly;
  }

  public void setWriteOnly(String writeOnly) {
    this.writeOnly = writeOnly;
  }

  public String getReadWrite() {
    return readWrite;
  }

  public void setReadWrite(String readWrite) {
    this.readWrite = readWrite;
  }

  public String getIgnored() {
    return ignored;
  }

  public void setIgnored(String ignored) {
    this.ignored = ignored;
  }
}
