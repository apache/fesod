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

package org.apache.fesod.sheet.converters.path;

import java.nio.file.Path;
import java.nio.file.Paths;
import org.apache.fesod.common.util.StringUtils;
import org.apache.fesod.sheet.converters.Converter;
import org.apache.fesod.sheet.enums.CellDataTypeEnum;
import org.apache.fesod.sheet.metadata.GlobalConfiguration;
import org.apache.fesod.sheet.metadata.data.ReadCellData;
import org.apache.fesod.sheet.metadata.data.WriteCellData;
import org.apache.fesod.sheet.metadata.property.ExcelContentProperty;

/**
 * Converts {@link Path} values to strings with {@link Path#toString()} and reads strings using
 * {@link Paths#get(String, String...)}, so relative and absolute paths are both accepted and invalid input fails
 * the same way it does in the JDK. Blank strings are treated as missing values, like blank cells. Leading and
 * trailing whitespace is trimmed before parsing.
 *
 * <p>The written form uses the platform file separator, matching how the JDK itself round-trips paths within one
 * platform.
 */
public class PathStringConverter implements Converter<Path> {

    @Override
    public Class<Path> supportJavaTypeKey() {
        return Path.class;
    }

    @Override
    public CellDataTypeEnum supportExcelTypeKey() {
        return CellDataTypeEnum.STRING;
    }

    @Override
    public Path convertToJavaData(
            ReadCellData<?> cellData, ExcelContentProperty contentProperty, GlobalConfiguration globalConfiguration) {
        String value = cellData.getStringValue();
        return StringUtils.isBlank(value) ? null : Paths.get(value.trim());
    }

    @Override
    public WriteCellData<?> convertToExcelData(
            Path value, ExcelContentProperty contentProperty, GlobalConfiguration globalConfiguration) {
        return new WriteCellData<>(value.toString());
    }
}
