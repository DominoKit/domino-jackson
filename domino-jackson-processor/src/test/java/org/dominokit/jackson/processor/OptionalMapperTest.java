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
package org.dominokit.jackson.processor;

import static com.google.common.truth.Truth.assertThat;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.OptionalLong;
import org.dominokit.jackson.ObjectMapper;
import org.dominokit.jackson.annotation.JSONMapper;
import org.dominokit.jackson.processor.bean.OptionalSample;
import org.dominokit.jackson.processor.creator.OptionalCreatorSample;
import org.dominokit.jackson.processor.creator.OptionalCreatorSample_MapperImpl;
import org.junit.Test;

public class OptionalMapperTest {

  @JSONMapper
  interface OptionalSampleMapper extends ObjectMapper<OptionalSample> {}

  @JSONMapper
  interface GenericOptionalSampleMapper extends ObjectMapper<GenericOptionalSample<String>> {}

  private static final OptionalSampleMapper MAPPER =
      new OptionalMapperTest_OptionalSampleMapperImpl();
  private static final GenericOptionalSampleMapper GENERIC_MAPPER =
      new OptionalMapperTest_GenericOptionalSampleMapperImpl();

  @Test
  public void serializesOptionalValuesAsWrappedValues() {
    OptionalSample sample = new OptionalSample();
    sample.setText(Optional.of("hello"));
    sample.setCount(OptionalInt.of(7));
    sample.setTotal(OptionalLong.of(9000000000L));
    sample.setRatio(OptionalDouble.of(1.25));
    sample.setInitialized(Optional.empty());
    sample.setNumbers(Optional.of(Arrays.asList(2, 4, 8)));
    sample.setChild(Optional.of(new SimpleBeanObject(5)));
    sample.setOmittedWhenEmpty(Optional.empty());

    assertThat(MAPPER.write(sample))
        .isEqualTo(
            "{\"text\":\"hello\",\"count\":7,\"total\":9000000000,\"ratio\":1.25,\"initialized\":null,\"numbers\":[2,4,8],\"child\":{\"state\":5}}");
  }

  @Test
  public void deserializesValuesAndNullIntoOptionalValues() {
    OptionalSample sample =
        MAPPER.read(
            "{\"text\":\"hello\",\"count\":7,\"total\":9000000000,\"ratio\":1.25,\"initialized\":null,\"numbers\":[2,4,8],\"child\":{\"state\":5}}");

    assertThat(sample.getText()).isEqualTo(Optional.of("hello"));
    assertThat(sample.getCount().getAsInt()).isEqualTo(7);
    assertThat(sample.getTotal().getAsLong()).isEqualTo(9000000000L);
    assertThat(sample.getRatio().getAsDouble()).isEqualTo(1.25);
    assertThat(sample.getInitialized()).isEqualTo(Optional.<String>empty());
    assertThat(sample.getNumbers()).isEqualTo(Optional.of(Arrays.asList(2, 4, 8)));
    assertThat(sample.getChild()).isEqualTo(Optional.of(new SimpleBeanObject(5)));
  }

  @Test
  public void absentPropertyKeepsTheJavaFieldDefault() {
    OptionalSample sample = MAPPER.read("{}");

    assertThat(sample.getText()).isNull();
    assertThat(sample.getCount()).isNull();
    assertThat(sample.getTotal()).isNull();
    assertThat(sample.getRatio()).isNull();
    assertThat(sample.getInitialized()).isEqualTo(Optional.<String>empty());
  }

  @Test
  public void serializesNullOptionalReferenceAsJsonNull() {
    OptionalSample sample = new OptionalSample();
    sample.setText(null);
    sample.setInitialized(Optional.empty());
    sample.setNumbers(Optional.of(Arrays.asList(2, 4, 8)));
    sample.setChild(Optional.of(new SimpleBeanObject(5)));

    assertThat(MAPPER.write(sample))
        .isEqualTo(
            "{\"text\":null,\"count\":null,\"total\":null,\"ratio\":null,\"initialized\":null,\"numbers\":[2,4,8],\"child\":{\"state\":5}}");
  }

  @Test
  public void deserializesNullPrimitiveOptionalsAsEmpty() {
    OptionalSample sample =
        MAPPER.read(
            "{\"text\":null,\"count\":null,\"total\":null,\"ratio\":null,\"initialized\":null,\"numbers\":null,\"child\":null}");

    assertThat(sample.getText()).isEqualTo(Optional.<String>empty());
    assertThat(sample.getCount()).isEqualTo(OptionalInt.empty());
    assertThat(sample.getTotal()).isEqualTo(OptionalLong.empty());
    assertThat(sample.getRatio()).isEqualTo(OptionalDouble.empty());
    assertThat(sample.getInitialized()).isEqualTo(Optional.<String>empty());
    assertThat(sample.getNumbers()).isEqualTo(Optional.<List<Integer>>empty());
    assertThat(sample.getChild()).isEqualTo(Optional.<SimpleBeanObject>empty());
  }

  @Test
  public void omitsEmptyOptionalWhenUsingNonAbsentInclusion() {
    OptionalSample sample = new OptionalSample();
    sample.setOmittedWhenEmpty(Optional.empty());

    assertThat(MAPPER.write(sample)).doesNotContain("omittedWhenEmpty");
  }

  @Test
  public void serializesEmptyOptionalsAsJsonNull() {
    OptionalSample sample = new OptionalSample();
    sample.setText(Optional.empty());
    sample.setCount(OptionalInt.empty());
    sample.setTotal(OptionalLong.empty());
    sample.setRatio(OptionalDouble.empty());
    sample.setInitialized(Optional.empty());
    sample.setNumbers(Optional.<List<Integer>>empty());
    sample.setChild(Optional.<SimpleBeanObject>empty());

    assertThat(MAPPER.write(sample))
        .isEqualTo(
            "{\"text\":null,\"count\":null,\"total\":null,\"ratio\":null,\"initialized\":null,\"numbers\":null,\"child\":null}");
  }

  @Test
  public void defaultsAbsentCreatorOptionalsToEmpty() {
    OptionalCreatorSample sample = OptionalCreatorSample_MapperImpl.INSTANCE.read("{}");

    assertThat(sample.getText()).isEqualTo(Optional.<String>empty());
    assertThat(sample.getCount()).isEqualTo(OptionalInt.empty());
    assertThat(sample.getUnrelated()).isNull();
  }

  @Test
  public void resolvesOptionalTypeArgumentsFromGenericBeans() {
    GenericOptionalSample<String> sample = new GenericOptionalSample<>();
    sample.value = Optional.of("generic");

    String json = GENERIC_MAPPER.write(sample);
    assertThat(json).isEqualTo("{\"value\":\"generic\"}");
    assertThat(GENERIC_MAPPER.read(json).value).isEqualTo(Optional.of("generic"));
  }
}
