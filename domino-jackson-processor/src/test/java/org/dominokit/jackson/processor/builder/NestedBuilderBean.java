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
package org.dominokit.jackson.processor.builder;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonPOJOBuilder;
import java.util.Objects;
import org.dominokit.jackson.annotation.JSONMapper;

/**
 * A bean with its builder declared as a nested class, the way Lombok's {@code @Jacksonized} does.
 */
@JsonDeserialize(builder = NestedBuilderBean.NestedBuilderBeanBuilder.class)
@JSONMapper
public class NestedBuilderBean {

  private final String id;
  private final Inner inner;

  NestedBuilderBean(String id, Inner inner) {
    this.id = id;
    this.inner = inner;
  }

  public String getId() {
    return id;
  }

  public Inner getInner() {
    return inner;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) return true;
    if (o == null || getClass() != o.getClass()) return false;
    NestedBuilderBean that = (NestedBuilderBean) o;
    return Objects.equals(id, that.id) && Objects.equals(inner, that.inner);
  }

  @Override
  public int hashCode() {
    return Objects.hash(id, inner);
  }

  @JsonPOJOBuilder(withPrefix = "")
  public static class NestedBuilderBeanBuilder {
    private String id;
    private Inner inner;

    public NestedBuilderBeanBuilder id(String id) {
      this.id = id;
      return this;
    }

    public NestedBuilderBeanBuilder inner(Inner inner) {
      this.inner = inner;
      return this;
    }

    public NestedBuilderBean build() {
      return new NestedBuilderBean(id, inner);
    }
  }

  /** A nested bean with a nested builder of its own. */
  @JsonDeserialize(builder = Inner.InnerBuilder.class)
  public static class Inner {

    private final String name;

    Inner(String name) {
      this.name = name;
    }

    public String getName() {
      return name;
    }

    @Override
    public boolean equals(Object o) {
      if (this == o) return true;
      if (o == null || getClass() != o.getClass()) return false;
      return Objects.equals(name, ((Inner) o).name);
    }

    @Override
    public int hashCode() {
      return Objects.hashCode(name);
    }

    @JsonPOJOBuilder(withPrefix = "")
    public static class InnerBuilder {
      private String name;

      public InnerBuilder name(String name) {
        this.name = name;
        return this;
      }

      public Inner build() {
        return new Inner(name);
      }
    }
  }
}
