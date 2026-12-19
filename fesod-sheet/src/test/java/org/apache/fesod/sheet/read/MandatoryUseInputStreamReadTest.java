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
import java.io.FileInputStream;
import java.io.InputStream;
import java.util.List;
import org.apache.fesod.sheet.FesodSheet;
import org.apache.fesod.sheet.testkit.Tags;
import org.apache.fesod.sheet.testkit.base.AbstractExcelTest;
import org.apache.fesod.sheet.testkit.builders.TestDataBuilder;
import org.apache.fesod.sheet.testkit.enums.ExcelFormat;
import org.apache.fesod.sheet.testkit.models.SimpleData;
import org.apache.fesod.sheet.testkit.params.ExcelFormatSource;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;

/**
 * {@code mandatoryUseInputStream} only decides whether an input stream is transferred to a temporary file. Nothing is
 * transferred when the data source is a file, so a file has to be read in every format whatever the flag says.
 */
@Tag(Tags.READ)
public class MandatoryUseInputStreamReadTest extends AbstractExcelTest {

    @ParameterizedTest
    @ExcelFormatSource
    void readingAFileWithAMandatoryInputStream(ExcelFormat format) throws Exception {
        File file = createTempFile(format);
        write(file);

        List<SimpleData> rows = FesodSheet.read(file, SimpleData.class, null)
                .mandatoryUseInputStream(Boolean.TRUE)
                .sheet()
                .doReadSync();

        assertRows(rows);
    }

    @ParameterizedTest
    @ExcelFormatSource
    void readingAStreamWithAMandatoryInputStream(ExcelFormat format) throws Exception {
        File file = createTempFile(format);
        write(file);
        List<SimpleData> rows;
        try (InputStream inputStream = new FileInputStream(file)) {
            rows = FesodSheet.read(inputStream, SimpleData.class, null)
                    .excelType(format.toExcelTypeEnum())
                    .mandatoryUseInputStream(Boolean.TRUE)
                    .sheet()
                    .doReadSync();
        }

        assertRows(rows);
    }

    @ParameterizedTest
    @ExcelFormatSource
    void readingAFileWithoutAMandatoryInputStream(ExcelFormat format) throws Exception {
        File file = createTempFile(format);
        write(file);

        List<SimpleData> rows =
                FesodSheet.read(file, SimpleData.class, null).sheet().doReadSync();

        assertRows(rows);
    }

    private void write(File file) {
        FesodSheet.write(file, SimpleData.class).sheet().doWrite(TestDataBuilder.simpleDataWithAge(10));
    }

    private void assertRows(List<SimpleData> rows) {
        Assertions.assertEquals(10, rows.size());
        Assertions.assertEquals("Name0", rows.get(0).getName());
        Assertions.assertEquals(0, (int) rows.get(0).getAge());
    }
}
