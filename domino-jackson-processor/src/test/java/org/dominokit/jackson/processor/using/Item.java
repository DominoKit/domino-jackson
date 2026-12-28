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
package org.dominokit.jackson.processor.using;

public class Item {
  private Long id;
  private String name;
  private Long left;
  private boolean wide;

  public Item() {}

  public Item(Long id, String name) {
    this.id = id;
    this.name = name;
  }

  /** Parses the compact {@code "id:name"} form read by the {@code using} deserializers. */
  public static Item parse(String value) {
    int colon = value.indexOf(':');
    return new Item(Long.valueOf(value.substring(0, colon)), value.substring(colon + 1));
  }

  /** Summary of the fields, for comparing deserialized items. */
  @Override
  public String toString() {
    return id + ":" + name + ":" + left + ":" + wide;
  }

  public Long getId() {
    return id;
  }

  public void setId(Long id) {
    this.id = id;
  }

  public String getName() {
    return name;
  }

  public void setName(String name) {
    this.name = name;
  }

  public Long getLeft() {
    return left;
  }

  public void setLeft(Long left) {
    this.left = left;
  }

  /** Computed from a property that a summary serializer does not send: fails when it is null. */
  public boolean isWide() {
    return wide || left.longValue() > 1;
  }

  public void setWide(boolean wide) {
    this.wide = wide;
  }
}
