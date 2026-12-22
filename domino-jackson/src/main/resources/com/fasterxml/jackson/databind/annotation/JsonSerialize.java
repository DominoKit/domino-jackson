/*
 * Copyright © 2015 Dominokit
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
package com.fasterxml.jackson.databind.annotation;

import com.fasterxml.jackson.annotation.JacksonAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** GWT super-source version of Jackson's JsonSerialize annotation. */
@Target({
  ElementType.ANNOTATION_TYPE,
  ElementType.METHOD,
  ElementType.FIELD,
  ElementType.TYPE,
  ElementType.PARAMETER
})
@Retention(RetentionPolicy.RUNTIME)
@JacksonAnnotation
public @interface JsonSerialize {
  Class<?> using() default Void.class;

  Class<?> contentUsing() default Void.class;

  Class<?> keyUsing() default Void.class;

  Class<?> nullsUsing() default Void.class;

  Class<?> as() default Void.class;

  Class<?> keyAs() default Void.class;

  Class<?> contentAs() default Void.class;

  Typing typing() default Typing.DEFAULT_TYPING;

  Class<?> converter() default Void.class;

  Class<?> contentConverter() default Void.class;

  Inclusion include() default Inclusion.DEFAULT_INCLUSION;

  enum Inclusion {
    ALWAYS,
    NON_NULL,
    NON_DEFAULT,
    NON_EMPTY,
    DEFAULT_INCLUSION
  }

  enum Typing {
    DYNAMIC,
    STATIC,
    DEFAULT_TYPING
  }
}
