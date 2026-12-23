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

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.OptionalLong;
import org.dominokit.jackson.processor.SimpleBeanObject;

public class OptionalSample {
  private Optional<String> text;
  private OptionalInt count;
  private OptionalLong total;
  private OptionalDouble ratio;
  private Optional<String> initialized = Optional.empty();
  private Optional<List<Integer>> numbers;
  private Optional<SimpleBeanObject> child;

  @JsonInclude(JsonInclude.Include.NON_ABSENT)
  private Optional<String> omittedWhenEmpty;

  public Optional<String> getText() {
    return text;
  }

  public void setText(Optional<String> text) {
    this.text = text;
  }

  public OptionalInt getCount() {
    return count;
  }

  public void setCount(OptionalInt count) {
    this.count = count;
  }

  public OptionalLong getTotal() {
    return total;
  }

  public void setTotal(OptionalLong total) {
    this.total = total;
  }

  public OptionalDouble getRatio() {
    return ratio;
  }

  public void setRatio(OptionalDouble ratio) {
    this.ratio = ratio;
  }

  public Optional<String> getInitialized() {
    return initialized;
  }

  public void setInitialized(Optional<String> initialized) {
    this.initialized = initialized;
  }

  public Optional<List<Integer>> getNumbers() {
    return numbers;
  }

  public void setNumbers(Optional<List<Integer>> numbers) {
    this.numbers = numbers;
  }

  public Optional<SimpleBeanObject> getChild() {
    return child;
  }

  public void setChild(Optional<SimpleBeanObject> child) {
    this.child = child;
  }

  public Optional<String> getOmittedWhenEmpty() {
    return omittedWhenEmpty;
  }

  public void setOmittedWhenEmpty(Optional<String> omittedWhenEmpty) {
    this.omittedWhenEmpty = omittedWhenEmpty;
  }
}
