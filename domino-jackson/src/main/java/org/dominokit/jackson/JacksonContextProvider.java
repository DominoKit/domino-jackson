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
package org.dominokit.jackson;

import static java.util.Objects.isNull;
import static java.util.Objects.requireNonNull;

/** A factory class to provide and instance of {@link JacksonContext} */
public class JacksonContextProvider {

  static JacksonContext jacksonContext;

  /**
   * Installs a context, replacing any cached context. Call this before the first call to {@link
   * #get()} so Jackson components initialize with the installed context.
   *
   * @param context the context to install
   * @throws NullPointerException if {@code context} is null
   */
  public static void install(JacksonContext context) {
    jacksonContext = requireNonNull(context, "context");
  }

  /**
   * get.
   *
   * @return a {@link org.dominokit.jackson.JacksonContext} object.
   */
  public static JacksonContext get() {
    if (isNull(jacksonContext)) initContext();
    return jacksonContext;
  }

  private static void initContext() {
    jacksonContext = new ServerJacksonContext();
  }
}
