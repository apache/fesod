/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */

package org.apache.fesod.sheet.converter;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.TimeZone;
import org.apache.fesod.sheet.testkit.Tags;
import org.apache.fesod.sheet.testkit.base.AbstractExcelTest;
import org.apache.fesod.sheet.testkit.enums.ExcelFormat;
import org.apache.fesod.sheet.testkit.helpers.RoundTripHelper;
import org.apache.fesod.sheet.testkit.params.ExcelFormatSource;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;

/**
 * Round-trip tests for the Calendar converter family over all Excel formats, covering the default format, a
 * user-configured {@code DateTimeFormat}, null values, boundary values and coexistence with other date converters.
 */
@Tag(Tags.ROUND_TRIP)
public class CalendarConverterDataTest extends AbstractExcelTest {

    private static Calendar calendar(int year, int month, int day, int hour, int minute, int second) {
        Calendar calendar = Calendar.getInstance();
        calendar.clear();
        calendar.set(year, month, day, hour, minute, second);
        return calendar;
    }

    @ParameterizedTest
    @ExcelFormatSource
    void readAndWriteCalendar(ExcelFormat format) throws Exception {
        CalendarWriteData data = new CalendarWriteData();
        data.setBirthday(calendar(2026, Calendar.NOVEMBER, 30, 12, 34, 56));

        List<CalendarWriteData> result = RoundTripHelper.writeAndRead(
                createTempFile(format), CalendarWriteData.class, Collections.singletonList(data));

        Assertions.assertEquals(1, result.size());
        Assertions.assertEquals(
                data.getBirthday().getTimeInMillis(),
                result.get(0).getBirthday().getTimeInMillis());
    }

    @ParameterizedTest
    @ExcelFormatSource
    void readAndWriteCalendarWithDateTimeFormat(ExcelFormat format) throws Exception {
        CalendarWithFormatData data = new CalendarWithFormatData();
        data.setBirthday(calendar(2026, Calendar.NOVEMBER, 30, 0, 0, 0));

        List<CalendarWithFormatData> result = RoundTripHelper.writeAndRead(
                createTempFile(format), CalendarWithFormatData.class, Collections.singletonList(data));

        Assertions.assertEquals(1, result.size());
        Assertions.assertEquals(
                data.getBirthday().getTimeInMillis(),
                result.get(0).getBirthday().getTimeInMillis());
    }

    @ParameterizedTest
    @ExcelFormatSource
    void readAndWriteNullCalendar(ExcelFormat format) throws Exception {
        CalendarMixedData data = new CalendarMixedData();
        data.setDate(LocalDate.of(2024, 3, 15));

        List<CalendarMixedData> result = RoundTripHelper.writeAndRead(
                createTempFile(format), CalendarMixedData.class, Collections.singletonList(data));

        Assertions.assertEquals(1, result.size());
        Assertions.assertNull(result.get(0).getBirthday());
        Assertions.assertEquals(LocalDate.of(2024, 3, 15), result.get(0).getDate());
    }

    @ParameterizedTest
    @ExcelFormatSource
    void readAndWriteBoundaryCalendars(ExcelFormat format) throws Exception {
        List<CalendarWriteData> data = new ArrayList<>();
        for (int[] value : new int[][] {
            {1970, Calendar.JANUARY, 1, 0, 0, 0},
            {2000, Calendar.FEBRUARY, 29, 0, 0, 0},
            {2099, Calendar.DECEMBER, 31, 23, 59, 59}
        }) {
            CalendarWriteData row = new CalendarWriteData();
            row.setBirthday(calendar(value[0], value[1], value[2], value[3], value[4], value[5]));
            data.add(row);
        }

        List<CalendarWriteData> result =
                RoundTripHelper.writeAndRead(createTempFile(format), CalendarWriteData.class, data);

        Assertions.assertEquals(3, result.size());
        for (int index = 0; index < data.size(); index++) {
            Assertions.assertEquals(
                    data.get(index).getBirthday().getTimeInMillis(),
                    result.get(index).getBirthday().getTimeInMillis());
            assertCalendarFields(
                    data.get(index).getBirthday(), result.get(index).getBirthday());
        }
    }

    @ParameterizedTest
    @ExcelFormatSource
    void readAndWriteCalendarWithNonDefaultTimeZonePreservesInstant(ExcelFormat format) throws Exception {
        Calendar tokyo = Calendar.getInstance(TimeZone.getTimeZone("Asia/Tokyo"));
        tokyo.clear();
        tokyo.set(2026, Calendar.NOVEMBER, 30, 0, 0, 0);
        Assumptions.assumeFalse(TimeZone.getDefault().hasSameRules(tokyo.getTimeZone()));
        CalendarWriteData data = new CalendarWriteData();
        data.setBirthday(tokyo);

        List<CalendarWriteData> result = RoundTripHelper.writeAndRead(
                createTempFile(format), CalendarWriteData.class, Collections.singletonList(data));

        Assertions.assertEquals(1, result.size());
        Assertions.assertEquals(
                tokyo.getTimeInMillis(), result.get(0).getBirthday().getTimeInMillis());
    }

    @ParameterizedTest
    @ExcelFormatSource
    void readAndWriteCalendarAlongsideLocalDate(ExcelFormat format) throws Exception {
        CalendarMixedData data = new CalendarMixedData();
        data.setBirthday(calendar(2026, Calendar.NOVEMBER, 30, 8, 30, 0));
        data.setDate(LocalDate.of(2024, 3, 15));

        List<CalendarMixedData> result = RoundTripHelper.writeAndRead(
                createTempFile(format), CalendarMixedData.class, Collections.singletonList(data));

        Assertions.assertEquals(1, result.size());
        Assertions.assertEquals(
                data.getBirthday().getTimeInMillis(),
                result.get(0).getBirthday().getTimeInMillis());
        Assertions.assertEquals(LocalDate.of(2024, 3, 15), result.get(0).getDate());
    }

    private static void assertCalendarFields(Calendar expected, Calendar actual) {
        Assertions.assertEquals(expected.get(Calendar.YEAR), actual.get(Calendar.YEAR));
        Assertions.assertEquals(expected.get(Calendar.MONTH), actual.get(Calendar.MONTH));
        Assertions.assertEquals(expected.get(Calendar.DAY_OF_MONTH), actual.get(Calendar.DAY_OF_MONTH));
        Assertions.assertEquals(expected.get(Calendar.HOUR_OF_DAY), actual.get(Calendar.HOUR_OF_DAY));
        Assertions.assertEquals(expected.get(Calendar.MINUTE), actual.get(Calendar.MINUTE));
        Assertions.assertEquals(expected.get(Calendar.SECOND), actual.get(Calendar.SECOND));
    }
}
