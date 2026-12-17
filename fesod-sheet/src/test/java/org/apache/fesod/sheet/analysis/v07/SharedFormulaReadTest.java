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

package org.apache.fesod.sheet.analysis.v07;

import java.io.File;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.apache.fesod.sheet.FesodSheet;
import org.apache.fesod.sheet.enums.ReadDefaultReturnEnum;
import org.apache.fesod.sheet.metadata.data.ReadCellData;
import org.apache.fesod.sheet.testkit.Tags;
import org.apache.fesod.sheet.testkit.base.AbstractExcelTest;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Regression test for <a href="https://github.com/apache/fesod/issues/571">issue #571</a>.
 *
 * <p>Excel stores a shared formula once, on the master cell of the group, and leaves the other
 * cells with only a {@code t="shared" si="n"} marker. The reader used to return an empty formula
 * for those cells. The master formula must be translated to every follower cell by shifting the
 * relative references, while absolute references stay untouched.
 */
@Tag(Tags.READ)
class SharedFormulaReadTest extends AbstractExcelTest {

    @Test
    void readSharedFormulas() {
        File file = readFile("formula/shared_formula.xlsx");
        List<Map<Integer, ReadCellData<?>>> rows = FesodSheet.read(file)
                .headRowNumber(0)
                .readDefaultReturn(ReadDefaultReturnEnum.READ_CELL_DATA)
                .sheet()
                .doReadSync();

        Assertions.assertEquals(8, rows.size());

        // Row 2 uses plain (non-shared) formulas and must be read verbatim.
        Map<Integer, ReadCellData<?>> row2 = rows.get(1);
        assertFormula(row2, 3, "RANDBETWEEN(100,999)");
        assertFormula(row2, 4, "SUM(B2:C2)");
        assertFormula(row2, 5, "SUM($B2:$C2)");
        assertFormula(row2, 6, "SUM($B$2:$C2)");
        assertFormula(row2, 7, "SUM(B2+C2)");

        // Sheet row 3 holds the master cell of every shared group; it keeps the formula as written.
        Map<Integer, ReadCellData<?>> row3 = rows.get(2);
        assertFormula(row3, 3, "RANDBETWEEN(100,999)");
        assertFormula(row3, 4, "SUM(B3:C3)");
        assertFormula(row3, 5, "SUM($B3:$C3)");
        assertFormula(row3, 6, "SUM($B$2:$C3)");
        assertFormula(row3, 7, "SUM(B3+C3)");

        // Follower cells only carry the shared index; the reader must shift the master formula
        // to each cell. Links to other rows must move, absolute references must not.
        for (int sheetRow = 4; sheetRow <= 8; sheetRow++) {
            Map<Integer, ReadCellData<?>> row = rows.get(sheetRow - 1);
            // No relative references at all: the formula stays the same.
            assertFormula(row, 3, "RANDBETWEEN(100,999)");
            // Relative rows only.
            assertFormula(row, 4, "SUM(B" + sheetRow + ":C" + sheetRow + ")");
            // Absolute column, relative row.
            assertFormula(row, 5, "SUM($B" + sheetRow + ":$C" + sheetRow + ")");
            // Plain per-row formulas are unaffected.
            assertFormula(row, 6, "SUM($B$2:$C" + sheetRow + ")");
            // Relative rows without a range.
            assertFormula(row, 7, "SUM(B" + sheetRow + "+C" + sheetRow + ")");
        }

        // The cached value of a follower cell must still be read alongside the formula.
        Assertions.assertEquals(0, new BigDecimal("304").compareTo((BigDecimal)
                        rows.get(3).get(4).getData()));
    }

    private static void assertFormula(Map<Integer, ReadCellData<?>> row, int column, String expected) {
        ReadCellData<?> cell = row.get(column);
        Assertions.assertNotNull(cell, "missing cell at column " + column);
        Assertions.assertNotNull(cell.getFormulaData(), "missing formula at column " + column);
        Assertions.assertEquals(expected, cell.getFormulaData().getFormulaValue(), "formula at column " + column);
    }
}
