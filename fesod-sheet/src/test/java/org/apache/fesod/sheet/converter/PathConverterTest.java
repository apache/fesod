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

package org.apache.fesod.sheet.converter;

import java.nio.file.Path;
import java.nio.file.Paths;
import org.apache.fesod.sheet.converters.path.PathStringConverter;
import org.apache.fesod.sheet.enums.CellDataTypeEnum;
import org.apache.fesod.sheet.metadata.GlobalConfiguration;
import org.apache.fesod.sheet.metadata.data.ReadCellData;
import org.apache.fesod.sheet.metadata.data.WriteCellData;
import org.apache.fesod.sheet.testkit.Tags;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

@Tag(Tags.UNIT)
class PathConverterTest {

    private static final String TEXT = "docs/reports/2026/report.xlsx";
    private final PathStringConverter converter = new PathStringConverter();
    private final GlobalConfiguration configuration = new GlobalConfiguration();

    @Test
    void supportsPathStrings() {
        Assertions.assertEquals(Path.class, converter.supportJavaTypeKey());
        Assertions.assertEquals(CellDataTypeEnum.STRING, converter.supportExcelTypeKey());
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                TEXT,
                "report.xlsx",
                ".",
                "..",
                "../shared/data.csv",
                "./docs/report.xlsx",
                "docs/./nested/../report.xlsx",
                "/var/data/report.xlsx",
                "docs/my report (final).xlsx"
            })
    void readsAndWritesPaths(String input) {
        Path value = converter.convertToJavaData(new ReadCellData<>(input), null, configuration);
        Assertions.assertEquals(Paths.get(input), value);
        WriteCellData<?> cell = converter.convertToExcelData(value, null, configuration);
        Assertions.assertEquals(CellDataTypeEnum.STRING, cell.getType());
        Assertions.assertEquals(Paths.get(input).toString(), cell.getStringValue());
        Assertions.assertEquals(
                value, converter.convertToJavaData(new ReadCellData<>(cell.getStringValue()), null, configuration));
    }

    @Test
    void writesPathUsingToString() {
        Path value = Paths.get("docs", "reports", "report.xlsx");
        WriteCellData<?> cell = converter.convertToExcelData(value, null, configuration);
        Assertions.assertEquals(CellDataTypeEnum.STRING, cell.getType());
        Assertions.assertEquals(value.toString(), cell.getStringValue());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " ", "\t\r\n", "\u2003"})
    void readsBlankStringAsMissingValue(String input) {
        ReadCellData<String> cell = new ReadCellData<>();
        cell.setStringValue(input);
        Assertions.assertNull(converter.convertToJavaData(cell, null, configuration));
    }

    @ParameterizedTest
    @ValueSource(strings = {" " + TEXT, TEXT + " ", "\t" + TEXT + "\r\n"})
    void trimsWhitespaceBeforeParsing(String input) {
        Assertions.assertEquals(
                Paths.get(TEXT), converter.convertToJavaData(new ReadCellData<>(input), null, configuration));
    }
}
