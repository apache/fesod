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

package org.apache.fesod.sheet.analysis.csv;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.MapUtils;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.apache.commons.io.input.BOMInputStream;
import org.apache.fesod.common.util.StringUtils;
import org.apache.fesod.sheet.analysis.ExcelReadExecutor;
import org.apache.fesod.sheet.context.csv.CsvReadContext;
import org.apache.fesod.sheet.enums.ByteOrderMarkEnum;
import org.apache.fesod.sheet.enums.CellDataTypeEnum;
import org.apache.fesod.sheet.enums.RowTypeEnum;
import org.apache.fesod.sheet.exception.ExcelAnalysisException;
import org.apache.fesod.sheet.exception.ExcelAnalysisStopSheetException;
import org.apache.fesod.sheet.metadata.Cell;
import org.apache.fesod.sheet.metadata.data.ReadCellData;
import org.apache.fesod.sheet.read.metadata.ColumnIndexResolver;
import org.apache.fesod.sheet.read.metadata.ReadSheet;
import org.apache.fesod.sheet.read.metadata.holder.ReadRowHolder;
import org.apache.fesod.sheet.read.metadata.holder.csv.CsvReadWorkbookHolder;
import org.apache.fesod.sheet.util.SheetUtils;

/**
 * CSV Excel Read Executor, responsible for reading and processing CSV files.
 */
@Slf4j
public class CsvExcelReadExecutor implements ExcelReadExecutor {

    // List of sheets to be read
    private final List<ReadSheet> sheetList;
    // Context for CSV reading operation
    private final CsvReadContext csvReadContext;

    public CsvExcelReadExecutor(CsvReadContext csvReadContext) {
        this.csvReadContext = csvReadContext;
        sheetList = new ArrayList<>();
        ReadSheet readSheet = new ReadSheet();
        sheetList.add(readSheet);
        readSheet.setSheetNo(0);
    }

    @Override
    public List<ReadSheet> sheetList() {
        return sheetList;
    }

    /**
     * Reads CSV records and dispatches each row to the analysis event processor.
     * For sparse selections, the built-in resolver's mapping is sorted once per sheet
     * and reused to access fields directly in each parsed record.
     */
    @Override
    public void execute() {
        CSVParser csvParser;
        try {
            // Create a CSV parser instance
            csvParser = csvParser();
            // Store the CSV parser instance in the context for subsequent processing
            csvReadContext.csvReadWorkbookHolder().setCsvParser(csvParser);
        } catch (IOException e) {
            throw new ExcelAnalysisException(e);
        }
        // Iterate through each sheet in the sheet list
        for (ReadSheet readSheet : sheetList) {
            // Match and update the readSheet object
            readSheet = SheetUtils.match(readSheet, csvReadContext);
            // If the match result is null, skip the current sheet
            if (readSheet == null) {
                continue;
            }
            try {
                csvReadContext.currentSheet(readSheet);
                ColumnIndexResolver resolver = readSheet.getColumnIndexResolver();
                Map<Integer, Integer> mapping =
                        resolver instanceof ColumnIndexResolver.DefaultIncludedColumnIndexResolver
                                ? ((ColumnIndexResolver.DefaultIncludedColumnIndexResolver) resolver).getIndexMap()
                                : null;
                SelectedColumns selected = null;
                int rowIndex = 0;
                for (CSVRecord record : csvParser) {
                    // Check each record's width. Use direct access only when it skips at least half the fields.
                    // A listener may replace the resolver between rows, invalidating the cached mapping.
                    boolean sparse = mapping != null
                            && mapping.size() <= record.size() / 2
                            && readSheet.getColumnIndexResolver() == resolver;
                    if (sparse && selected == null) {
                        selected = new SelectedColumns(mapping);
                    }
                    dealRecord(record, rowIndex++, sparse ? selected : null);
                }
            } catch (ExcelAnalysisStopSheetException e) {
                if (log.isDebugEnabled()) {
                    log.debug("Custom stop!", e);
                }
            } catch (UncheckedIOException e) {
                // Apache Commons CSV may throw UncheckedIOException wrapping an IOException when the input
                // contains truncated quoted fields or reaches EOF unexpectedly. Treat such cases as benign
                // and end the current sheet gracefully; otherwise, rethrow as analysis exception.
                if (isBenignCsvParseException(e)) {
                    if (log.isDebugEnabled()) {
                        log.debug("CSV parse finished early due to benign parse error: {}", e.getMessage());
                    } else if (log.isWarnEnabled()) {
                        log.warn("CSV parse finished early due to benign parse error.");
                    }
                } else {
                    throw new ExcelAnalysisException(e);
                }
            }

            // The last sheet is read
            csvReadContext.analysisEventProcessor().endSheet(csvReadContext);
        }
    }

