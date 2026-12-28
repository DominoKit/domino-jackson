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
package org.dominokit.jackson.processor.serializeas;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import org.dominokit.jackson.annotation.JSONMapper;

@JSONMapper
public class AsBean {
  /** Declared as the subtype, written as the base type. */
  @JsonSerialize(as = AsBase.class)
  private AsSub narrowed;

  /** {@code as} names the property type and the value is a subtype: written as the base type. */
  @JsonSerialize(as = AsBase.class)
  private AsBase base;

  /** Without the annotation the runtime subtype is written in full. */
  private AsBase plain;

  /** Base type without type information. */
  @JsonSerialize(as = AsSummary.class)
  private AsDetail summary;

  public AsSub getNarrowed() {
    return narrowed;
  }

  public void setNarrowed(AsSub narrowed) {
    this.narrowed = narrowed;
  }

  public AsBase getBase() {
    return base;
  }

  public void setBase(AsBase base) {
    this.base = base;
  }

  public AsBase getPlain() {
    return plain;
  }

  public void setPlain(AsBase plain) {
    this.plain = plain;
  }

  public AsDetail getSummary() {
    return summary;
  }

  public void setSummary(AsDetail summary) {
    this.summary = summary;
  }
}
