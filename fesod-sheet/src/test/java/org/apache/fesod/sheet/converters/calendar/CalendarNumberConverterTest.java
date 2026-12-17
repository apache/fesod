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

import java.math.BigDecimal;
import java.util.Calendar;
import org.apache.fesod.sheet.enums.CellDataTypeEnum;
import org.apache.fesod.sheet.metadata.GlobalConfiguration;
import org.apache.fesod.sheet.metadata.data.ReadCellData;
import org.apache.fesod.sheet.metadata.data.WriteCellData;
import org.apache.fesod.sheet.metadata.property.DateTimeFormatProperty;
import org.apache.fesod.sheet.metadata.property.ExcelContentProperty;
import org.apache.fesod.sheet.testkit.Tags;
import org.apache.fesod.sheet.util.DateUtils;
import org.apache.poi.ss.usermodel.DateUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Tests {@link CalendarNumberConverter}.
 */
@Tag(Tags.UNIT)
class CalendarNumberConverterTest {

    private static final GlobalConfiguration GLOBAL_CONFIGURATION = new GlobalConfiguration();
    private final CalendarNumberConverter converter = new CalendarNumberConverter();

    @AfterEach
    void tearDown() {
        DateUtils.removeThreadLocalCache();
    }

    @Test
    void supportsCalendarAndNumberKeys() {
        Assertions.assertEquals(Calendar.class, converter.supportJavaTypeKey());
        Assertions.assertEquals(CellDataTypeEnum.NUMBER, converter.supportExcelTypeKey());
    }

    @Test
    void convertToJavaDataReadsSecondAlignedSerial() {
        Calendar calendar = Calendar.getInstance();
        calendar.clear();
        calendar.set(2026, Calendar.NOVEMBER, 30, 12, 34, 56);
        double serial = DateUtil.getExcelDate(calendar.getTime());

        Calendar parsed =
                converter.convertToJavaData(new ReadCellData<>(BigDecimal.valueOf(serial)), null, GLOBAL_CONFIGURATION);

        Assertions.assertEquals(calendar.getTimeInMillis(), parsed.getTimeInMillis());
    }

    @Test
    void convertToJavaDataReturnsNullForInvalidSerial() {
        Calendar parsed =
                converter.convertToJavaData(new ReadCellData<>(BigDecimal.valueOf(-1)), null, GLOBAL_CONFIGURATION);

        Assertions.assertNull(parsed);
    }

    @Test
    void convertToJavaDataHonors1904Windowing() {
        Calendar calendar = Calendar.getInstance();
        calendar.clear();
        calendar.set(2026, Calendar.NOVEMBER, 30, 0, 0, 0);
        double serial = DateUtil.getExcelDate(calendar.getTime(), true);
        ExcelContentProperty contentProperty = new ExcelContentProperty();
        contentProperty.setDateTimeFormatProperty(new DateTimeFormatProperty(null, Boolean.TRUE));

        Calendar parsed = converter.convertToJavaData(
                new ReadCellData<>(BigDecimal.valueOf(serial)), contentProperty, GLOBAL_CONFIGURATION);

        Assertions.assertEquals(calendar.getTimeInMillis(), parsed.getTimeInMillis());
    }

    @Test
    void convertToExcelDataWritesSerial() {
        Calendar calendar = Calendar.getInstance();
        calendar.clear();
        calendar.set(2026, Calendar.NOVEMBER, 30, 12, 34, 56);

        WriteCellData<?> cellData = converter.convertToExcelData(calendar, null, GLOBAL_CONFIGURATION);

        Assertions.assertEquals(
                0, BigDecimal.valueOf(DateUtil.getExcelDate(calendar.getTime())).compareTo(cellData.getNumberValue()));
    }

    @Test
    void convertToExcelDataHonors1904Windowing() {
        Calendar calendar = Calendar.getInstance();
        calendar.clear();
        calendar.set(2026, Calendar.NOVEMBER, 30, 0, 0, 0);
        ExcelContentProperty contentProperty = new ExcelContentProperty();
        contentProperty.setDateTimeFormatProperty(new DateTimeFormatProperty(null, Boolean.TRUE));

        WriteCellData<?> cellData = converter.convertToExcelData(calendar, contentProperty, GLOBAL_CONFIGURATION);

        Assertions.assertEquals(
                0,
                BigDecimal.valueOf(DateUtil.getExcelDate(calendar.getTime(), true))
                        .compareTo(cellData.getNumberValue()));
    }
}
