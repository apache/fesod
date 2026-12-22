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

package org.apache.fesod.sheet.read.listener;

import java.io.File;
import java.io.FileOutputStream;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.Accessors;
import org.apache.fesod.sheet.FesodSheet;
import org.apache.fesod.sheet.annotation.ExcelProperty;
import org.apache.fesod.sheet.enums.ReadDefaultReturnEnum;
import org.apache.fesod.sheet.metadata.data.ReadCellData;
import org.apache.fesod.sheet.testkit.Tags;
import org.apache.fesod.sheet.testkit.base.AbstractExcelTest;
import org.apache.fesod.sheet.testkit.enums.ExcelFormat;
import org.apache.fesod.sheet.testkit.helpers.RoundTripHelper;
import org.apache.fesod.sheet.testkit.params.ExcelFormatSource;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;

/**
 * Tests the field-assignment fallback in {@link ModelBuildEventListener} for models whose mapped
 * property has no standard JavaBeans setter.
 */
@Tag(Tags.ROUND_TRIP)
class ModelBuildEventListenerTest extends AbstractExcelTest {

    @Getter
    public static class GetterOnlyData {
        @ExcelProperty("name")
        public String name;
    }

    public static class InheritedGetterOnlyData extends GetterOnlyData {}

    @Getter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PrivateGetterOnlyData {
        @ExcelProperty("name")
        private String name;
    }

    @Setter
    @Getter
    @NoArgsConstructor
    @AllArgsConstructor
    @Accessors(chain = true)
    public static class FluentSetterData {
        @ExcelProperty("name")
        private String name;
    }

    @Getter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class NonStandardSetterData {
        @ExcelProperty("name")
        private String name;

        public String setName(String name) {
            return this.name = name;
        }
    }

    @ParameterizedTest
    @ExcelFormatSource
    void shouldAssignFieldValueDirectlyWhenSetterIsMissing(ExcelFormat format) throws Exception {
        GetterOnlyData out = new GetterOnlyData();
        out.name = "hello";
        List<GetterOnlyData> result = RoundTripHelper.writeAndRead(
                createTempFile(format), GetterOnlyData.class, Collections.singletonList(out));

        Assertions.assertEquals("hello", result.get(0).getName());
    }

    @ParameterizedTest
    @ExcelFormatSource
    void shouldAssignInheritedFieldValueWhenSetterIsMissing(ExcelFormat format) throws Exception {
        GetterOnlyData out = new GetterOnlyData();
        out.name = "hello";
        List<InheritedGetterOnlyData> result = RoundTripHelper.writeAndRead(
                createTempFile(format),
                GetterOnlyData.class,
                Collections.singletonList(out),
                InheritedGetterOnlyData.class);

        Assertions.assertEquals("hello", result.get(0).getName());
    }

    @ParameterizedTest
    @ExcelFormatSource
    void shouldAssignPrivateFieldValueWhenSetterIsMissing(ExcelFormat format) throws Exception {
        List<PrivateGetterOnlyData> result = RoundTripHelper.writeAndRead(
                createTempFile(format),
                PrivateGetterOnlyData.class,
                Collections.singletonList(new PrivateGetterOnlyData("hello")));

        Assertions.assertEquals("hello", result.get(0).getName());
    }

    @ParameterizedTest
    @ExcelFormatSource
    void shouldAssignFieldValueWhenSetterIsFluent(ExcelFormat format) throws Exception {
        List<FluentSetterData> result = RoundTripHelper.writeAndRead(
                createTempFile(format),
                FluentSetterData.class,
                Collections.singletonList(new FluentSetterData("hello")));

        Assertions.assertEquals("hello", result.get(0).getName());
    }

    @ParameterizedTest
    @ExcelFormatSource
    void shouldAssignFieldValueWhenSetterIsNonStandard(ExcelFormat format) throws Exception {
        List<NonStandardSetterData> result = RoundTripHelper.writeAndRead(
                createTempFile(format),
                NonStandardSetterData.class,
                Collections.singletonList(new NonStandardSetterData("hello")));

        Assertions.assertEquals("hello", result.get(0).getName());
    }

    /**
     * An exclamation-escaped date format means the same as its backslash twin, so a numeric cell styled
     * with {@code yyyy!-MM!-dd} must bind as {@link LocalDateTime} exactly like {@code yyyy\-MM\-dd},
     * while a plain number format still binds as {@link BigDecimal}.
     */
    @Test
    void bindsExclamationEscapedDateCellsLikeTheirBackslashTwin() throws Exception {
        File exclamationFile = createTempFile("exclamationDate", ExcelFormat.XLSX);
        File backslashFile = createTempFile("backslashDate", ExcelFormat.XLSX);
        File numberFile = createTempFile("plainNumber", ExcelFormat.XLSX);
        writeStyledSerial(exclamationFile, "yyyy!-MM!-dd");
        writeStyledSerial(backslashFile, "yyyy\\-MM\\-dd");
        writeStyledSerial(numberFile, "0.00");

        Assertions.assertEquals(
                LocalDateTime.class, firstCellData(exclamationFile).getData().getClass());
        Assertions.assertEquals(
                LocalDateTime.class, firstCellData(backslashFile).getData().getClass());
        Assertions.assertEquals(
                BigDecimal.class, firstCellData(numberFile).getData().getClass());
    }

    private void writeStyledSerial(File file, String formatString) throws Exception {
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            CellStyle style = workbook.createCellStyle();
            style.setDataFormat(workbook.createDataFormat().getFormat(formatString));
            Row row = workbook.createSheet("s").createRow(0);
            Cell cell = row.createCell(0);
            cell.setCellValue(45000.0);
            cell.setCellStyle(style);
            try (FileOutputStream out = new FileOutputStream(file)) {
                workbook.write(out);
            }
        }
    }

    private ReadCellData<?> firstCellData(File file) {
        List<Map<Integer, Object>> rows = FesodSheet.read(file)
                .readDefaultReturn(ReadDefaultReturnEnum.READ_CELL_DATA)
                .sheet()
                .headRowNumber(0)
                .doReadSync();
        return (ReadCellData<?>) rows.get(0).get(0);
    }
}