    /**
     * Initializes and returns a CSVParser instance based on the configuration provided in the CsvReadContext.
     * This method determines the appropriate input stream and character set to create the CSV parser.
     *
     * @return A CSVParser instance for parsing CSV files.
     * @throws IOException If an I/O error occurs while accessing the input stream or file.
     */
    private CSVParser csvParser() throws IOException {
        // Retrieve the CsvReadWorkbookHolder instance from the CsvReadContext.
        CsvReadWorkbookHolder csvReadWorkbookHolder = csvReadContext.csvReadWorkbookHolder();
        // Get the CSV format configuration from the CsvReadWorkbookHolder.
        CSVFormat csvFormat = csvReadWorkbookHolder.getCsvFormat();
        // Determine the ByteOrderMarkEnum based on the character set name.
        ByteOrderMarkEnum byteOrderMark = ByteOrderMarkEnum.valueOfByCharsetName(
                csvReadContext.csvReadWorkbookHolder().getCharset().name());

        // If the configuration mandates the use of an input stream, build the CSV parser using the input stream.
        if (csvReadWorkbookHolder.getMandatoryUseInputStream()) {
            return buildCsvParser(csvFormat, csvReadWorkbookHolder.getInputStream(), byteOrderMark);
        }

        // If a file is provided in the configuration, build the CSV parser using the file's input stream.
        if (csvReadWorkbookHolder.getFile() != null) {
            return buildCsvParser(
                    csvFormat,
                    Files.newInputStream(csvReadWorkbookHolder.getFile().toPath()),
                    byteOrderMark);
        }

        // As a fallback, build the CSV parser using the input stream.
        return buildCsvParser(csvFormat, csvReadWorkbookHolder.getInputStream(), byteOrderMark);
    }

    /**
     * Builds and returns a CSVParser instance based on the provided CSVFormat, InputStream, and ByteOrderMarkEnum.
     *
     * <p>
     * This method checks if the byteOrderMark is null. If it is null, it creates a CSVParser using the provided
     * input stream and charset. Otherwise, it wraps the input stream with a BOMInputStream to handle files with a
     * Byte Order Mark, ensuring proper decoding of the file content.
     * </p>
     *
     * @param csvFormat     The format configuration for parsing the CSV file.
     * @param inputStream   The input stream from which the CSV data will be read.
     * @param byteOrderMark The enumeration representing the Byte Order Mark (BOM) of the file's character set.
     * @return A CSVParser instance configured to parse the CSV data.
     * @throws IOException If an I/O error occurs while creating the parser or reading from the input stream.
     */
    private CSVParser buildCsvParser(CSVFormat csvFormat, InputStream inputStream, ByteOrderMarkEnum byteOrderMark)
            throws IOException {
        if (byteOrderMark == null) {
            return csvFormat.parse(new InputStreamReader(
                    inputStream, csvReadContext.csvReadWorkbookHolder().getCharset()));
        }
        return csvFormat.parse(new InputStreamReader(
                new BOMInputStream(inputStream, byteOrderMark.getByteOrderMark()),
                csvReadContext.csvReadWorkbookHolder().getCharset()));
    }

    /**
     * Pairs source and target indexes by array position. Sorting by source preserves the insertion
     * order of the row's cell map while retaining the target indexes requested by the caller.
     * For example, selecting [3, 1, 5] yields sources [1, 3, 5] and targets [1, 0, 2].
     */
    private static final class SelectedColumns {
        private final int[] sourceIndexes;
        private final Integer[] targetIndexes;

        private SelectedColumns(Map<Integer, Integer> mapping) {
            sourceIndexes = mapping.keySet().stream()
                    .mapToInt(Integer::intValue)
                    .sorted()
                    .toArray();
            targetIndexes = new Integer[sourceIndexes.length];
            for (int i = 0; i < sourceIndexes.length; i++) {
                targetIndexes[i] = mapping.get(sourceIndexes[i]);
            }
        }
    }

