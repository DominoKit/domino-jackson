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
package org.dominokit.jackson.processor.exception;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import org.dominokit.jackson.annotation.JSONMapper;

@JSONMapper
@JsonTypeInfo(
    use = JsonTypeInfo.Id.CLASS,
    include = JsonTypeInfo.As.PROPERTY,
    property = "@class",
    defaultImpl = AppRuntimeError.class)
@JsonSubTypes(@JsonSubTypes.Type(AppRuntimeError.class))
public class AppRuntimeError extends RuntimeException {

  private ErrorCode error;
  private String message;

  public AppRuntimeError() {}

  public AppRuntimeError(ErrorCode error, String message) {
    this.error = error;
    this.message = message;
  }

  @JsonIgnore
  @Override
  public synchronized Throwable getCause() {
    return super.getCause();
  }

  @JsonIgnore
  @Override
  public String getLocalizedMessage() {
    return getMessage();
  }

  @JsonProperty
  @Override
  public String getMessage() {
    return message;
  }

  public void setMessage(String message) {
    this.message = message;
  }

  @JsonProperty
  public ErrorCode getError() {
    return error;
  }

  public void setError(ErrorCode error) {
    this.error = error;
  }

  @JsonIgnore
  @Override
  public StackTraceElement[] getStackTrace() {
    return super.getStackTrace();
  }
}
