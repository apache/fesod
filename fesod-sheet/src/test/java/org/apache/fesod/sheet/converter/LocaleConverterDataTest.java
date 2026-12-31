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

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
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
 * Round-trip tests for {@link org.apache.fesod.sheet.converters.locale.LocaleStringConverter} over all Excel formats.
 */
@Tag(Tags.ROUND_TRIP)
public class LocaleConverterDataTest extends AbstractExcelTest {

    @ParameterizedTest
    @ExcelFormatSource
    void readAndWriteLocale(ExcelFormat format) throws Exception {
        List<LocaleData> data = Arrays.asList(
                new LocaleData("language and country", Locale.KOREA),
                new LocaleData("language only", Locale.ENGLISH),
                new LocaleData("script", Locale.forLanguageTag("zh-Hant-TW")),
                new LocaleData("missing", null));

        List<LocaleData> result = RoundTripHelper.writeAndRead(createTempFile(format), LocaleData.class, data);

        Assertions.assertEquals(data, result);
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LocaleData {
        @ExcelProperty("name")
        private String name;

        @ExcelProperty("locale")
        private Locale locale;
    }
}