    /**
     * Processes a single CSV record and maps its content to a structured format for further analysis.
     *
     * @param record   The CSV record to be processed.
     * @param rowIndex The index of the current row being processed.
     *                 This method performs the following steps:
     *                 1. Initializes a `LinkedHashMap` to store cell data, ensuring the order of columns is preserved.
     *                 2. Visits selected source columns directly when a mapping is available, or resolves each column in order.
     *                 3. Calls {@code readCell} for each included field to set its row index, mapped column index, type, and value.
     *                 - If the cell is not blank, {@code autoStrip} takes precedence over {@code autoTrim}.
     *                 - If the cell is blank, it is marked as empty.
     *                 4. Adds the processed cell data to the `cellMap`.
     *                 5. Determines the row type: if the `cellMap` is empty, the row is marked as `EMPTY`; otherwise, it is marked as `DATA`.
     *                 6. Creates a `ReadRowHolder` object with the row's metadata and cell map, and stores it in the context.
     *                 7. Updates the context's sheet holder with the cell map and row index.
     *                 8. Notifies the analysis event processor that the row processing has ended.
     * @param selected Precomputed source and target column pairs, or {@code null} for a sequential scan.
     */
    private void dealRecord(CSVRecord record, int rowIndex, SelectedColumns selected) {
        Map<Integer, Cell> cellMap = new LinkedHashMap<>();
        Boolean autoTrim =
                csvReadContext.currentReadHolder().globalConfiguration().getAutoTrim();
        Boolean autoStrip =
                csvReadContext.currentReadHolder().globalConfiguration().getAutoStrip();

        if (selected == null) {
            for (int source = 0; source < record.size(); source++) {
                Integer target = csvReadContext.readSheetHolder().determineTargetColumnIndex(source);
                if (target != null) {
                    cellMap.put(target, readCell(record.get(source), rowIndex, target, autoTrim, autoStrip));
                }
            }
        } else {
            for (int i = 0; i < selected.sourceIndexes.length; i++) {
                int source = selected.sourceIndexes[i];
                if (source < 0) {
                    continue;
                }
                if (source >= record.size()) {
                    break;
                }
                Integer target = selected.targetIndexes[i];
                cellMap.put(target, readCell(record.get(source), rowIndex, target, autoTrim, autoStrip));
            }
        }

        RowTypeEnum rowType = MapUtils.isEmpty(cellMap) ? RowTypeEnum.EMPTY : RowTypeEnum.DATA;
        ReadRowHolder readRowHolder = new ReadRowHolder(
                rowIndex, rowType, csvReadContext.readWorkbookHolder().getGlobalConfiguration(), cellMap);
        csvReadContext.readRowHolder(readRowHolder);

        csvReadContext.csvReadSheetHolder().setCellMap(cellMap);
        csvReadContext.csvReadSheetHolder().setRowIndex(rowIndex);
        csvReadContext.analysisEventProcessor().endRow(csvReadContext);
    }

    /**
     * Converts a field at its mapped coordinates. Both read paths treat blank fields as empty
     * and give stripping precedence over trimming for nonblank values.
     *
     * @param cellString field value returned by the CSV parser
     * @param rowIndex zero-based record index
     * @param targetColumnIndex zero-based column index after mapping
     * @param autoTrim whether to apply {@link String#trim()} when stripping is disabled
     * @param autoStrip whether to apply {@link StringUtils#strip(String)}
     * @return the cell with its target coordinates and value type
     */
    private static ReadCellData<String> readCell(
            String cellString, int rowIndex, Integer targetColumnIndex, boolean autoTrim, boolean autoStrip) {
        ReadCellData<String> readCellData = new ReadCellData<>();
        readCellData.setRowIndex(rowIndex);
        readCellData.setColumnIndex(targetColumnIndex);

        if (StringUtils.isNotBlank(cellString)) {
            readCellData.setType(CellDataTypeEnum.STRING);
            if (autoStrip) {
                readCellData.setStringValue(StringUtils.strip(cellString));
            } else if (autoTrim) {
                readCellData.setStringValue(cellString.trim());
            } else {
                readCellData.setStringValue(cellString);
            }
        } else {
            readCellData.setType(CellDataTypeEnum.EMPTY);
        }
        return readCellData;
    }

    /**
     * Determine whether an UncheckedIOException from Commons CSV is benign, i.e., caused by
     * truncated quoted fields or early EOF while parsing an encapsulated token. In such cases
     * we should stop reading the current sheet gracefully rather than failing the whole read.
     */
    private static boolean isBenignCsvParseException(Throwable t) {
        Throwable cur = t;
        while (cur != null) {
            if (cur instanceof IOException) {
                String msg = cur.getMessage();
                if (msg != null) {
                    // Messages observed from Apache Commons CSV
                    if (msg.contains("EOF reached before encapsulated token finished")
                            || msg.contains("encapsulated token finished")
                            || msg.contains("Unexpected EOF in quoted field")
                            || msg.contains("Unclosed quoted field")) {
                        return true;
                    }
                }
            }
            cur = cur.getCause();
        }
        return false;
    }
}
