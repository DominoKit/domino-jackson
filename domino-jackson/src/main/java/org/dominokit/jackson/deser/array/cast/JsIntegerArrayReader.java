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
package org.dominokit.jackson.deser.array.cast;

import org.dominokit.jackson.JacksonContext;
import org.dominokit.jackson.stream.JsonReader;

/** The JS implementation for reading a Integer array json */
public class JsIntegerArrayReader extends BaseJsNumberArrayReader
    implements JacksonContext.IntegerArrayReader {
  /** {@inheritDoc} */
  @Override
  public int[] readArray(JsonReader reader) {
    return readIntegerArray(reader);
  }
}
