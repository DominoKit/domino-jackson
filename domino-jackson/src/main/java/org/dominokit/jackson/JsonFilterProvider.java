/*
 * Copyright © 2026 Dominokit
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
package org.dominokit.jackson;

/** Resolves a Domino property filter for a Jackson {@code @JsonFilter} identifier. */
@FunctionalInterface
public interface JsonFilterProvider {

  /**
   * Returns the filter registered for an identifier, or {@code null} when it is not registered.
   *
   * @param filterId the identifier declared by {@code @JsonFilter}
   * @return the matching filter, or {@code null}
   */
  JsonPropertyFilter findFilter(String filterId);
}
