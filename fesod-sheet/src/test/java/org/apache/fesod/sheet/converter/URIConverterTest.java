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

import java.net.URI;
import org.apache.fesod.sheet.converters.uri.URIStringConverter;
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
class URIConverterTest {

    private static final String TEXT = "https://example.com/path/to/page?q=1#section";
    private final URIStringConverter converter = new URIStringConverter();
    private final GlobalConfiguration configuration = new GlobalConfiguration();

    @Test
    void supportsUriStrings() {
        Assertions.assertEquals(URI.class, converter.supportJavaTypeKey());
        Assertions.assertEquals(CellDataTypeEnum.STRING, converter.supportExcelTypeKey());
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                TEXT,
                "HTTPS://Example.COM/Path/To/Page",
                "mailto:someone@example.com",
                "urn:isbn:9780134685991",
                "/absolute/path/to/page?q=1#section",
                "relative/path/to/page",
                "../parent/page",
                "//example.com/network-path"
            })
    void readsAndWritesUris(String input) {
        URI value = converter.convertToJavaData(new ReadCellData<>(input), null, configuration);
        Assertions.assertEquals(URI.create(input), value);
        WriteCellData<?> cell = converter.convertToExcelData(value, null, configuration);
        Assertions.assertEquals(CellDataTypeEnum.STRING, cell.getType());
        Assertions.assertEquals(input, cell.getStringValue());
    }

    @Test
    void writesUriUsingToString() {
        WriteCellData<?> cell = converter.convertToExcelData(URI.create(TEXT), null, configuration);
        Assertions.assertEquals(CellDataTypeEnum.STRING, cell.getType());
        Assertions.assertEquals(TEXT, cell.getStringValue());
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "https://example.com/a b",
                "http://exa mple.com",
                "{not-a-uri}",
                "https://example.com/%zz",
                "relative\\path"
            })
    void rejectsInvalidInput(String input) {
        Assertions.assertThrows(
                IllegalArgumentException.class,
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
    @ValueSource(strings = {" " + TEXT, TEXT + " ", "\t" + TEXT + "\r\n"})
    void trimsWhitespaceBeforeParsing(String input) {
        Assertions.assertEquals(
                URI.create(TEXT), converter.convertToJavaData(new ReadCellData<>(input), null, configuration));
    }
}
