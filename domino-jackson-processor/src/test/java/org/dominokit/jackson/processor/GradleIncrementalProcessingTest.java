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

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.dominokit.jackson.annotation.CustomDeserializer;
import org.dominokit.jackson.annotation.CustomSerializer;
import org.junit.Test;

public class GradleIncrementalProcessingTest {

  @Test
  public void mapperProcessorDeclaresCustomMapperAnnotationsAsSupported() {
    assertThat(new ObjectMapperProcessor().getSupportedAnnotationTypes())
        .containsAtLeast(
            CustomSerializer.class.getCanonicalName(), CustomDeserializer.class.getCanonicalName());
  }

  @Test
  public void gradleMetadataDeclaresBothProcessorsAsAggregating() throws IOException {
    try (InputStream metadata =
        GradleIncrementalProcessingTest.class.getResourceAsStream(
            "/META-INF/gradle/incremental.annotation.processors")) {
      assertThat(metadata).isNotNull();
      String content = new String(metadata.readAllBytes(), StandardCharsets.UTF_8);

      assertThat(content)
          .contains("org.dominokit.jackson.processor.ObjectMapperProcessor,aggregating");
      assertThat(content)
          .contains(
              "org.dominokit.jackson.processor.registration.JSONRegistrationProcessor,aggregating");
    }
  }
}
