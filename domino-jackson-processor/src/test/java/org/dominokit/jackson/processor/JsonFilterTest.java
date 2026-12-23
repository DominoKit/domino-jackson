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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

import org.dominokit.jackson.DefaultJsonSerializationContext;
import org.dominokit.jackson.JsonSerializationContext;
import org.dominokit.jackson.exception.JsonSerializationException;
import org.dominokit.jackson.processor.bean.JsonFilterSample;
import org.dominokit.jackson.processor.bean.JsonFilterSample_MapperImpl;
import org.junit.Test;

public class JsonFilterTest {

  @Test
  public void filtersPropertiesUsingTheFilterConfiguredOnTheSerializationContext() {
    JsonFilterSample sample = new JsonFilterSample();
    sample.setName("Ada");
    sample.setSecret("private");

    JsonSerializationContext context =
        DefaultJsonSerializationContext.builder()
            .filterProvider(
                filterId ->
                    "sample-filter".equals(filterId)
                        ? (bean, propertyName, serializationContext) -> "name".equals(propertyName)
                        : null)
            .build();

    assertEquals("{\"name\":\"Ada\"}", JsonFilterSample_MapperImpl.INSTANCE.write(sample, context));
    assertEquals(0, sample.getSecretReads());
  }

  @Test
  public void filterReceivesTheSerializedJsonPropertyName() {
    JsonFilterSample sample = sample();
    JsonSerializationContext context =
        contextFor(propertyName -> "access_token".equals(propertyName));

    assertEquals(
        "{\"access_token\":\"private\"}",
        JsonFilterSample_MapperImpl.INSTANCE.write(sample, context));
  }

  @Test
  public void filterSelectionIsScopedToEachSerializationContext() {
    JsonFilterSample sample = sample();

    assertEquals(
        "{\"name\":\"Ada\"}",
        JsonFilterSample_MapperImpl.INSTANCE.write(
            sample, contextFor(propertyName -> "name".equals(propertyName))));
    assertEquals(
        "{\"access_token\":\"private\"}",
        JsonFilterSample_MapperImpl.INSTANCE.write(
            sample, contextFor(propertyName -> "access_token".equals(propertyName))));
  }

  @Test
  public void canFilterOutEveryPropertyAndWriteAnEmptyObject() {
    assertEquals(
        "{}",
        JsonFilterSample_MapperImpl.INSTANCE.write(sample(), contextFor(propertyName -> false)));
  }

  @Test
  public void failsWhenAnAnnotatedBeanHasNoMatchingFilter() {
    try {
      JsonFilterSample_MapperImpl.INSTANCE.write(
          sample(), DefaultJsonSerializationContext.builder().build());
      fail("Expected a missing JsonFilter to fail serialization");
    } catch (JsonSerializationException expected) {
      assertEquals(
          "No JsonPropertyFilter configured for id 'sample-filter'", expected.getMessage());
    }
  }

  private JsonSerializationContext contextFor(PropertyNamePredicate predicate) {
    return DefaultJsonSerializationContext.builder()
        .filterProvider(
            filterId ->
                "sample-filter".equals(filterId)
                    ? (bean, propertyName, serializationContext) -> predicate.include(propertyName)
                    : null)
        .build();
  }

  private JsonFilterSample sample() {
    JsonFilterSample sample = new JsonFilterSample();
    sample.setName("Ada");
    sample.setSecret("private");
    return sample;
  }

  private interface PropertyNamePredicate {
    boolean include(String propertyName);
  }
}
