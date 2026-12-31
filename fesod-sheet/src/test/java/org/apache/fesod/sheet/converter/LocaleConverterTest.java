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

import java.util.IllformedLocaleException;
import java.util.Locale;
import org.apache.fesod.sheet.converters.locale.LocaleStringConverter;
import org.apache.fesod.sheet.enums.CellDataTypeEnum;
import org.apache.fesod.sheet.metadata.GlobalConfiguration;
import org.apache.fesod.sheet.metadata.data.ReadCellData;
import org.apache.fesod.sheet.metadata.data.WriteCellData;
import org.apache.fesod.sheet.testkit.Tags;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

@Tag(Tags.UNIT)
class LocaleConverterTest {

    private final LocaleStringConverter converter = new LocaleStringConverter();
    private final GlobalConfiguration configuration = new GlobalConfiguration();

    @Test
    void supportsLocaleStrings() {
        Assertions.assertEquals(Locale.class, converter.supportJavaTypeKey());
        Assertions.assertEquals(CellDataTypeEnum.STRING, converter.supportExcelTypeKey());
    }

    @ParameterizedTest
    @CsvSource({"ko-KR, ko, KR", "en-US, en, US", "ko, ko, ''", "es-419, es, 419", "und, '', ''"})
    void readsAndWritesLanguageTags(String tag, String language, String country) {
        Locale value = converter.convertToJavaData(new ReadCellData<>(tag), null, configuration);
        Assertions.assertEquals(new Locale(language, country), value);

        WriteCellData<?> cell = converter.convertToExcelData(value, null, configuration);
        Assertions.assertEquals(CellDataTypeEnum.STRING, cell.getType());
        Assertions.assertEquals(tag, cell.getStringValue());
    }

    @ParameterizedTest
    @CsvSource({"KO-kr, ko-KR", "zh-hant-tw, zh-Hant-TW", "th-th-u-nu-thai, th-TH-u-nu-thai"})
    void normalizesTagCase(String input, String expected) {
        Locale value = converter.convertToJavaData(new ReadCellData<>(input), null, configuration);
        Assertions.assertEquals(
                expected,
                converter.convertToExcelData(value, null, configuration).getStringValue());
    }

    @ParameterizedTest
    @ValueSource(strings = {"ko_KR", "ko-", "ko--KR", "ko-KR-!", "k", "not a locale"})
    void rejectsInvalidInput(String input) {
        Assertions.assertThrows(
                IllformedLocaleException.class,
                () -> converter.convertToJavaData(new ReadCellData<>(input), null, configuration));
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
    @ValueSource(strings = {" ko-KR", "ko-KR ", "\tko-KR\r\n"})
    void trimsWhitespaceBeforeParsing(String input) {
        Assertions.assertEquals(
                Locale.KOREA, converter.convertToJavaData(new ReadCellData<>(input), null, configuration));
    }
}
