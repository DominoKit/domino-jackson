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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ExceptionMapperTest {

  @Test
  public void exceptionMapperRoundTripsApplicationPropertiesWithoutThrowableInternals() {
    AppRuntimeError error = new AppRuntimeError(ErrorCode.INVALID_INPUT, "Bad input");

    String json = AppRuntimeError_MapperImpl.INSTANCE.write(error);

    assertTrue(
        json.contains("\"@class\":\"org.dominokit.jackson.processor.exception.AppRuntimeError\""));
    assertTrue(json.contains("\"error\":\"INVALID_INPUT\""));
    assertTrue(json.contains("\"message\":\"Bad input\""));
    assertFalse(json.contains("cause"));
    assertFalse(json.contains("stackTrace"));
    assertFalse(json.contains("backtrace"));

    AppRuntimeError result = AppRuntimeError_MapperImpl.INSTANCE.read(json);
    assertEquals(ErrorCode.INVALID_INPUT, result.getError());
    assertEquals("Bad input", result.getMessage());
  }
}
