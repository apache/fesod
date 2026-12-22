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

package org.apache.fesod.sheet.read.metadata;

import java.util.List;
import lombok.EqualsAndHashCode;

/**
 * Read sheet
 *
 */
@EqualsAndHashCode
public class ReadSheet extends ReadBasicParameter {
    /**
     * Starting from 0
     */
    private Integer sheetNo;
    /**
     * sheet name
     */
    private String sheetName;
    /**
     * sheet hidden state
     */
    private boolean sheetHidden;
    /**
     * sheet very hidden state
     */
    private boolean sheetVeryHidden;
    /**
     * The maximum number of rows to read, including header rows.
     *
     * <p>A value of {@code 0} or {@code null} indicates no limit (i.e. read all rows).
     */
    public Integer numRows;

    /**
     * Resolver for column filtering and index remapping.
     */
    private ColumnIndexResolver columnIndexResolver = ColumnIndexResolver.PASS_THROUGH;

    public ReadSheet() {}

    public ReadSheet(Integer sheetNo) {
        this.sheetNo = sheetNo;
    }

    public ReadSheet(Integer sheetNo, String sheetName) {
        this.sheetNo = sheetNo;
        this.sheetName = sheetName;
    }

    public ReadSheet(Integer sheetNo, String sheetName, Integer numRows) {
        this.sheetNo = sheetNo;
        this.sheetName = sheetName;
        this.numRows = numRows;
    }

    public ReadSheet(Integer sheetNo, String sheetName, Integer numRows, ColumnIndexResolver columnIndexResolver) {
        this.sheetNo = sheetNo;
        this.sheetName = sheetName;
        this.numRows = numRows;
        this.columnIndexResolver = columnIndexResolver;
    }

    public Integer getSheetNo() {
        return sheetNo;
    }

    public void setSheetNo(Integer sheetNo) {
        this.sheetNo = sheetNo;
    }

    public String getSheetName() {
        return sheetName;
    }

    public void setSheetName(String sheetName) {
        this.sheetName = sheetName;
    }

    public Integer getNumRows() {
        return numRows;
    }

    public void setNumRows(Integer numRows) {
        this.numRows = numRows;
    }

    public boolean isHidden() {
        return sheetHidden;
    }

    public void setHidden(boolean sheetHidden) {
        this.sheetHidden = sheetHidden;
    }

    public boolean isVeryHidden() {
        return sheetVeryHidden;
    }

    public void setVeryHidden(boolean sheetVeryHidden) {
        this.sheetVeryHidden = sheetVeryHidden;
    }

    public ColumnIndexResolver getColumnIndexResolver() {
        return this.columnIndexResolver;
    }

    public void setIncludeColumnIndexes(List<Integer> columnIndexes) {
        this.columnIndexResolver = ColumnIndexResolver.fromInclude(columnIndexes);
    }

    public void setColumnIndexResolver(ColumnIndexResolver columnIndexResolver) {
        this.columnIndexResolver = columnIndexResolver;
    }

    public void copyBasicParameter(ReadSheet other) {
        if (other == null) {
            return;
        }
        this.setHeadRowNumber(other.getHeadRowNumber());
        this.setCustomReadListenerList(other.getCustomReadListenerList());
        this.setHead(other.getHead());
        this.setClazz(other.getClazz());
        this.setCustomConverterList(other.getCustomConverterList());
        this.setAutoTrim(other.getAutoTrim());
        this.setAutoStrip(other.getAutoStrip());
        this.setUse1904windowing(other.getUse1904windowing());
        this.setLocale(other.getLocale());
        this.setLocalizationContext(other.getLocalizationContext());
        this.setUseScientificFormat(other.getUseScientificFormat());
        this.setFiledCacheLocation(other.getFiledCacheLocation());
        this.setNumRows(other.getNumRows());
        this.setHidden(other.isHidden());
        this.setVeryHidden(other.isVeryHidden());
        this.setColumnIndexResolver(other.getColumnIndexResolver());
    }

    @Override
    public String toString() {
        return "ReadSheet{" + "sheetNo=" + sheetNo + ", sheetName='" + sheetName + ", sheetHidden='" + sheetHidden
                + ", sheetVeryHidden='" + sheetVeryHidden + '\'' + "} " + super.toString();
    }
}
