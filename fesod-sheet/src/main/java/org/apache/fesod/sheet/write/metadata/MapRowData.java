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

package org.apache.fesod.sheet.write.metadata;

import java.util.Collection;
import java.util.Map;
import java.util.TreeSet;

/**
 * A map row of data.
 *
 *
 */
public class MapRowData implements RowData {

    private final Map<Integer, ?> map;

    public MapRowData(Map<Integer, ?> map) {
        this.map = map;
    }

    @Override
    public Object get(int index) {
        return map.get(index);
    }

    @Override
    public int size() {
        return map.size();
    }

    @Override
    public boolean isEmpty() {
        return map.isEmpty();
    }

    @Override
    public boolean containsIndex(int index) {
        return map.containsKey(index);
    }

    @Override
    public Collection<Integer> indexes() {
        TreeSet<Integer> indexes = new TreeSet<>();
        for (Integer index : map.keySet()) {
            if (index != null) {
                indexes.add(index);
            }
        }
        return indexes;
    }
}
