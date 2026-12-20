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
package org.dominokit.jackson.deser.map.key;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Date;
import org.dominokit.jackson.GwtIncompatible;
import org.dominokit.jackson.exception.JsonDeserializationException;

/** DefaultDateKeyParser class. */
@GwtIncompatible
public class DefaultDateKeyParser<D extends Date> implements DateKeyParser<D> {

  private static final DateTimeFormatter[] ISO_FORMATS = {
    DateTimeFormatter.ISO_DATE_TIME,
    // DefaultDateFormat writes a basic numeric offset, while ISO_DATE_TIME expects a colon.
    DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss.SSSZ")
        .withResolverStyle(ResolverStyle.STRICT)
  };
  private static final SimpleDateFormat RFC_2822_FORMAT =
      new SimpleDateFormat("EEE, d MMM yyyy HH:mm:ss Z");

  /** {@inheritDoc} */
  @Override
  public D parse(String keyValue, DateDeserializer<D> deserializer) {
    for (DateTimeFormatter format : ISO_FORMATS) {
      long millis;
      try {
        millis = Instant.from(format.parse(keyValue)).toEpochMilli();
      } catch (IllegalArgumentException | ArithmeticException | DateTimeParseException e) {
        continue;
      }
      return deserializer.deserializeDate(new Date(millis));
    }

    long millis;
    try {
      millis = Long.parseLong(keyValue);
    } catch (NumberFormatException e) {
      return deserializer.deserializeDate(parseRfc2822(keyValue));
    }
    return deserializer.deserializeMillis(millis);
  }

  private Date parseRfc2822(String keyValue) {
    try {
      Date parsed = RFC_2822_FORMAT.parse(keyValue);
      if (parsed != null) {
        return parsed;
      }
    } catch (IllegalArgumentException | ParseException e) {
      // No supported format matched this key.
    }

    throw new JsonDeserializationException(
        "Cannot parse the keyValue '" + keyValue + "' as a date");
  }
}
