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

import java.io.File;
import java.util.Arrays;
import java.util.Collections;
import java.util.Currency;
import java.util.List;
import lombok.Data;
import org.apache.fesod.sheet.exception.ExcelDataConvertException;
import org.apache.fesod.sheet.testkit.Tags;
import org.apache.fesod.sheet.testkit.base.AbstractExcelTest;
import org.apache.fesod.sheet.testkit.enums.ExcelFormat;
import org.apache.fesod.sheet.testkit.helpers.RoundTripHelper;
import org.apache.fesod.sheet.testkit.params.ExcelFormatSource;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;

@Tag(Tags.ROUND_TRIP)
class CurrencyConverterRoundTripTest extends AbstractExcelTest {

    @ParameterizedTest
    @ExcelFormatSource
    void roundTripsCurrencyAndNullFieldsWithoutCustomRegistration(ExcelFormat format) throws Exception {
        File file = createTempFile(format);
        CurrencyData first = new CurrencyData();
        first.setCurrency(Currency.getInstance("CNY"));
        first.setLabel("populated");
        CurrencyData second = new CurrencyData();
        second.setCurrency(Currency.getInstance("USD"));
        second.setLabel("USD");
        CurrencyData third = new CurrencyData();
        third.setLabel("null currency");
        List<CurrencyData> expected = Arrays.asList(first, second, third);
        Assertions.assertEquals(expected, RoundTripHelper.writeAndRead(file, CurrencyData.class, expected));
        List<StringData> strings = RoundTripHelper.read(file, StringData.class);
        Assertions.assertEquals("CNY", strings.get(0).getCurrency());
        Assertions.assertEquals("USD", strings.get(1).getCurrency());
    }

    @ParameterizedTest
    @ExcelFormatSource
    void readsTrimmedCaseInsensitiveAndBlankCells(ExcelFormat format) throws Exception {
        File file = createTempFile(format);
        StringData first = new StringData();
        first.setCurrency(" cny ");
        first.setLabel("trimmed lowercase");
        StringData second = new StringData();
        second.setCurrency("");
        second.setLabel("blank currency");
        RoundTripHelper.write(file, StringData.class, Arrays.asList(first, second));
        List<CurrencyData> rows = RoundTripHelper.read(file, CurrencyData.class);
        Assertions.assertEquals(2, rows.size());
        Assertions.assertEquals(Currency.getInstance("CNY"), rows.get(0).getCurrency());
        Assertions.assertNull(rows.get(1).getCurrency());
    }

    @ParameterizedTest
    @ExcelFormatSource
    void reportsInvalidCellAsConversionFailure(ExcelFormat format) throws Exception {
        File file = createTempFile(format);
        StringData row = new StringData();
        row.setCurrency("not-a-currency");
        row.setLabel("invalid");
        RoundTripHelper.write(file, StringData.class, Collections.singletonList(row));
        ExcelDataConvertException error = Assertions.assertThrows(
                ExcelDataConvertException.class, () -> RoundTripHelper.read(file, CurrencyData.class));
        Assertions.assertInstanceOf(IllegalArgumentException.class, error.getCause());
    }

    @Data
    public static class CurrencyData {
        private Currency currency;
        private String label;
    }

    @Data
    public static class StringData {
        private String currency;
        private String label;
    }
}
