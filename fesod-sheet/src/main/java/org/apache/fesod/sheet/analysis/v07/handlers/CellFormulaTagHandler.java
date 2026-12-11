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

package org.apache.fesod.sheet.analysis.v07.handlers;

import lombok.extern.slf4j.Slf4j;
import org.apache.fesod.common.util.StringUtils;
import org.apache.fesod.sheet.constant.ExcelXmlConstants;
import org.apache.fesod.sheet.context.xlsx.XlsxReadContext;
import org.apache.fesod.sheet.metadata.data.FormulaData;
import org.apache.fesod.sheet.read.metadata.holder.xlsx.XlsxReadSheetHolder;
import org.apache.fesod.sheet.read.metadata.holder.xlsx.XlsxReadSheetHolder.SharedFormulaInfo;
import org.apache.poi.ss.SpreadsheetVersion;
import org.apache.poi.ss.formula.EvaluationName;
import org.apache.poi.ss.formula.FormulaParser;
import org.apache.poi.ss.formula.FormulaParsingWorkbook;
import org.apache.poi.ss.formula.FormulaRenderer;
import org.apache.poi.ss.formula.FormulaType;
import org.apache.poi.ss.formula.SharedFormula;
import org.apache.poi.ss.formula.SheetIdentifier;
import org.apache.poi.ss.formula.ptg.Ptg;
import org.apache.poi.ss.usermodel.Name;
import org.apache.poi.ss.usermodel.Table;
import org.apache.poi.ss.util.AreaReference;
import org.apache.poi.ss.util.CellReference;
import org.xml.sax.Attributes;

/**
 * Cell Handler
 *
 */
@Slf4j
public class CellFormulaTagHandler extends AbstractXlsxTagHandler {

    private static final FormulaParsingWorkbook PARSING_WORKBOOK = new SharedFormulaParsingWorkbook();

    @Override
    public void startElement(XlsxReadContext xlsxReadContext, String name, Attributes attributes) {
        XlsxReadSheetHolder xlsxReadSheetHolder = xlsxReadContext.xlsxReadSheetHolder();
        xlsxReadSheetHolder.setTempFormula(new StringBuilder());
        xlsxReadSheetHolder.setTempFormulaType(attributes.getValue(ExcelXmlConstants.ATTRIBUTE_T));
        xlsxReadSheetHolder.setTempFormulaSharedIndex(
                parseSharedIndex(attributes.getValue(ExcelXmlConstants.ATTRIBUTE_SI)));
    }

    @Override
    public void endElement(XlsxReadContext xlsxReadContext, String name) {
        XlsxReadSheetHolder xlsxReadSheetHolder = xlsxReadContext.xlsxReadSheetHolder();
        String formulaValue = xlsxReadSheetHolder.getTempFormula().toString();
        if (ExcelXmlConstants.ATTRIBUTE_SHARED.equals(xlsxReadSheetHolder.getTempFormulaType())) {
            formulaValue = resolveSharedFormula(xlsxReadSheetHolder, formulaValue);
        }
        FormulaData formulaData = new FormulaData();
        formulaData.setFormulaValue(formulaValue);
        xlsxReadSheetHolder.getTempCellData().setFormulaData(formulaData);
    }

    @Override
    public void characters(XlsxReadContext xlsxReadContext, char[] ch, int start, int length) {
        xlsxReadContext.xlsxReadSheetHolder().getTempFormula().append(ch, start, length);
    }

