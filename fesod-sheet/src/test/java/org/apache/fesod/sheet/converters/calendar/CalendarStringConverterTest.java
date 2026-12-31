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

package org.apache.fesod.sheet.converters.calendar;

import java.text.ParseException;
import java.util.Calendar;
import java.util.Locale;
import org.apache.fesod.sheet.enums.CellDataTypeEnum;
import org.apache.fesod.sheet.metadata.GlobalConfiguration;
import org.apache.fesod.sheet.metadata.data.ReadCellData;
import org.apache.fesod.sheet.metadata.data.WriteCellData;
import org.apache.fesod.sheet.metadata.property.DateTimeFormatProperty;
import org.apache.fesod.sheet.metadata.property.ExcelContentProperty;
import org.apache.fesod.sheet.testkit.Tags;
import org.apache.fesod.sheet.util.DateUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Tests {@link CalendarStringConverter}.
 */
@Tag(Tags.UNIT)
class CalendarStringConverterTest {

    private static final GlobalConfiguration GLOBAL_CONFIGURATION = new GlobalConfiguration();
    private final CalendarStringConverter converter = new CalendarStringConverter();

    @AfterEach
    void tearDown() {
        DateUtils.removeThreadLocalCache();
    }

    @Test
    void supportsCalendarAndStringKeys() {
        Assertions.assertEquals(Calendar.class, converter.supportJavaTypeKey());
        Assertions.assertEquals(CellDataTypeEnum.STRING, converter.supportExcelTypeKey());
    }

    @Test
    void convertToJavaDataUsesDefaultFormat() throws ParseException {
        Calendar calendar =
                converter.convertToJavaData(new ReadCellData<>("2026-11-30 12:34:56"), null, GLOBAL_CONFIGURATION);

        Assertions.assertEquals(2026, calendar.get(Calendar.YEAR));
        Assertions.assertEquals(Calendar.NOVEMBER, calendar.get(Calendar.MONTH));
        Assertions.assertEquals(30, calendar.get(Calendar.DAY_OF_MONTH));
        Assertions.assertEquals(12, calendar.get(Calendar.HOUR_OF_DAY));
        Assertions.assertEquals(34, calendar.get(Calendar.MINUTE));
        Assertions.assertEquals(56, calendar.get(Calendar.SECOND));
    }

    @Test
    void convertToJavaDataHonorsConfiguredFormatAndLocale() throws ParseException {
        ExcelContentProperty contentProperty = new ExcelContentProperty();
        contentProperty.setDateTimeFormatProperty(new DateTimeFormatProperty("dd MMMM yyyy", null));
        GlobalConfiguration german = new GlobalConfiguration();
        german.setLocale(Locale.GERMAN);

        Calendar calendar = converter.convertToJavaData(new ReadCellData<>("30 März 2026"), contentProperty, german);

        Assertions.assertEquals(2026, calendar.get(Calendar.YEAR));
        Assertions.assertEquals(Calendar.MARCH, calendar.get(Calendar.MONTH));
        Assertions.assertEquals(30, calendar.get(Calendar.DAY_OF_MONTH));

        WriteCellData<?> cellData = converter.convertToExcelData(calendar, contentProperty, german);
        Assertions.assertEquals("30 März 2026", cellData.getStringValue());
    }

    @Test
    void convertToJavaDataRejectsInvalidText() {
        Assertions.assertThrows(
                ParseException.class,
                () -> converter.convertToJavaData(new ReadCellData<>("not-a-date"), null, GLOBAL_CONFIGURATION));
    }

    @Test
    void convertToExcelDataWritesFormattedString() {
        Calendar calendar = Calendar.getInstance();
        calendar.clear();
        calendar.set(2026, Calendar.NOVEMBER, 30, 12, 34, 56);

        WriteCellData<?> cellData = converter.convertToExcelData(calendar, null, GLOBAL_CONFIGURATION);

        Assertions.assertEquals("2026-11-30 12:34:56", cellData.getStringValue());
    }
}
