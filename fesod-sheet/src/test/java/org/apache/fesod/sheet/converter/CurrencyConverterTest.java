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

import java.util.Currency;
import java.util.Locale;
import java.util.Map;
import org.apache.fesod.sheet.converters.Converter;
import org.apache.fesod.sheet.converters.ConverterKeyBuild;
import org.apache.fesod.sheet.converters.ConverterKeyBuild.ConverterKey;
import org.apache.fesod.sheet.converters.DefaultConverterLoader;
import org.apache.fesod.sheet.converters.currency.CurrencyStringConverter;
import org.apache.fesod.sheet.enums.CellDataTypeEnum;
import org.apache.fesod.sheet.metadata.GlobalConfiguration;
import org.apache.fesod.sheet.metadata.data.ReadCellData;
import org.apache.fesod.sheet.metadata.data.WriteCellData;
import org.apache.fesod.sheet.testkit.Tags;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

@Tag(Tags.UNIT)
class CurrencyConverterTest {

    private final CurrencyStringConverter converter = new CurrencyStringConverter();
    private final GlobalConfiguration configuration = new GlobalConfiguration();
    private final Locale defaultLocale = Locale.getDefault();

    @AfterEach
    void restoreDefaultLocale() {
        Locale.setDefault(defaultLocale);
    }

    @Test
    void supportsCurrencyStrings() {
        Assertions.assertEquals(Currency.class, converter.supportJavaTypeKey());
        Assertions.assertEquals(CellDataTypeEnum.STRING, converter.supportExcelTypeKey());
    }

    @ParameterizedTest
    @ValueSource(strings = {"CNY", "USD", "cny", "Usd"})
    void readsAndWritesIso4217CodesCaseInsensitively(String input) {
        Currency value = converter.convertToJavaData(new ReadCellData<>(input), null, configuration);
        WriteCellData<?> cell = converter.convertToExcelData(value, null, configuration);
        Assertions.assertEquals(CellDataTypeEnum.STRING, cell.getType());
        Assertions.assertEquals(input.toUpperCase(Locale.ROOT), cell.getStringValue());
    }

    @Test
    void normalizesCaseIndependentlyOfDefaultLocale() {
        Locale.setDefault(Locale.forLanguageTag("tr-TR"));
        Assertions.assertEquals(
                Currency.getInstance("IDR"),
                converter.convertToJavaData(new ReadCellData<>("idr"), null, configuration));
    }

    @ParameterizedTest
    @ValueSource(strings = {"US", "USDD", "123", "CN Y", "not-a-currency"})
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
    @ValueSource(strings = {" CNY", "CNY ", "\tCNY\r\n"})
    void trimsWhitespaceBeforeParsing(String input) {
        Assertions.assertEquals(
                Currency.getInstance("CNY"),
                converter.convertToJavaData(new ReadCellData<>(input), null, configuration));
    }

    @Test
    void registersReadDefaultWriteAndStringWriteConverters() {
        Assertions.assertInstanceOf(
                CurrencyStringConverter.class,
                DefaultConverterLoader.loadDefaultReadConverter()
                        .get(ConverterKeyBuild.buildKey(Currency.class, CellDataTypeEnum.STRING)));
        Map<ConverterKey, Converter<?>> writeConverter = DefaultConverterLoader.loadDefaultWriteConverter();
        Assertions.assertInstanceOf(
                CurrencyStringConverter.class, writeConverter.get(ConverterKeyBuild.buildKey(Currency.class)));
        Assertions.assertInstanceOf(
                CurrencyStringConverter.class,
                writeConverter.get(ConverterKeyBuild.buildKey(Currency.class, CellDataTypeEnum.STRING)));
    }
}
