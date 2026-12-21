/*
 * Copyright 2013 Nicolas Morel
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

package org.dominokit.jackson.deser.bean;

import com.fasterxml.jackson.annotation.JsonTypeInfo.As;
import java.util.HashMap;
import java.util.Map;

/** Contains type deserialization informations */
public class TypeDeserializationInfo<T> {

  /** Inclusion mechanism */
  private final As include;

  /** Name of the property containing information about the type */
  private final String propertyName;

  /** Whether the type identifier should also be passed to the bean as a regular property. */
  private final boolean visible;

  private final Class<? extends T> defaultImpl;

  private final Map<String, Class<? extends T>> typeInfoToClass;

  /**
   * Constructor for TypeDeserializationInfo.
   *
   * @param include a {@link com.fasterxml.jackson.annotation.JsonTypeInfo.As} object.
   * @param propertyName a {@link java.lang.String} object.
   */
  public TypeDeserializationInfo(As include, String propertyName) {
    this(include, propertyName, false);
  }

  /**
   * Constructor for type information including whether the type id is visible to the bean.
   *
   * @param include inclusion mechanism
   * @param propertyName property containing type information
   * @param visible whether the type id is also a regular bean property
   */
  public TypeDeserializationInfo(As include, String propertyName, boolean visible) {
    this(include, propertyName, visible, null);
  }

  /**
   * Constructor for type information with a fallback implementation.
   *
   * @param include inclusion mechanism
   * @param propertyName property containing type information
   * @param visible whether the type id is also a regular bean property
   * @param defaultImpl fallback class for missing or unknown type ids
   */
  public TypeDeserializationInfo(
      As include, String propertyName, boolean visible, Class<? extends T> defaultImpl) {
    this.include = include;
    this.propertyName = propertyName;
    this.visible = visible;
    this.defaultImpl = defaultImpl;
    this.typeInfoToClass = new HashMap<String, Class<? extends T>>();
  }

  /**
   * addTypeInfo
   *
   * @param clazz a {@link java.lang.Class} object.
   * @param typeInfo a {@link java.lang.String} object.
   * @param <S> the class
   * @return a {@link org.dominokit.jackson.deser.bean.TypeDeserializationInfo} object.
   */
  public <S extends T> TypeDeserializationInfo<T> addTypeInfo(Class<S> clazz, String typeInfo) {
    typeInfoToClass.put(typeInfo, clazz);
    return this;
  }

  /**
   * Getter for the field <code>include</code>.
   *
   * @return a {@link com.fasterxml.jackson.annotation.JsonTypeInfo.As} object.
   */
  public As getInclude() {
    return include;
  }

  /**
   * Getter for the field <code>propertyName</code>.
   *
   * @return a {@link java.lang.String} object.
   */
  public String getPropertyName() {
    return propertyName;
  }

  public boolean isVisible() {
    return visible;
  }

  public Class<? extends T> getDefaultImpl() {
    return defaultImpl;
  }

  /**
   * getTypeClass
   *
   * @param typeInfo a {@link java.lang.String} object.
   * @return a {@link java.lang.Class} object.
   */
  public Class<? extends T> getTypeClass(String typeInfo) {
    return typeInfoToClass.get(typeInfo);
  }
}
