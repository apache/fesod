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

package org.apache.fesod.sheet.util;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.fesod.sheet.write.handler.impl.EscapeHexCellWriteHandler;

/**
 * The {@code _xHHHH_} escapes that xlsx uses for characters XML 1.0 forbids, defined by section 3.18.9 of the Office
 * Open XML spec.
 * <p>
 * Every xlsx read path decodes them, whichever part carries the text:
 * {@link org.apache.fesod.sheet.analysis.v07.handlers.sax.SharedStringsTableHandler SharedStringsTableHandler} for
 * {@code sharedStrings.xml}, and
 * {@link org.apache.fesod.sheet.analysis.v07.handlers.CellTagHandler CellTagHandler} for an inline or direct string
 * held by the cell itself. POI decodes on both of its own read paths, the DOM {@code XSSFCell} and the streaming
 * {@code XSSFSheetXMLHandler}.
 * <p>
 * The convention escapes itself: text that is literally {@code _x0041_} is stored as {@code _x005F_x0041_}, since
 * {@code _x005F_} is the escape for the underscore. Decoding it yields the literal back, not {@code A}.
 * <p>
 * The write half of the same convention lives in
 * {@link EscapeHexCellWriteHandler EscapeHexCellWriteHandler}, which produces
 * that {@code _x005F_x} form. Both sides read {@code _xHHHH_} the same way, so a change to what counts as an escape
 * belongs in both.
 *
 * @see EscapeHexCellWriteHandler
 */
public class XlsxEscapeUtils {

    private static final Pattern UTF_PATTERN = Pattern.compile("_x([0-9A-Fa-f]{4})_");

    private XlsxEscapeUtils() {}

    // ASCII hex digits only. Not Character.digit(c, 16), which also accepts non-ASCII
    // digits such as U+0663 that OOXML never uses.
    private static final boolean[] HEX_TABLE = new boolean[128];

    private static final String ESCAPE_PREFIX = "_x";
    private static final String ESCAPED_UNDERSCORE = "_x005F_";
    private static final int PREFIX_LENGTH = ESCAPE_PREFIX.length();
    private static final int HEX_DIGIT_COUNT = 4;

    static {
        for (char c = '0'; c <= '9'; c++) HEX_TABLE[c] = true;
        for (char c = 'A'; c <= 'F'; c++) HEX_TABLE[c] = true;
        for (char c = 'a'; c <= 'f'; c++) HEX_TABLE[c] = true;
    }

    /**
     * Escapes the underscore that opens every {@code _xHHHH_} sequence, replacing it with {@code _x005F_}, so a
     * reader decodes the literal back instead of the character the sequence names. The write half of
     * {@link #utfDecode(String)}.
     * <p>
     * A sequence can start on the underscore that closes the one before, as in {@code _x005F_x0041_}. That
     * underscore is escaped as well, so the text comes back from a reader as it went in.
     *
     * @param originalString the string to escape
     * @return the escaped string, or the input unchanged when it holds no escape sequence
     */
    public static String escape(String originalString) {
        if (originalString == null || !originalString.contains(ESCAPE_PREFIX)) {
            return originalString;
        }
        int length = originalString.length();

        // Lazily allocated: stays null (no allocation) when no valid pattern is found
        StringBuilder result = null;
        int lastEnd = 0;
        int searchStart = 0;
        int patternIndex;
        while ((patternIndex = originalString.indexOf(ESCAPE_PREFIX, searchStart)) != -1) {
            int hexStart = patternIndex + PREFIX_LENGTH;
            int suffixIndex = hexStart + HEX_DIGIT_COUNT;
            int patternEnd = suffixIndex + 1;
            // Too few characters left for a full pattern, and any later match has even fewer
            if (patternEnd > length) {
                break;
            }

            if (originalString.charAt(suffixIndex) == '_' && isHexDigits(originalString, hexStart)) {
                if (result == null) {
                    result = new StringBuilder(length + 64);
                }
                // Append the text up to the opening underscore, then that underscore escaped. The rest of the
                // sequence is copied with the text that follows it.
                result.append(originalString, lastEnd, patternIndex);
                result.append(ESCAPED_UNDERSCORE);
                lastEnd = patternIndex + 1;
            }
            // The scan goes on right after the opening underscore, so that the closing one is examined too: it
            // can open the next sequence.
            searchStart = hexStart;
        }

        // No valid patterns found
        if (result == null) {
            return originalString;
        }

        result.append(originalString, lastEnd, length);
        return result.toString();
    }

    /**
     * Checks whether the four characters starting at {@code startIndex} are all ASCII hex digits.
     */
    private static boolean isHexDigits(String str, int startIndex) {
        for (int i = 0; i < HEX_DIGIT_COUNT; i++) {
            char c = str.charAt(startIndex + i);
            if (c >= 128 || !HEX_TABLE[c]) {
                return false;
            }
        }
        return true;
    }

    /**
     * from poi XSSFRichTextString
     *
     * @param value the string to decode
     * @return the decoded string or null if the input string is null
     * <p>
     * For all characters which cannot be represented in XML as defined by the XML 1.0 specification,
     * the characters are escaped using the Unicode numerical character representation escape character
     * format _xHHHH_, where H represents a hexadecimal character in the character's value.
     * <p>
     * Example: The Unicode character 0D is invalid in an XML 1.0 document,
     * so it shall be escaped as <code>_x000D_</code>.
     * </p>
     * See section 3.18.9 in the OOXML spec.
     * @see org.apache.poi.xssf.usermodel.XSSFRichTextString#utfDecode(String)
     */
    public static String utfDecode(String value) {
        if (value == null || !value.contains("_x")) {
            return value;
        }

        StringBuilder buf = new StringBuilder();
        Matcher m = UTF_PATTERN.matcher(value);
        int idx = 0;
        while (m.find()) {
            int pos = m.start();
            if (pos > idx) {
                buf.append(value, idx, pos);
            }

            String code = m.group(1);
            int icode = Integer.decode("0x" + code);
            buf.append((char) icode);

            idx = m.end();
        }

        // small optimization: don't go via StringBuilder if not necessary,
        // the encodings are very rare, so we should almost always go via this shortcut.
        if (idx == 0) {
            return value;
        }

        buf.append(value.substring(idx));
        return buf.toString();
    }
}
