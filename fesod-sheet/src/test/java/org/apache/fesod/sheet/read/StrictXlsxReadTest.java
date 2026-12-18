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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.apache.fesod.sheet.ExcelReader;
import org.apache.fesod.sheet.FesodSheet;
import org.apache.fesod.sheet.context.AnalysisContext;
import org.apache.fesod.sheet.enums.CellExtraTypeEnum;
import org.apache.fesod.sheet.enums.ReadDefaultReturnEnum;
import org.apache.fesod.sheet.metadata.CellExtra;
import org.apache.fesod.sheet.metadata.data.ReadCellData;
import org.apache.fesod.sheet.read.metadata.ReadSheet;
import org.apache.fesod.sheet.testkit.Tags;
import org.apache.fesod.sheet.testkit.base.AbstractExcelTest;
import org.apache.fesod.sheet.testkit.listeners.CollectingReadListener;
import org.apache.poi.openxml4j.opc.OPCPackage;
import org.apache.poi.openxml4j.opc.PackagePart;
import org.apache.poi.openxml4j.opc.PackagingURIHelper;
import org.apache.poi.openxml4j.opc.TargetMode;
import org.apache.poi.xssf.usermodel.XSSFRelation;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag(Tags.READ)
@Tag(Tags.FORMAT)
class StrictXlsxReadTest extends AbstractExcelTest {
    private static final String MAIN = "http://purl.oclc.org/ooxml/spreadsheetml/main";
    private static final String REL = "http://purl.oclc.org/ooxml/officeDocument/relationships";

    @Test
    void readsStrictPartsByRelationshipInWorkbookOrder() throws Exception {
        Map<CellExtraTypeEnum, CellExtra> extras = new EnumMap<>(CellExtraTypeEnum.class);
        CollectingReadListener<Map<Integer, ReadCellData<?>>> listener =
                new CollectingReadListener<Map<Integer, ReadCellData<?>>>() {
                    @Override
                    public void extra(CellExtra extra, AnalysisContext context) {
                        extras.put(extra.getType(), extra);
                    }
                };
        try (ExcelReader reader = FesodSheet.read(workbook(), listener)
                .headRowNumber(0)
                .ignoreHiddenSheet(false)
                .readDefaultReturn(ReadDefaultReturnEnum.READ_CELL_DATA)
                .extraRead(CellExtraTypeEnum.HYPERLINK)
                .extraRead(CellExtraTypeEnum.COMMENT)
                .extraRead(CellExtraTypeEnum.MERGE)
                .build()) {
            List<ReadSheet> sheets = reader.excelExecutor().sheetList();
            assertEquals(2, sheets.size());
            assertEquals("Hidden", sheets.get(0).getSheetName());
            assertTrue(sheets.get(0).isVeryHidden());
            assertEquals("Data", sheets.get(1).getSheetName());
            assertTrue(reader.analysisContext()
                    .readWorkbookHolder()
                    .globalConfiguration()
                    .getUse1904windowing());
            reader.read(FesodSheet.readSheet(1).build());
        }
        Map<Integer, ReadCellData<?>> row = listener.getFirstRow();
        assertEquals("Hello", row.get(0).getStringValue());
        assertEquals("1990-01-01", row.get(1).getStringValue());
        assertEquals("2+3", row.get(2).getFormulaData().getFormulaValue());
        assertEquals(5, row.get(2).getNumberValue().intValueExact());
        assertEquals("0000", row.get(2).getDataFormatData().getFormat());
        assertEquals(
                "https://example.org/", extras.get(CellExtraTypeEnum.HYPERLINK).getText());
        assertEquals("Note", extras.get(CellExtraTypeEnum.COMMENT).getText());
        assertEquals(1, extras.get(CellExtraTypeEnum.MERGE).getLastColumnIndex());
    }

    @Test
    void skipsHiddenSheetsFromStream() throws Exception {
        try (InputStream stream = Files.newInputStream(workbook().toPath())) {
            List<Map<Integer, String>> rows = FesodSheet.read(stream)
                    .mandatoryUseInputStream(true)
                    .ignoreHiddenSheet(true)
                    .headRowNumber(0)
                    .sheet(0)
                    .doReadSync();
            assertEquals(1, rows.size());
            assertEquals("Hello", rows.get(0).get(0));
            assertEquals("0005", rows.get(0).get(2));
        }
    }

