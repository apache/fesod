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

package org.apache.fesod.sheet.style;

import java.io.File;
import java.util.Arrays;
import java.util.Collections;
import org.apache.fesod.sheet.FesodSheet;
import org.apache.fesod.sheet.testkit.Tags;
import org.apache.fesod.sheet.testkit.base.AbstractExcelTest;
import org.apache.fesod.sheet.testkit.enums.ExcelFormat;
import org.apache.fesod.sheet.write.style.row.SimpleRowHeightStyleStrategy;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * A row-height strategy must survive the fill flow, where rows are disposed without a relative row
 * index: a single-value fill keeps the template height instead of crashing, and the ordinary write
 * path still applies the configured heights.
 */
@Tag(Tags.ROUND_TRIP)
public class FillRowHeightTest extends AbstractExcelTest {

    /**
     * A single-value fill passes a null relative row index to the row handlers; the strategy skips
     * those rows (the template already carries their height) instead of unboxing the null index.
     */
    @Test
    void singleValueFillWithRowHeightStrategyKeepsTemplateHeight() throws Exception {
        File file = createTempFile("fillRowHeight", ExcelFormat.XLSX);
        File template = readFile("fill" + File.separator + "simple.xlsx");

        FillData fillData = new FillData();
        fillData.setName("Zhang San");
        fillData.setNumber(5.2);

        Assertions.assertDoesNotThrow(() -> FesodSheet.write(file, FillData.class)
                .withTemplate(template)
                .registerWriteHandler(new SimpleRowHeightStyleStrategy((short) 40, (short) 50))
                .sheet()
                .doFill(fillData));

        // The fill itself completed, the value landed, and the template row kept its height
        // (the strategy skips fill rows instead of stamping its configured heights on them).
        Integer filledRowIndex = null;
        try (XSSFWorkbook workbook = new XSSFWorkbook(file)) {
            for (Row row : workbook.getSheetAt(0)) {
                for (Cell cell : row) {
                    if (cell.getCellType() == CellType.STRING
                            && cell.getStringCellValue().contains("Zhang San")) {
                        filledRowIndex = row.getRowNum();
                    }
                }
            }
        }
        Assertions.assertNotNull(filledRowIndex, "the filled value must be present in the output");

        try (XSSFWorkbook templateWorkbook = new XSSFWorkbook(template);
                XSSFWorkbook workbook = new XSSFWorkbook(file)) {
            Row templateRow = templateWorkbook.getSheetAt(0).getRow(filledRowIndex);
            Row outputRow = workbook.getSheetAt(0).getRow(filledRowIndex);
            Assertions.assertEquals(
                    templateRow.getHeightInPoints(), outputRow.getHeightInPoints(), "the template height is kept");
        }
    }

    /**
     * The ordinary write path supplies a real relative row index, so the configured heights still
     * apply: head 40pt, content 50pt.
     */
    @Test
    void doWriteStillAppliesConfiguredRowHeights() throws Exception {
        File file = createTempFile("writeRowHeight", ExcelFormat.XLSX);

        FesodSheet.write(file)
                .registerWriteHandler(new SimpleRowHeightStyleStrategy((short) 40, (short) 50))
                .head(Arrays.asList(Collections.singletonList("name")))
                .sheet()
                .doWrite(Collections.singletonList(Collections.singletonList("Zhang San")));

        try (XSSFWorkbook workbook = new XSSFWorkbook(file)) {
            Assertions.assertEquals(40f, workbook.getSheetAt(0).getRow(0).getHeightInPoints());
            Assertions.assertEquals(50f, workbook.getSheetAt(0).getRow(1).getHeightInPoints());
        }
    }
}
