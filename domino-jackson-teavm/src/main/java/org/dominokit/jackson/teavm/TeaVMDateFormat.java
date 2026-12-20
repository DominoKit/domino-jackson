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

package org.dominokit.jackson.teavm;

import java.sql.Time;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Date;
import org.dominokit.jackson.utils.DefaultDateFormat;

/** Uses epoch milliseconds for the Date conversions supported by TeaVM's class library. */
final class TeaVMDateFormat extends DefaultDateFormat {
  @Override
  @SuppressWarnings("deprecation")
  public Time parseSqlTime(String text) {
    if (text == null) {
      throw new IllegalArgumentException("SQL time cannot be null");
    }
    // TeaVM Date's component constructor calls setYear, which throws on a Time instance.
    // Construct a plain local date first, using the same epoch day as Time.valueOf.
    int first = text.indexOf(':');
    int last = text.lastIndexOf(':');
    if (first <= 0 || last == first || last == text.length() - 1) {
      throw new IllegalArgumentException("Invalid SQL time: " + text);
    }
    int hours = Integer.parseInt(text.substring(0, first));
    int minutes = Integer.parseInt(text.substring(first + 1, last));
    int seconds = Integer.parseInt(text.substring(last + 1));
    return new Time(new Date(70, 0, 1, hours, minutes, seconds).getTime());
  }

  @Override
  public String format(ZoneId zone, Date date) {
    return format(DATE_FORMAT_STR_ISO8601, zone, date);
  }

  @Override
  public String format(DateTimeFormatter formatter, ZoneId zone, Date date) {
    Instant instant =
        date instanceof java.sql.Timestamp
            ? ((java.sql.Timestamp) date).toInstant()
            : Instant.ofEpochMilli(date.getTime());
    return formatter.withZone(zone).format(instant);
  }

  @Override
  public Date parse(DateTimeFormatter formatter, String text) {
    Instant instant = Instant.from(formatter.parse(text));
    try {
      return new Date(instant.toEpochMilli());
    } catch (ArithmeticException overflow) {
      throw new IllegalArgumentException(overflow);
    }
  }
}