    @Test
    void readsInlineStringsWithoutOptionalParts() throws Exception {
        File file = new File(tempDir, "inline.xlsx");
        try (OPCPackage pkg = OPCPackage.create(file)) {
            PackagePart book = part(
                    pkg,
                    "/xl/workbook.xml",
                    XSSFRelation.WORKBOOK,
                    "<workbook xmlns=\"" + MAIN + "\" xmlns:r=\"" + REL + "\" conformance=\"strict\">"
                            + "<sheets><sheet name=\"Only\" sheetId=\"1\" r:id=\"rId1\"/></sheets></workbook>");
            pkg.addRelationship(book.getPartName(), TargetMode.INTERNAL, REL + "/officeDocument");
            PackagePart sheet = part(
                    pkg,
                    "/xl/worksheets/sheet1.xml",
                    XSSFRelation.WORKSHEET,
                    "<p:worksheet xmlns:p=\"" + MAIN + "\"><p:sheetData><p:row r=\"1\">"
                            + "<p:c r=\"A1\" t=\"inlineStr\"><p:is><p:t>Inline</p:t></p:is></p:c>"
                            + "</p:row></p:sheetData></p:worksheet>");
            book.addRelationship(sheet.getPartName(), TargetMode.INTERNAL, REL + "/worksheet", "rId1");
        }
        List<Map<Integer, String>> rows = FesodSheet.read(file)
                .extraRead(CellExtraTypeEnum.COMMENT)
                .headRowNumber(0)
                .sheet()
                .doReadSync();
        assertEquals("Inline", rows.get(0).get(0));
    }

    // Use Strict relationships throughout and non-default part names to exercise OPC resolution.
    private File workbook() throws Exception {
        File file = new File(tempDir, "strict.xlsx");
        try (OPCPackage pkg = OPCPackage.create(file)) {
            PackagePart book = part(
                    pkg,
                    "/xl/workbook.xml",
                    XSSFRelation.WORKBOOK,
                    "<workbook xmlns=\"" + MAIN + "\" xmlns:r=\"" + REL + "\" conformance=\"strict\">"
                            + "<workbookPr date1904=\"1\"/><sheets>"
                            + "<sheet name=\"Hidden\" sheetId=\"2\" state=\"veryHidden\" r:id=\"rId2\"/>"
                            + "<sheet name=\"Data\" sheetId=\"1\" r:id=\"rId1\"/></sheets></workbook>");
            pkg.addRelationship(book.getPartName(), TargetMode.INTERNAL, REL + "/officeDocument");
            PackagePart data = part(
                    pkg,
                    "/xl/worksheets/data.xml",
                    XSSFRelation.WORKSHEET,
                    "<worksheet xmlns=\"" + MAIN + "\" xmlns:r=\"" + REL + "\"><sheetData><row r=\"1\">"
                            + "<c r=\"A1\" t=\"s\"><v>0</v></c><c r=\"B1\" t=\"d\"><v>1990-01-01</v></c>"
                            + "<c r=\"C1\" s=\"1\"><f>2+3</f><v>5</v></c></row></sheetData>"
                            + "<mergeCells><mergeCell ref=\"A2:B2\"/></mergeCells>"
                            + "<hyperlinks><hyperlink ref=\"A1\" r:id=\"link\"/></hyperlinks></worksheet>");
            data.addExternalRelationship("https://example.org/", REL + "/hyperlink", "link");
            PackagePart hidden = part(
                    pkg,
                    "/xl/worksheets/hidden.xml",
                    XSSFRelation.WORKSHEET,
                    "<worksheet xmlns=\"" + MAIN + "\"><sheetData/></worksheet>");
            book.addRelationship(data.getPartName(), TargetMode.INTERNAL, REL + "/worksheet", "rId1");
            book.addRelationship(hidden.getPartName(), TargetMode.INTERNAL, REL + "/worksheet", "rId2");
            PackagePart strings = part(
                    pkg,
                    "/xl/text.xml",
                    XSSFRelation.SHARED_STRINGS,
                    "<p:sst xmlns:p=\"" + MAIN + "\"><p:si><p:t>Hello</p:t></p:si></p:sst>");
            book.addRelationship(strings.getPartName(), TargetMode.INTERNAL, REL + "/sharedStrings");
            PackagePart styles = part(
                    pkg,
                    "/xl/styles.xml",
                    XSSFRelation.STYLES,
                    "<styleSheet xmlns=\"" + MAIN
                            + "\"><numFmts count=\"1\"><numFmt numFmtId=\"164\" formatCode=\"0000\"/>"
                            + "</numFmts><cellXfs count=\"2\"><xf numFmtId=\"0\"/><xf numFmtId=\"164\"/></cellXfs></styleSheet>");
            book.addRelationship(styles.getPartName(), TargetMode.INTERNAL, REL + "/styles");
            PackagePart comments = part(
                    pkg,
                    "/xl/comments1.xml",
                    XSSFRelation.SHEET_COMMENTS,
                    "<comments xmlns=\"" + MAIN + "\"><authors><author>Fesod</author></authors><commentList>"
                            + "<comment ref=\"A1\" authorId=\"0\"><text><t>Note</t></text></comment></commentList></comments>");
            data.addRelationship(comments.getPartName(), TargetMode.INTERNAL, REL + "/comments");
        }
        return file;
    }

    private static PackagePart part(OPCPackage pkg, String name, XSSFRelation type, String xml) throws Exception {
        PackagePart part = pkg.createPart(PackagingURIHelper.createPartName(name), type.getContentType());
        try (OutputStream output = part.getOutputStream()) {
            output.write(xml.getBytes(StandardCharsets.UTF_8));
        }
        return part;
    }
}
