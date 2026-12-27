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

/*
 * This file is part of the Apache Fesod project, which was derived from Alibaba EasyExcel.
 *
 * Copyright (C) 2018-2024 Alibaba Group Holding Ltd.
 */

package org.apache.fesod.sheet.converter;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.fesod.sheet.FesodSheet;
import org.apache.fesod.sheet.testkit.Tags;
import org.apache.fesod.sheet.testkit.base.AbstractExcelTest;
import org.apache.fesod.sheet.testkit.builders.TestDataBuilder;
import org.apache.fesod.sheet.testkit.enums.ExcelFormat;
import org.apache.fesod.sheet.testkit.params.ExcelFormatSource;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;

/**
 * Tests for column include/exclude filtering during read and write.
 */
@Tag(Tags.ROUND_TRIP)
public class ExcludeOrIncludeDataTest extends AbstractExcelTest {

    @ParameterizedTest
    @ExcelFormatSource
    void excludeIndex(ExcelFormat format) throws Exception {
        File file = createTempFile(format);
        Set<Integer> excludeColumnIndexes = new HashSet<Integer>();
        excludeColumnIndexes.add(0);
        excludeColumnIndexes.add(3);
        FesodSheet.write(file, ExcludeOrIncludeData.class)
                .excludeColumnIndexes(excludeColumnIndexes)
                .sheet()
                .doWrite(data());
        List<Map<Integer, String>> dataMap = FesodSheet.read(file).sheet().doReadSync();
        Assertions.assertEquals(1, dataMap.size());
        Map<Integer, String> record = dataMap.get(0);
        Assertions.assertEquals(2, record.size());
        Assertions.assertEquals("column2", record.get(0));
        Assertions.assertEquals("column3", record.get(1));
    }

    @ParameterizedTest
    @ExcelFormatSource
    void excludeFieldName(ExcelFormat format) throws Exception {
        File file = createTempFile(format);
        Set<String> excludeColumnFieldNames = new HashSet<String>();
        excludeColumnFieldNames.add("column1");
        excludeColumnFieldNames.add("column3");
        excludeColumnFieldNames.add("column4");
        FesodSheet.write(file, ExcludeOrIncludeData.class)
                .excludeColumnFieldNames(excludeColumnFieldNames)
                .sheet()
                .doWrite(data());
        List<Map<Integer, String>> dataMap = FesodSheet.read(file).sheet().doReadSync();
        Assertions.assertEquals(1, dataMap.size());
        Map<Integer, String> record = dataMap.get(0);
        Assertions.assertEquals(1, record.size());
        Assertions.assertEquals("column2", record.get(0));
    }

    @ParameterizedTest
    @ExcelFormatSource
    void includeIndex(ExcelFormat format) throws Exception {
        File file = createTempFile(format);
        Set<Integer> includeColumnIndexes = new HashSet<Integer>();
        includeColumnIndexes.add(1);
        includeColumnIndexes.add(2);
        FesodSheet.write(file, ExcludeOrIncludeData.class)
                .includeColumnIndexes(includeColumnIndexes)
                .sheet()
                .doWrite(data());
        List<Map<Integer, String>> dataMap = FesodSheet.read(file).sheet().doReadSync();
        Assertions.assertEquals(1, dataMap.size());
        Map<Integer, String> record = dataMap.get(0);
        Assertions.assertEquals(2, record.size());
        Assertions.assertEquals("column2", record.get(0));
        Assertions.assertEquals("column3", record.get(1));
    }

    @ParameterizedTest
    @ExcelFormatSource
    void includeFieldName(ExcelFormat format) throws Exception {
        File file = createTempFile(format);
        Set<String> includeColumnFieldNames = new HashSet<String>();
        includeColumnFieldNames.add("column2");
        includeColumnFieldNames.add("column3");
        FesodSheet.write(file, ExcludeOrIncludeData.class)
                .sheet()
                .includeColumnFieldNames(includeColumnFieldNames)
                .doWrite(data());
        List<Map<Integer, String>> dataMap = FesodSheet.read(file).sheet().doReadSync();
        Assertions.assertEquals(1, dataMap.size());
        Map<Integer, String> record = dataMap.get(0);
        Assertions.assertEquals(2, record.size());
        Assertions.assertEquals("column2", record.get(0));
        Assertions.assertEquals("column3", record.get(1));
    }

    @ParameterizedTest
    @ExcelFormatSource
    void includeFieldNameOrderIndex(ExcelFormat format) throws Exception {
        File file = createTempFile(format);
        List<Integer> includeColumnIndexes = new ArrayList<>();
        includeColumnIndexes.add(3);
        includeColumnIndexes.add(1);
        includeColumnIndexes.add(2);
        includeColumnIndexes.add(0);
        FesodSheet.write(file, ExcludeOrIncludeData.class)
                .includeColumnIndexes(includeColumnIndexes)
                .orderByIncludeColumn(true)
                .sheet()
                .doWrite(data());
        List<Map<Integer, String>> dataMap = FesodSheet.read(file).sheet().doReadSync();
        Assertions.assertEquals(1, dataMap.size());
        Map<Integer, String> record = dataMap.get(0);
        Assertions.assertEquals(4, record.size());
        Assertions.assertEquals("column4", record.get(0));
        Assertions.assertEquals("column2", record.get(1));
        Assertions.assertEquals("column3", record.get(2));
        Assertions.assertEquals("column1", record.get(3));
    }

