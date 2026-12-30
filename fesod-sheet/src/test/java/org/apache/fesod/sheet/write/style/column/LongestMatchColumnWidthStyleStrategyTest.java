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

package org.apache.fesod.sheet.write.style.column;

import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.apache.fesod.sheet.FesodSheet;
import org.apache.fesod.sheet.testkit.Tags;
import org.apache.fesod.sheet.testkit.base.AbstractExcelTest;
import org.apache.fesod.sheet.testkit.enums.ExcelFormat;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag(Tags.WRITE)
class LongestMatchColumnWidthStyleStrategyTest extends AbstractExcelTest {

    private int[] writeAndReadColumnWidths(List<List<String>> head, List<List<String>> rows) throws IOException {
        File file = createTempFile("longest-match-column-width", ExcelFormat.XLSX);
        FesodSheet.write(file)
                .head(head)
                .registerWriteHandler(new LongestMatchColumnWidthStyleStrategy())
                .sheet()
                .doWrite(rows);
        int[] columnWidths = new int[head.size()];
        try (Workbook workbook = WorkbookFactory.create(file)) {
            Sheet sheet = workbook.getSheetAt(0);
            for (int i = 0; i < columnWidths.length; i++) {
                columnWidths[i] = sheet.getColumnWidth(i);
            }
        }
        return columnWidths;
    }

    @Test
    void allEmptyColumn_doesNotSetColumnWidthToZero() throws IOException {
        int[] columnWidths = writeAndReadColumnWidths(
                Arrays.asList(Collections.singletonList(""), Collections.singletonList("Name")),
                Arrays.asList(Arrays.asList("", "Bob"), Arrays.asList("", "Alice")));

        Assertions.assertTrue(columnWidths[0] > 0);
        Assertions.assertEquals(5 * 256, columnWidths[1]);
    }

    @Test
    void emptyHeadAndRowsFollowedByData_stillSetsColumnWidth() throws IOException {
        int[] columnWidths = writeAndReadColumnWidths(
                Collections.singletonList(Collections.singletonList("")),
                Arrays.asList(Collections.singletonList(""), Collections.singletonList("longer-value")));

        Assertions.assertEquals("longer-value".length() * 256, columnWidths[0]);
    }

    @Test
    void nonEmptyColumn_setsWidthFromLongestValue() throws IOException {
        int[] columnWidths = writeAndReadColumnWidths(
                Collections.singletonList(Collections.singletonList("Name")),
                Arrays.asList(Collections.singletonList("Bob"), Collections.singletonList("Alice")));

        Assertions.assertEquals(5 * 256, columnWidths[0]);
    }
}
