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
