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
import org.apache.fesod.sheet.converters.Converter;
import org.apache.fesod.sheet.enums.CellDataTypeEnum;
import org.apache.fesod.sheet.metadata.GlobalConfiguration;
import org.apache.fesod.sheet.metadata.data.ReadCellData;
import org.apache.fesod.sheet.metadata.data.WriteCellData;
import org.apache.fesod.sheet.metadata.property.ExcelContentProperty;
import org.apache.fesod.sheet.util.DateUtils;
import org.apache.poi.ss.usermodel.DateUtil;

/**
 * Calendar and number converter.
 *
 * <p>Excel numeric dates are zone-less; parsed values are returned as a {@link Calendar} using POI's
 * {@code LocaleUtil} user timezone (the JVM default unless overridden), and numeric output uses the instant of
 * the input Calendar.
 */
public class CalendarNumberConverter implements Converter<Calendar> {

    @Override
    public Class<?> supportJavaTypeKey() {
        return Calendar.class;
    }

    @Override
    public CellDataTypeEnum supportExcelTypeKey() {
        return CellDataTypeEnum.NUMBER;
    }

    @Override
    public Calendar convertToJavaData(
            ReadCellData<?> cellData, ExcelContentProperty contentProperty, GlobalConfiguration globalConfiguration) {
        return DateUtils.getJavaCalendar(
                cellData.getNumberValue().doubleValue(),
                DateUtils.isDate1904(contentProperty, globalConfiguration),
                null,
                true);
    }

    @Override
    public WriteCellData<?> convertToExcelData(
            Calendar value, ExcelContentProperty contentProperty, GlobalConfiguration globalConfiguration) {
        return new WriteCellData<>(BigDecimal.valueOf(
                DateUtil.getExcelDate(value.getTime(), DateUtils.isDate1904(contentProperty, globalConfiguration))));
    }
}
