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

package org.apache.fesod.sheet.analysis.v07;

import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ooxml.POIXMLTypeLoader;
import org.apache.poi.openxml4j.exceptions.InvalidFormatException;
import org.apache.poi.openxml4j.exceptions.OpenXML4JException;
import org.apache.poi.openxml4j.opc.OPCPackage;
import org.apache.poi.openxml4j.opc.PackagePart;
import org.apache.poi.openxml4j.opc.PackageRelationship;
import org.apache.poi.openxml4j.opc.PackageRelationshipTypes;
import org.apache.poi.xssf.eventusermodel.XSSFReader;
import org.apache.poi.xssf.model.CommentsTable;
import org.apache.poi.xssf.model.StylesTable;
import org.apache.poi.xssf.usermodel.XSSFRelation;
import org.apache.xmlbeans.XmlException;
import org.apache.xmlbeans.XmlObject;
import org.apache.xmlbeans.XmlOptions;
import org.openxmlformats.schemas.spreadsheetml.x2006.main.CTWorkbook;
import org.openxmlformats.schemas.spreadsheetml.x2006.main.WorkbookDocument;
import org.xml.sax.Attributes;
import org.xml.sax.SAXException;
import org.xml.sax.XMLReader;
import org.xml.sax.helpers.XMLFilterImpl;

/**
 * POI's Strict flag locates the workbook part, but its sheet iterator and metadata readers
 * still expect Transitional relationships and XML namespaces.
 */
@Slf4j
final class XlsxWorkbookReader extends XSSFReader {
    private static final String STRICT_REL = "http://purl.oclc.org/ooxml/officeDocument/relationships";
    private static final String STRICT_MAIN = "http://purl.oclc.org/ooxml/spreadsheetml/main";
    private final boolean strict;

    XlsxWorkbookReader(OPCPackage pkg) throws IOException, OpenXML4JException {
        super(pkg, true);
        // XSSFReader prefers the Transitional root relationship if both are present.
        strict = pkg.getRelationshipsByType(PackageRelationshipTypes.CORE_DOCUMENT)
                .isEmpty();
    }

    // Normalize Strict elements as they stream, just as we do for metadata with XMLBeans.
    XMLReader sheetXmlReader(XMLReader reader) throws SAXException {
        if (!strict) {
            return reader;
        }
        reader.setFeature("http://xml.org/sax/features/namespaces", true);
        return new XMLFilterImpl(reader) {
            @Override
            public void startElement(String uri, String localName, String qName, Attributes attributes)
                    throws SAXException {
                if (STRICT_MAIN.equals(uri)) {
                    super.startElement(XSSFRelation.NS_SPREADSHEETML, localName, localName, attributes);
                } else {
                    super.startElement(uri, localName, qName, attributes);
                }
            }

            @Override
            public void endElement(String uri, String localName, String qName) throws SAXException {
                if (STRICT_MAIN.equals(uri)) {
                    super.endElement(XSSFRelation.NS_SPREADSHEETML, localName, localName);
                } else {
                    super.endElement(uri, localName, qName);
                }
            }
        };
    }

    CTWorkbook readWorkbook() throws IOException, InvalidFormatException, XmlException {
        try (InputStream xml = getWorkbookData()) {
            return WorkbookDocument.Factory.parse(xml, strict ? strictOptions() : null)
                    .getWorkbook();
        }
    }

    private static XmlOptions strictOptions() {
        Map<String, String> namespaces = new HashMap<>();
        namespaces.put(STRICT_MAIN, XSSFRelation.NS_SPREADSHEETML);
        namespaces.put(STRICT_REL, "http://schemas.openxmlformats.org/officeDocument/2006/relationships");
        return new XmlOptions(POIXMLTypeLoader.DEFAULT_XML_OPTIONS).setLoadSubstituteNamespaces(namespaces);
    }

    PackagePart sharedStringsPart() throws InvalidFormatException {
        return strict
                ? relatedPart(workbookPart, STRICT_REL + "/sharedStrings")
                : pkg.getPart(XlsxSaxAnalyser.SHARED_STRINGS_PART_NAME);
    }

    private static PackagePart relatedPart(PackagePart source, String type) throws InvalidFormatException {
        PackageRelationship relationship = source.getRelationshipsByType(type).getRelationship(0);
        return relationship == null ? null : source.getRelatedPart(relationship);
    }

    // POI's styles and comments APIs take streams without an XmlOptions argument.
    // Only adapt these metadata parts. Sheets and shared strings stay on the SAX path.
    private static InputStream metadataStream(PackagePart part) throws IOException {
        try (InputStream stream = part.getInputStream()) {
            return XmlObject.Factory.parse(stream, strictOptions()).newInputStream();
        } catch (XmlException e) {
            throw new IOException("Cannot parse " + part.getPartName(), e);
        }
    }

    @Override
    public StylesTable getStylesTable() throws IOException, InvalidFormatException {
        if (!strict) {
            return super.getStylesTable();
        }
        PackagePart styles = relatedPart(workbookPart, STRICT_REL + "/styles");
        if (styles == null) {
            return null;
        }
        try (InputStream stream = metadataStream(styles)) {
            return new StylesTable(stream);
        }
    }

    @Override
    public SheetIterator getSheetIterator() throws IOException, InvalidFormatException {
        return strict ? new StrictSheetIterator(workbookPart) : super.getSheetIterator();
    }

    private static final class StrictSheetIterator extends SheetIterator {
        StrictSheetIterator(PackagePart workbook) throws IOException, InvalidFormatException {
            super(workbook);
        }

        @Override
        protected Set<String> getSheetRelationships() {
            return new HashSet<>(Arrays.asList(STRICT_REL + "/worksheet", STRICT_REL + "/chartsheet"));
        }

        @Override
        public CommentsTable getSheetComments() {
            try {
                PackagePart part = relatedPart(getSheetPart(), STRICT_REL + "/comments");
                if (part == null) {
                    return null;
                }
                try (InputStream stream = metadataStream(part)) {
                    CommentsTable comments = new CommentsTable();
                    comments.readFrom(stream);
                    return comments;
                }
            } catch (IOException | InvalidFormatException e) {
                log.warn("Failed to load comments for sheet {}", getSheetName(), e);
                return null;
            }
        }
    }
}
