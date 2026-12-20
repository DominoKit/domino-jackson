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
package org.dominokit.jackson.teavm;

import org.dominokit.jackson.JacksonContext;
import org.dominokit.jackson.JsonDeserializerParameters;
import org.dominokit.jackson.JsonSerializerParameters;
import org.dominokit.jackson.ServerJacksonJsonDeserializerParameters;
import org.dominokit.jackson.ServerJacksonJsonSerializerParameters;
import org.dominokit.jackson.ServerValueStringifier;
import org.dominokit.jackson.deser.array.cast.DefaultDoubleArrayReader;
import org.dominokit.jackson.deser.array.cast.DefaultIntegerArrayReader;
import org.dominokit.jackson.deser.array.cast.DefaultShortArrayReader;
import org.dominokit.jackson.deser.array.cast.DefaultStringArrayReader;
import org.dominokit.jackson.deser.bean.DefaultMapLike;
import org.dominokit.jackson.stream.impl.DefaultIntegerStack;
import org.dominokit.jackson.utils.DefaultDateFormat;

/** Java implementations used by TeaVM-generated applications. */
public final class TeaVMJacksonContext implements JacksonContext {

  private static final ValueStringifier VALUE_STRINGIFIER = new ServerValueStringifier();

  @Override
  public DateFormat dateFormat() {
    return new DefaultDateFormat();
  }

  @Override
  public IntegerStackFactory integerStackFactory() {
    return DefaultIntegerStack::new;
  }

  @Override
  public MapLikeFactory mapLikeFactory() {
    return DefaultMapLike::new;
  }

  @Override
  public ValueStringifier stringifier() {
    return VALUE_STRINGIFIER;
  }

  @Override
  public StringArrayReader stringArrayReader() {
    return new DefaultStringArrayReader();
  }

  @Override
  public ShortArrayReader shortArrayReader() {
    return new DefaultShortArrayReader();
  }

  @Override
  public IntegerArrayReader integerArrayReader() {
    return new DefaultIntegerArrayReader();
  }

  @Override
  public DoubleArrayReader doubleArrayReader() {
    return new DefaultDoubleArrayReader();
  }

  @Override
  public JsonSerializerParameters defaultSerializerParameters() {
    return ServerJacksonJsonSerializerParameters.DEFAULT;
  }

  @Override
  public JsonDeserializerParameters defaultDeserializerParameters() {
    return ServerJacksonJsonDeserializerParameters.DEFAULT;
  }

  @Override
  public JsonSerializerParameters newSerializerParameters() {
    return new ServerJacksonJsonSerializerParameters();
  }

  @Override
  public JsonDeserializerParameters newDeserializerParameters() {
    return new ServerJacksonJsonDeserializerParameters();
  }
}