    @ParameterizedTest
    @ExcelFormatSource
    void includeIndexOrder_with_not_included_leading_columns(ExcelFormat format) throws Exception {
        File file = createTempFile(format);
        List<Integer> includeColumnIndexes = new ArrayList<>();
        includeColumnIndexes.add(3);
        includeColumnIndexes.add(1);
        FesodSheet.write(file, ExcludeOrIncludeData.class)
                .includeColumnIndexes(includeColumnIndexes)
                .orderByIncludeColumn(true)
                .sheet()
                .doWrite(data());
        List<Map<Integer, String>> dataMap = FesodSheet.read(file).sheet().doReadSync();
        Assertions.assertEquals(1, dataMap.size());
        Map<Integer, String> record = dataMap.get(0);
        Assertions.assertEquals(2, record.size());
        Assertions.assertEquals("column4", record.get(0));
        Assertions.assertEquals("column2", record.get(1));
    }

    @ParameterizedTest
    @ExcelFormatSource
    void includeIndexOrder_with_not_included_trailing_columns(ExcelFormat format) throws Exception {
        File file = createTempFile(format);
        List<Integer> includeColumnIndexes = new ArrayList<>();
        includeColumnIndexes.add(2);
        includeColumnIndexes.add(0);
        FesodSheet.write(file, ExcludeOrIncludeData.class)
                .includeColumnIndexes(includeColumnIndexes)
                .orderByIncludeColumn(true)
                .sheet()
                .doWrite(data());
        List<Map<Integer, String>> dataMap = FesodSheet.read(file).sheet().doReadSync();
        Assertions.assertEquals(1, dataMap.size());
        Map<Integer, String> record = dataMap.get(0);
        Assertions.assertEquals(2, record.size());
        Assertions.assertEquals("column3", record.get(0));
        Assertions.assertEquals("column1", record.get(1));
    }

    @ParameterizedTest
    @ExcelFormatSource
    void includeFieldNameOrder(ExcelFormat format) throws Exception {
        File file = createTempFile(format);
        List<String> includeColumnFieldNames = new ArrayList<>();
        includeColumnFieldNames.add("column4");
        includeColumnFieldNames.add("column2");
        includeColumnFieldNames.add("column3");
        FesodSheet.write(file, ExcludeOrIncludeData.class)
                .includeColumnFieldNames(includeColumnFieldNames)
                .orderByIncludeColumn(true)
                .sheet()
                .doWrite(data());
        List<Map<Integer, String>> dataMap = FesodSheet.read(file).sheet().doReadSync();
        Assertions.assertEquals(1, dataMap.size());
        Map<Integer, String> record = dataMap.get(0);
        Assertions.assertEquals(3, record.size());
        Assertions.assertEquals("column4", record.get(0));
        Assertions.assertEquals("column2", record.get(1));
        Assertions.assertEquals("column3", record.get(2));
    }

    @ParameterizedTest
    @ExcelFormatSource
    void includeIndexWithStringHeadAndListData(ExcelFormat format) throws Exception {
        File file = createTempFile(format);
        FesodSheet.write(file)
                .head(head())
                .includeColumnIndexes(new HashSet<>(Arrays.asList(0, 2)))
                .sheet()
                .doWrite(listData());
        List<Map<Integer, String>> dataMap =
                FesodSheet.read(file).headRowNumber(0).sheet().doReadSync();
        Assertions.assertEquals(2, dataMap.size());
        Assertions.assertEquals(2, dataMap.get(0).size());
        Assertions.assertEquals("A", dataMap.get(0).get(0));
        Assertions.assertEquals("C", dataMap.get(0).get(1));
        Assertions.assertEquals(2, dataMap.get(1).size());
        Assertions.assertEquals("1", dataMap.get(1).get(0));
        Assertions.assertEquals("3", dataMap.get(1).get(1));
    }

    @ParameterizedTest
    @ExcelFormatSource
    void excludeIndexWithStringHeadAndListData(ExcelFormat format) throws Exception {
        File file = createTempFile(format);
        FesodSheet.write(file)
                .head(head())
                .excludeColumnIndexes(Collections.singleton(1))
                .sheet()
                .doWrite(listData());
        List<Map<Integer, String>> dataMap =
                FesodSheet.read(file).headRowNumber(0).sheet().doReadSync();
        Assertions.assertEquals(2, dataMap.size());
        Assertions.assertEquals("A", dataMap.get(0).get(0));
        Assertions.assertEquals("C", dataMap.get(0).get(1));
        Assertions.assertEquals(2, dataMap.get(1).size());
        Assertions.assertEquals("1", dataMap.get(1).get(0));
        Assertions.assertEquals("3", dataMap.get(1).get(1));
    }

