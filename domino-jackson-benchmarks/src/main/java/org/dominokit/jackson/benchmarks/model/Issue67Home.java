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
package org.dominokit.jackson.benchmarks.model;

/** A synthetic field-rich home record sized to reproduce issue #67's reported workload. */
public class Issue67Home {
  public long id;
  public int bedrooms;
  public int bathrooms;
  public int yearBuilt;
  public long price;
  public double latitude;
  public double longitude;
  public double lotSize;
  public boolean active;
  public boolean featured;
  public String address;
  public String city;
  public String postalCode;
  public String description;
  public String[] imageUrls;
  public int[] features;
}