    /**
     * Resolves a {@code t="shared"} formula element.
     *
     * <p>The master cell of a shared group carries the formula text and the group index, but the
     * follower cells only carry the group index. The master text is translated to each follower by
     * shifting its relative references with POI's {@link SharedFormula}, the same way POI does when
     * reading shared formulas.
     *
     * @return the formula text of the current cell, or an empty string when it cannot be resolved
     */
    private static String resolveSharedFormula(XlsxReadSheetHolder xlsxReadSheetHolder, String formulaValue) {
        Integer sharedIndex = xlsxReadSheetHolder.getTempFormulaSharedIndex();
        Integer rowIndex = xlsxReadSheetHolder.getRowIndex();
        Integer columnIndex = xlsxReadSheetHolder.getColumnIndex();
        if (rowIndex == null || columnIndex == null) {
            // The cell cannot be located, so there is no way to shift the formula correctly.
            return formulaValue;
        }
        if (StringUtils.isEmpty(formulaValue)) {
            // Follower cell: only the shared index is stored, the formula text lives on the master.
            SharedFormulaInfo master = sharedIndex == null
                    ? null
                    : xlsxReadSheetHolder.getSharedFormulaMap().get(sharedIndex);
            if (master == null) {
                log.warn(
                        "No master shared formula found for si '{}' at row {} and column {}; the formula will be empty.",
                        sharedIndex,
                        xlsxReadSheetHolder.getRowIndex(),
                        xlsxReadSheetHolder.getColumnIndex());
                return "";
            }
            return shiftSharedFormula(master, xlsxReadSheetHolder.getRowIndex(), xlsxReadSheetHolder.getColumnIndex());
        }
        // Master cell: keep the formula text and remember it for the follower cells of its group.
        if (sharedIndex != null) {
            xlsxReadSheetHolder
                    .getSharedFormulaMap()
                    .put(
                            sharedIndex,
                            new SharedFormulaInfo(
                                    formulaValue,
                                    xlsxReadSheetHolder.getRowIndex(),
                                    xlsxReadSheetHolder.getColumnIndex()));
        }
        return formulaValue;
    }

    private static String shiftSharedFormula(SharedFormulaInfo master, int rowIndex, int columnIndex) {
        try {
            Ptg[] ptgs = FormulaParser.parse(master.getFormulaValue(), PARSING_WORKBOOK, FormulaType.CELL, 0, rowIndex);
            Ptg[] shiftedPtgs = new SharedFormula(SpreadsheetVersion.EXCEL2007)
                    .convertSharedFormulas(
                            ptgs, rowIndex - master.getRowIndex(), columnIndex - master.getColumnIndex());
            return FormulaRenderer.toFormulaString(null, shiftedPtgs);
        } catch (RuntimeException e) {
            // A wrong formula is more dangerous than a missing one: keep the cell empty and log.
            log.warn(
                    "Failed to convert the shared formula '{}' for row {} and column {}; the formula will be empty.",
                    master.getFormulaValue(),
                    rowIndex,
                    columnIndex,
                    e);
            return "";
        }
    }

    private static Integer parseSharedIndex(String sharedIndex) {
        if (StringUtils.isEmpty(sharedIndex)) {
            return null;
        }
        try {
            return Integer.valueOf(sharedIndex);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * Minimal {@link FormulaParsingWorkbook} used to parse a shared formula without a workbook.
     *
     * <p>The SAX reader deliberately does not build a POI workbook. Cell references and built-in
     * functions do not need one, and unknown function names are rendered from the formula text
     * itself. Anything that needs the workbook (defined names, 3D references, tables) fails the
     * translation so that the caller keeps the cell formula empty instead of writing a wrong one.
     */
    private static final class SharedFormulaParsingWorkbook implements FormulaParsingWorkbook {

        @Override
        public EvaluationName getName(String name, int sheetIndex) {
            return null;
        }

        @Override
        public Name createName() {
            throw new UnsupportedOperationException("Creating names is not supported");
        }

        @Override
        public Table getTable(String name) {
            throw new UnsupportedOperationException("Tables are not supported");
        }

        @Override
        public Ptg getNameXPtg(String name, SheetIdentifier sheet) {
            if (sheet != null) {
                throw new UnsupportedOperationException("Sheet-qualified names are not supported");
            }
            // Fall back to the external-function path, which keeps the function name as written.
            return null;
        }

        @Override
        public Ptg get3DReferencePtg(CellReference cell, SheetIdentifier sheet) {
            throw new UnsupportedOperationException("3D references are not supported");
        }

        @Override
        public Ptg get3DReferencePtg(AreaReference area, SheetIdentifier sheet) {
            throw new UnsupportedOperationException("3D references are not supported");
        }

        @Override
        public int getExternalSheetIndex(String sheetName) {
            throw new UnsupportedOperationException("External sheets are not supported");
        }

        @Override
        public int getExternalSheetIndex(String workbookName, String sheetName) {
            throw new UnsupportedOperationException("External workbooks are not supported");
        }

        @Override
        public SpreadsheetVersion getSpreadsheetVersion() {
            return SpreadsheetVersion.EXCEL2007;
        }
    }
}