    @ParameterizedTest
    @ExcelFormatSource
    void includeIndexOrderWithStringHeadAndListData(ExcelFormat format) throws Exception {
        File file = createTempFile(format);
        FesodSheet.write(file)
                .head(head())
                .includeColumnIndexes(Arrays.asList(2, 0))
                .orderByIncludeColumn(true)
                .sheet()
                .doWrite(listData());
        List<Map<Integer, String>> dataMap =
                FesodSheet.read(file).headRowNumber(0).sheet().doReadSync();
        Assertions.assertEquals(2, dataMap.size());
        Assertions.assertEquals("C", dataMap.get(0).get(0));
        Assertions.assertEquals("A", dataMap.get(0).get(1));
        Assertions.assertEquals(2, dataMap.get(1).size());
        Assertions.assertEquals("3", dataMap.get(1).get(0));
        Assertions.assertEquals("1", dataMap.get(1).get(1));
    }

    @ParameterizedTest
    @ExcelFormatSource
    void includeIndexWithStringHeadAndMapData(ExcelFormat format) throws Exception {
        File file = createTempFile(format);
        Map<Integer, String> row = new HashMap<>();
        row.put(0, "1");
        row.put(1, "2");
        row.put(2, "3");
        FesodSheet.write(file)
                .head(head())
                .includeColumnIndexes(new HashSet<>(Arrays.asList(0, 2)))
                .sheet()
                .doWrite(Collections.singletonList(row));
        List<Map<Integer, String>> dataMap =
                FesodSheet.read(file).headRowNumber(0).sheet().doReadSync();
        Assertions.assertEquals(2, dataMap.size());
        Assertions.assertEquals("A", dataMap.get(0).get(0));
        Assertions.assertEquals("C", dataMap.get(0).get(1));
        Assertions.assertEquals(2, dataMap.get(1).size());
        Assertions.assertEquals("1", dataMap.get(1).get(0));
        Assertions.assertEquals("3", dataMap.get(1).get(1));
    }

    @ParameterizedTest
    @ExcelFormatSource
    void includeIndexWithStringHeadAndShortListData(ExcelFormat format) throws Exception {
        File file = createTempFile(format);
        FesodSheet.write(file)
                .head(head())
                .includeColumnIndexes(new HashSet<>(Arrays.asList(0, 2)))
                .sheet()
                .doWrite(Collections.singletonList(Collections.singletonList("1")));
        List<Map<Integer, String>> dataMap =
                FesodSheet.read(file).headRowNumber(0).sheet().doReadSync();
        Assertions.assertEquals(2, dataMap.size());
        Assertions.assertEquals("A", dataMap.get(0).get(0));
        Assertions.assertEquals("C", dataMap.get(0).get(1));
        Assertions.assertEquals(1, dataMap.get(1).size());
        Assertions.assertEquals("1", dataMap.get(1).get(0));
    }

    @ParameterizedTest
    @ExcelFormatSource
    void includeIndexWithoutHeadAndListData(ExcelFormat format) throws Exception {
        File file = createTempFile(format);
        FesodSheet.write(file)
                .needHead(false)
                .includeColumnIndexes(new HashSet<>(Arrays.asList(0, 2)))
                .sheet()
                .doWrite(listData());
        List<Map<Integer, String>> dataMap =
                FesodSheet.read(file).headRowNumber(0).sheet().doReadSync();
        Assertions.assertEquals(1, dataMap.size());
        Assertions.assertEquals(2, dataMap.get(0).size());
        Assertions.assertEquals("1", dataMap.get(0).get(0));
        Assertions.assertEquals("3", dataMap.get(0).get(1));
    }

    @ParameterizedTest
    @ExcelFormatSource
    void excludeIndexWithoutHeadAndMapData(ExcelFormat format) throws Exception {
        File file = createTempFile(format);
        Map<Integer, String> row = new HashMap<>();
        row.put(0, "1");
        row.put(1, "2");
        row.put(2, "3");
        FesodSheet.write(file)
                .needHead(false)
                .excludeColumnIndexes(Collections.singleton(1))
                .sheet()
                .doWrite(Collections.singletonList(row));
        List<Map<Integer, String>> dataMap =
                FesodSheet.read(file).headRowNumber(0).sheet().doReadSync();
        Assertions.assertEquals(1, dataMap.size());
        Assertions.assertEquals(2, dataMap.get(0).size());
        Assertions.assertEquals("1", dataMap.get(0).get(0));
        Assertions.assertEquals("3", dataMap.get(0).get(1));
    }

    private List<List<String>> head() {
        return Arrays.asList(
                Collections.singletonList("A"), Collections.singletonList("B"), Collections.singletonList("C"));
    }

    private List<List<String>> listData() {
        return Collections.singletonList(Arrays.asList("1", "2", "3"));
    }

    private List<ExcludeOrIncludeData> data() {
        return TestDataBuilder.excludeOrIncludeData(1);
    }
}
