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

package org.apache.fesod.sheet.converter;

import org.apache.fesod.sheet.converters.url.CidrBlock;
import org.apache.fesod.sheet.testkit.Tags;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Tests {@link CidrBlock}.
 */
@Tag(Tags.UNIT)
class CidrBlockTest {

    @Test
    void parseIpv4Literal() {
        CidrBlock block = CidrBlock.parse("192.168.1.0/24");

        Assertions.assertEquals(24, block.getPrefixLength());
        Assertions.assertArrayEquals(new byte[] {(byte) 192, (byte) 168, 1, 0}, block.getNetworkAddress());
    }

    @Test
    void parseIpv6Literal() {
        CidrBlock block = CidrBlock.parse("2001:db8::/32");

        Assertions.assertEquals(32, block.getPrefixLength());
        Assertions.assertEquals(16, block.getNetworkAddress().length);
    }

    @Test
    void rejectHostname() {
        IllegalArgumentException exception =
                Assertions.assertThrows(IllegalArgumentException.class, () -> CidrBlock.parse("example.com/24"));

        Assertions.assertEquals("CIDR address is invalid", exception.getMessage());
    }

    @Test
    void rejectLocalhost() {
        IllegalArgumentException exception =
                Assertions.assertThrows(IllegalArgumentException.class, () -> CidrBlock.parse("localhost/8"));

        Assertions.assertEquals("CIDR address is invalid", exception.getMessage());
    }

    @Test
    void rejectIpv6ZoneId() {
        Assertions.assertThrows(IllegalArgumentException.class, () -> CidrBlock.parse("fe80::1%eth0/64"));
    }

    @Test
    void rejectNonLiteralAddress() {
        Assertions.assertThrows(IllegalArgumentException.class, () -> CidrBlock.parse("not-a-cidr/24"));
    }

    @Test
    void rejectPrefixOutOfRange() {
        IllegalArgumentException exception =
                Assertions.assertThrows(IllegalArgumentException.class, () -> CidrBlock.parse("10.0.0.0/33"));

        Assertions.assertEquals("CIDR prefix length is out of range", exception.getMessage());
    }

    @Test
    void rejectNull() {
        Assertions.assertThrows(IllegalArgumentException.class, () -> CidrBlock.parse(null));
    }
}
