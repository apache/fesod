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

package org.apache.fesod.sheet.read;

import java.io.File;
import java.io.FileOutputStream;
import java.util.List;
import java.util.Map;
import org.apache.fesod.sheet.FesodSheet;
import org.apache.fesod.sheet.testkit.Tags;
import org.apache.fesod.sheet.testkit.base.AbstractExcelTest;
import org.apache.fesod.sheet.testkit.enums.ExcelFormat;
import org.apache.fesod.sheet.util.DateUtils;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Reading a date-formatted cell as text gives what Excel shows, including a fraction of a second when the format
 * has one.
 */
@Tag(Tags.READ)
public class FractionOfSecondCellReadTest extends AbstractExcelTest {

    @BeforeEach
    void clearDateDetectionCache() {
        // The date-detection cache is keyed by format index alone, and the first custom format of a workbook
        // always takes the same index, whatever earlier tests stored for it.
        DateUtils.removeThreadLocalCache();
    }

    @Test
    void readsTheFractionOfASecondACellFormatShows() throws Exception {
        File file = createTempFile("fractionOfSecond", ExcelFormat.XLSX);
        writeTimeCell(file, 45000.5 + 0.123 / 86400, "hh:mm:ss.000");
        File wholeSeconds = createTempFile("wholeSeconds", ExcelFormat.XLSX);
        writeTimeCell(wholeSeconds, 45000.5 + 0.499 / 86400, "hh:mm:ss");

        Assertions.assertEquals("12:00:00.123", readFirstCell(file));
        Assertions.assertEquals("12:00:00", readFirstCell(wholeSeconds));
    }

    private void writeTimeCell(File file, double serial, String formatString) throws Exception {
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            CellStyle style = workbook.createCellStyle();
            style.setDataFormat(workbook.createDataFormat().getFormat(formatString));
            Cell cell = workbook.createSheet("s").createRow(0).createCell(0);
            cell.setCellValue(serial);
            cell.setCellStyle(style);
            try (FileOutputStream out = new FileOutputStream(file)) {
                workbook.write(out);
            }
        }
    }

    private String readFirstCell(File file) {
        List<Map<Integer, String>> rows =
                FesodSheet.read(file).sheet().headRowNumber(0).doReadSync();
        return rows.get(0).get(0);
    }
}
