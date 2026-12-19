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

package org.apache.fesod.sheet.sheet;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.apache.fesod.sheet.ExcelWriter;
import org.apache.fesod.sheet.FesodSheet;
import org.apache.fesod.sheet.testkit.Tags;
import org.apache.fesod.sheet.testkit.base.AbstractExcelTest;
import org.apache.fesod.sheet.testkit.enums.ExcelFormat;
import org.apache.fesod.sheet.testkit.params.ExcelFormatSource;
import org.apache.fesod.sheet.testkit.params.FormatScope;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;

/**
 * A sheet of a template that is addressed by its index keeps the name it has in the template, whatever name is
 * passed along with the index. Writing to such a sheet must not fail when the sheets are ordered at the end of the
 * write.
 */
@Tag(Tags.WRITE)
public class TemplateSheetOrderTest extends AbstractExcelTest {

    private static final List<List<Object>> ROWS = Collections.singletonList(Arrays.asList("value0", "value1"));

    // The template has one row, so the written rows start at the next one.
    private static final int FIRST_WRITTEN_ROW = 1;

    @ParameterizedTest
    @ExcelFormatSource(FormatScope.BINARY)
    void writingToATemplateSheetAddressedByIndexWithAnotherName(ExcelFormat format) throws Exception {
        File template = createTemplate(format, "Template");
        File file = createTempFile("templateSheetIndex", format);

        FesodSheet.write(file).withTemplate(template).sheet(0, "Data").doWrite(ROWS);

        Assertions.assertEquals(
                Collections.singletonList("Template"), sheetNames(file), "the template sheet keeps its name");
        Assertions.assertEquals("value0", readCell(file, "Template", FIRST_WRITTEN_ROW, 0), "the row is written");
        Assertions.assertEquals("value1", readCell(file, "Template", FIRST_WRITTEN_ROW, 1), "the row is written");
    }

    @ParameterizedTest
    @ExcelFormatSource(FormatScope.BINARY)
    void fillingATemplateSheetAddressedByIndexWithAnotherName(ExcelFormat format) throws Exception {
        File template = createTemplate(format, "Template");
        File file = createTempFile("templateSheetIndexFill", format);
        Map<String, Object> data = new HashMap<>();
        data.put("a", "filled");

        FesodSheet.write(file).withTemplate(template).sheet(0, "Data").doFill(data);

        Assertions.assertEquals(
                Collections.singletonList("Template"), sheetNames(file), "the template sheet keeps its name");
        Assertions.assertEquals("filled", readCell(file, "Template", 0, 0), "the placeholder is filled");
    }

    @ParameterizedTest
    @ExcelFormatSource(FormatScope.BINARY)
    void writingToSeveralTemplateSheetsAddressedByIndexWithOtherNames(ExcelFormat format) throws Exception {
        File template = createTemplate(format, "T0", "T1");
        File file = createTempFile("templateSheetsIndex", format);

        ExcelWriter writer = FesodSheet.write(file).withTemplate(template).build();
        writer.write(ROWS, FesodSheet.writerSheet(1, "Report").build());
        writer.write(ROWS, FesodSheet.writerSheet(0, "Summary").build());
        writer.finish();

        Assertions.assertEquals(
                Arrays.asList("T0", "T1"),
                sheetNames(file),
                "the sheets are ordered by the index they were addressed with");
        Assertions.assertEquals("value0", readCell(file, "T0", FIRST_WRITTEN_ROW, 0), "T0 is written");
        Assertions.assertEquals("value0", readCell(file, "T1", FIRST_WRITTEN_ROW, 0), "T1 is written");
    }

    @ParameterizedTest
    @ExcelFormatSource(FormatScope.BINARY)
    void writingToTemplateSheetsAddressedByIndexWithTheirNames(ExcelFormat format) throws Exception {
        File template = createTemplate(format, "T0", "T1");
        File file = createTempFile("templateSheetsName", format);

        ExcelWriter writer = FesodSheet.write(file).withTemplate(template).build();
        writer.write(ROWS, FesodSheet.writerSheet(1, "T1").build());
        writer.write(ROWS, FesodSheet.writerSheet(0, "T0").build());
        writer.finish();

        Assertions.assertEquals(Arrays.asList("T0", "T1"), sheetNames(file), "the template order is kept");
        Assertions.assertEquals("value0", readCell(file, "T0", FIRST_WRITTEN_ROW, 0), "T0 is written");
        Assertions.assertEquals("value0", readCell(file, "T1", FIRST_WRITTEN_ROW, 0), "T1 is written");
    }

    private File createTemplate(ExcelFormat format, String... sheetNames) throws Exception {
        File template = createTempFile("sheetOrderTemplate", format);
        try (Workbook workbook = format == ExcelFormat.XLS ? new HSSFWorkbook() : new XSSFWorkbook()) {
            for (String sheetName : sheetNames) {
                workbook.createSheet(sheetName).createRow(0).createCell(0).setCellValue("{a}");
            }
            try (FileOutputStream out = new FileOutputStream(template)) {
                workbook.write(out);
            }
        }
        return template;
    }

    private static List<String> sheetNames(File file) throws Exception {
        List<String> names = new ArrayList<>();
        try (Workbook workbook = WorkbookFactory.create(file)) {
            for (int i = 0; i < workbook.getNumberOfSheets(); i++) {
                names.add(workbook.getSheetName(i));
            }
        }
        return names;
    }

    private static String readCell(File file, String sheetName, int rowIndex, int columnIndex) throws Exception {
        try (Workbook workbook = WorkbookFactory.create(file)) {
            Cell cell = workbook.getSheet(sheetName).getRow(rowIndex).getCell(columnIndex);
            return cell == null ? null : cell.getStringCellValue();
        }
    }
}
