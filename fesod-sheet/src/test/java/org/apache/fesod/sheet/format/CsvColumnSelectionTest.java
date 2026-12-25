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

package org.apache.fesod.sheet.format;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.apache.fesod.sheet.ExcelReader;
import org.apache.fesod.sheet.FesodSheet;
import org.apache.fesod.sheet.enums.CellDataTypeEnum;
import org.apache.fesod.sheet.event.SyncReadListener;
import org.apache.fesod.sheet.metadata.data.ReadCellData;
import org.apache.fesod.sheet.read.metadata.ReadSheet;
import org.apache.fesod.sheet.support.ExcelTypeEnum;
import org.apache.fesod.sheet.testkit.Tags;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag(Tags.READ)
@Tag(Tags.FORMAT)
class CsvColumnSelectionTest {
    @Test
    void reorderedColumnsKeepSourceOrderAndTargetCoordinates() {
        List<Map<Integer, ReadCellData<?>>> rows = readCells("a,\"b,c\",d, e ,f,g\nh,,j,\"k\nl\",m,n", 3, 1);
        assertEquals(2, rows.size());
        assertEquals(Arrays.asList(1, 0), new ArrayList<>(rows.get(0).keySet()));
        assertEquals("b,c", rows.get(0).get(1).getStringValue());
        assertEquals("e", rows.get(0).get(0).getStringValue());
        assertEquals(CellDataTypeEnum.EMPTY, rows.get(1).get(1).getType());
        ReadCellData<?> cell = rows.get(1).get(0);
        assertEquals("k\nl", cell.getStringValue());
        assertEquals(1, cell.getRowIndex());
        assertEquals(0, cell.getColumnIndex());
    }

    @Test
    void variableWidthRowsSkipMissingColumnsAndResumeSelection() {
        List<Map<Integer, ReadCellData<?>>> rows = readCells("a,b\nc,d,e,f,g,h\ni,j,k,l\nm,n,o\np,q,r,s,t,u", 5, 1);
        assertEquals(5, rows.size());
        assertEquals(Collections.singleton(1), rows.get(0).keySet());
        assertEquals("h", rows.get(1).get(0).getStringValue());
        assertEquals(Collections.singleton(1), rows.get(2).keySet());
        assertEquals("j", rows.get(2).get(1).getStringValue());
        assertEquals("n", rows.get(3).get(1).getStringValue());
        assertEquals("u", rows.get(4).get(0).getStringValue());
    }

    @Test
    void duplicateIndexesUseLastTargetAndInvalidSourcesAreSkipped() {
        List<Map<Integer, ReadCellData<?>>> rows = readCells("a,b,c,d,e,f,g,h", -1, 1, 1, 99);
        assertEquals(Collections.singleton(2), rows.get(0).keySet());
        assertEquals("b", rows.get(0).get(2).getStringValue());
    }

    @Test
    void customResolverStillReceivesEverySourceColumn() {
        List<Integer> visited = new ArrayList<>();
        ReadSheet sheet = FesodSheet.readSheet(0).headRowNumber(0).build();
        sheet.setColumnIndexResolver(index -> {
            visited.add(index);
            return index == 2 ? 0 : null;
        });
        SyncReadListener listener = new SyncReadListener();
        try (ExcelReader reader = FesodSheet.read(input("a,b,c,d"))
                .excelType(ExcelTypeEnum.CSV)
                .registerReadListener(listener)
                .build()) {
            reader.read(sheet);
        }
        assertEquals(Arrays.asList(0, 1, 2, 3), visited);
        assertEquals(Collections.singletonList(Collections.singletonMap(0, "c")), listener.getList());
    }

    // Bypass model conversion so tests can inspect the original cell order and mapped coordinates.
    private static List<Map<Integer, ReadCellData<?>>> readCells(String csv, Integer... indexes) {
        return FesodSheet.read(input(csv))
                .useDefaultListener(false)
                .csv()
                .headRowNumber(0)
                .includeColumnIndexes(Arrays.asList(indexes))
                .doReadSync();
    }

    private static ByteArrayInputStream input(String csv) {
        return new ByteArrayInputStream(csv.getBytes(StandardCharsets.UTF_8));
    }
}
