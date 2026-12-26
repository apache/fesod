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

package org.apache.fesod.sheet.analysis.v03;

import java.util.HashMap;
import java.util.Map;
import org.apache.poi.hssf.eventusermodel.FormatTrackingHSSFListener;
import org.apache.poi.hssf.eventusermodel.HSSFListener;
import org.apache.poi.hssf.record.FormatRecord;
import org.apache.poi.hssf.record.Record;

/**
 * Returns the format string the file defines for built-in format indexes 1-49, or POI's built-in string when the file
 * has none. POI's {@link FormatTrackingHSSFListener} ignores those FORMAT records and always returns its own built-in
 * strings, which use "$" for the currency formats.
 * <p>
 * For indexes 23-36 POI returns {@code reserved-0x..} placeholders. When the file defines nothing there, the
 * placeholder is passed through: fesod's {@code BuiltinFormats} resolves 27-36 from its locale tables (both tables hold
 * the same formats there) and returns null for 23-26.
 */
class XlsFormatTrackingListener extends FormatTrackingHSSFListener {

    private final Map<Integer, String> fileFormats = new HashMap<>();

    XlsFormatTrackingListener(HSSFListener childListener) {
        super(childListener);
    }

    @Override
    public void processRecordInternally(Record record) {
        if (record instanceof FormatRecord) {
            FormatRecord formatRecord = (FormatRecord) record;
            fileFormats.put(formatRecord.getIndexCode(), formatRecord.getFormatString());
        }
        super.processRecordInternally(record);
    }

    @Override
    public String getFormatString(int formatIndex) {
        String format = super.getFormatString(formatIndex);
        // index 0 is "General" everywhere; BuiltinFormats returns the passed-in format unchanged for it
        if (formatIndex <= 0 || format == null) {
            return format;
        }
        String fileFormat = fileFormats.get(formatIndex);
        return fileFormat == null ? format : fileFormat;
    }
}
