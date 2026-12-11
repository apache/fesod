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

/*
 * This file is part of the Apache Fesod project, which was derived from Alibaba EasyExcel.
 *
 * Copyright (C) 2018-2024 Alibaba Group Holding Ltd.
 */

package org.apache.fesod.sheet.converter;

import java.io.File;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.GregorianCalendar;
import java.util.List;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;
import org.apache.fesod.sheet.FesodSheet;
import org.apache.fesod.sheet.annotation.ExcelProperty;
import org.apache.fesod.sheet.annotation.format.DateTimeFormat;
import org.apache.fesod.sheet.converters.Converter;
import org.apache.fesod.sheet.enums.CellDataTypeEnum;
import org.apache.fesod.sheet.metadata.GlobalConfiguration;
import org.apache.fesod.sheet.metadata.data.ReadCellData;
import org.apache.fesod.sheet.metadata.data.WriteCellData;
import org.apache.fesod.sheet.metadata.property.ExcelContentProperty;
import org.apache.fesod.sheet.testkit.Tags;
import org.apache.fesod.sheet.testkit.base.AbstractExcelTest;
import org.apache.fesod.sheet.testkit.enums.ExcelFormat;
import org.apache.fesod.sheet.testkit.params.ExcelFormatSource;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;

/**
 * The annotations of a field are looked up by the name the bean map uses for the field. For a field whose name
 * starts with a lower case letter followed by an upper case letter, such as {@code sDate}, that name differs from
 * the Java field name ({@code SDate}), see {@code FieldUtils#resolveCglibFieldName}.
 */
@Tag(Tags.ROUND_TRIP)
public class CamelCaseFieldAnnotationTest extends AbstractExcelTest {

    private static final Date DATE = new GregorianCalendar(2024, Calendar.JANUARY, 31).getTime();

    /**
     * Adds a prefix on write and removes it on read.
     */
    public static class PrefixStringConverter implements Converter<String> {
        private static final String PREFIX = "converted:";

        @Override
        public Class<?> supportJavaTypeKey() {
            return String.class;
        }

        @Override
        public CellDataTypeEnum supportExcelTypeKey() {
            return CellDataTypeEnum.STRING;
        }

        @Override
        public String convertToJavaData(
                ReadCellData<?> cellData,
                ExcelContentProperty contentProperty,
                GlobalConfiguration globalConfiguration) {
            return cellData.getStringValue().substring(PREFIX.length());
        }

        @Override
        public WriteCellData<?> convertToExcelData(
                String value, ExcelContentProperty contentProperty, GlobalConfiguration globalConfiguration) {
            return new WriteCellData<>(PREFIX + value);
        }
    }

    @Getter
    @Setter
    public static class CamelCaseFieldData {
        // The name in the bean map is the field name
        @DateTimeFormat("yyyyMMdd")
        private Date date;

        // The names in the bean map are `SDate` and `XName`
        @DateTimeFormat("yyyyMMdd")
        private Date sDate;

        @ExcelProperty(converter = PrefixStringConverter.class)
        private String xName;
    }

    @ParameterizedTest
    @ExcelFormatSource
    void writeAppliesTheAnnotationsOfAFieldWhoseNameDiffersInTheBeanMap(ExcelFormat format) throws Exception {
        File file = createTempFile(format);
        CamelCaseFieldData data = new CamelCaseFieldData();
        data.setDate(DATE);
        data.setSDate(DATE);
        data.setXName("value");

        FesodSheet.write(file, CamelCaseFieldData.class).sheet().doWrite(Collections.singletonList(data));

        List<Map<Integer, String>> rows = FesodSheet.read(file).sheet().doReadSync();
        Map<Integer, String> row = rows.get(rows.size() - 1);
        Assertions.assertEquals("20240131", row.get(0));
        Assertions.assertEquals("20240131", row.get(1));
        Assertions.assertEquals("converted:value", row.get(2));
    }

    @ParameterizedTest
    @ExcelFormatSource
    void readAppliesTheAnnotationsOfAFieldWhoseNameDiffersInTheBeanMap(ExcelFormat format) throws Exception {
        File file = createTempFile(format);
        List<List<String>> head = Arrays.asList(Arrays.asList("date"), Arrays.asList("sDate"), Arrays.asList("xName"));
        FesodSheet.write(file)
                .head(head)
                .sheet()
                .doWrite(Collections.singletonList(Arrays.asList("20240131", "20240131", "converted:value")));

        List<CamelCaseFieldData> rows =
                FesodSheet.read(file).head(CamelCaseFieldData.class).sheet().doReadSync();

        Assertions.assertEquals(1, rows.size());
        Assertions.assertEquals(DATE, rows.get(0).getDate());
        Assertions.assertEquals(DATE, rows.get(0).getSDate());
        Assertions.assertEquals("value", rows.get(0).getXName());
    }
}
