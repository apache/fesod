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

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Calendar;
import org.apache.fesod.sheet.enums.CellDataTypeEnum;
import org.apache.fesod.sheet.metadata.GlobalConfiguration;
import org.apache.fesod.sheet.metadata.data.ReadCellData;
import org.apache.fesod.sheet.metadata.data.WriteCellData;
import org.apache.fesod.sheet.metadata.property.DateTimeFormatProperty;
import org.apache.fesod.sheet.metadata.property.ExcelContentProperty;
import org.apache.fesod.sheet.testkit.Tags;
import org.apache.fesod.sheet.util.DateUtils;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Tests {@link CalendarDateConverter}.
 */
@Tag(Tags.UNIT)
class CalendarDateConverterTest {

    private static final GlobalConfiguration GLOBAL_CONFIGURATION = new GlobalConfiguration();
    private final CalendarDateConverter converter = new CalendarDateConverter();

    @Test
    void supportsCalendarKey() {
        Assertions.assertEquals(Calendar.class, converter.supportJavaTypeKey());
    }

    @Test
    void convertToJavaDataIsUnsupported() {
        Assertions.assertThrows(
                UnsupportedOperationException.class,
                () -> converter.convertToJavaData(new ReadCellData<>("2026-11-30"), null, GLOBAL_CONFIGURATION));
    }

    @Test
    void convertToExcelDataUsesDefaultFormat() {
        Calendar value = calendar(2026, Calendar.NOVEMBER, 30, 12, 34, 56);

        WriteCellData<?> cellData = converter.convertToExcelData(value, null, GLOBAL_CONFIGURATION);

        Assertions.assertEquals(CellDataTypeEnum.DATE, cellData.getType());
        Assertions.assertEquals(
                LocalDateTime.ofInstant(value.getTime().toInstant(), ZoneId.systemDefault()), cellData.getDateValue());
        Assertions.assertEquals(
                DateUtils.defaultDateFormat,
                cellData.getWriteCellStyle().getDataFormatData().getFormat());
    }

    @Test
    void convertToExcelDataUsesCustomFormat() {
        Calendar value = calendar(2026, Calendar.NOVEMBER, 30, 0, 0, 0);
        ExcelContentProperty contentProperty = new ExcelContentProperty();
        contentProperty.setDateTimeFormatProperty(new DateTimeFormatProperty("yyyy/MM/dd", null));

        WriteCellData<?> cellData = converter.convertToExcelData(value, contentProperty, GLOBAL_CONFIGURATION);

        Assertions.assertEquals(
                "yyyy/MM/dd", cellData.getWriteCellStyle().getDataFormatData().getFormat());
    }

    @Test
    void convertToExcelDataRejectsNullValue() {
        Assertions.assertThrows(
                IllegalArgumentException.class, () -> converter.convertToExcelData(null, null, GLOBAL_CONFIGURATION));
    }

    private static Calendar calendar(int year, int month, int day, int hour, int minute, int second) {
        Calendar calendar = Calendar.getInstance();
        calendar.clear();
        calendar.set(year, month, day, hour, minute, second);
        return calendar;
    }
}
