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
import java.util.Arrays;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.apache.fesod.sheet.annotation.ExcelProperty;
import org.apache.fesod.sheet.testkit.Tags;
import org.apache.fesod.sheet.testkit.base.AbstractExcelTest;
import org.apache.fesod.sheet.testkit.enums.ExcelFormat;
import org.apache.fesod.sheet.testkit.helpers.RoundTripHelper;
import org.apache.fesod.sheet.testkit.params.ExcelFormatSource;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;

/**
 * Round-trip tests for {@link org.apache.fesod.sheet.converters.path.PathStringConverter} over all Excel formats.
 */
@Tag(Tags.ROUND_TRIP)
public class PathConverterDataTest extends AbstractExcelTest {

    @ParameterizedTest
    @ExcelFormatSource
    void readAndWritePath(ExcelFormat format) throws Exception {
        List<PathData> data = Arrays.asList(
                new PathData("relative", Paths.get("docs", "reports", "report.xlsx")),
                new PathData("parent", Paths.get("..", "shared", "data.csv")),
                new PathData("absolute", Paths.get(System.getProperty("java.io.tmpdir"), "fesod", "report.xlsx")),
                new PathData("missing", null));

        List<PathData> result = RoundTripHelper.writeAndRead(createTempFile(format), PathData.class, data);

        Assertions.assertEquals(data, result);
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PathData {
        @ExcelProperty("name")
        private String name;

        @ExcelProperty("path")
        private Path path;
    }
}
