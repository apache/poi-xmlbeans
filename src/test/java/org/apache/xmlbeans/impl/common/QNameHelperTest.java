/*   Licensed to the Apache Software Foundation (ASF) under one or more
 *   contributor license agreements.  See the NOTICE file distributed with
 *   this work for additional information regarding copyright ownership.
 *   The ASF licenses this file to You under the Apache License, Version 2.0
 *   (the "License"); you may not use this file except in compliance with
 *   the License.  You may obtain a copy of the License at
 *
 *       http://www.apache.org/licenses/LICENSE-2.0
 *
 *   Unless required by applicable law or agreed to in writing, software
 *   distributed under the License is distributed on an "AS IS" BASIS,
 *   WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *   See the License for the specific language governing permissions and
 *   limitations under the License.
 */

package org.apache.xmlbeans.impl.common;

import org.apache.xmlbeans.xml.stream.XMLName;
import org.junit.jupiter.api.Test;

import javax.xml.namespace.QName;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class QNameHelperTest {

    private static final String U10000 = "𐀀";
    private static final String U10001 = "𐀁";

    @Test
    void hexsafeKeepsAsciiAlphanumeric() {
        assertEquals("Hello_20There", QNameHelper.hexsafe("Hello There"));
    }

    @Test
    void hexsafeEscapesBmpCharacterAsUtf8() {
        assertEquals("_C3_A9", QNameHelper.hexsafe("é"));
    }

    @Test
    void hexsafeEscapesSupplementaryCharacterAsUtf8() {
        assertEquals("_F0_90_80_80", QNameHelper.hexsafe(U10000));
        assertEquals("a_F0_90_80_80b", QNameHelper.hexsafe("a" + U10000 + "b"));
    }

    @Test
    void hexsafeKeepsSupplementaryCharactersDistinct() {
        assertNotEquals(QNameHelper.hexsafe(U10000), QNameHelper.hexsafe(U10001));
        assertNotEquals(QNameHelper.hexsafe(U10000), QNameHelper.hexsafe("??"));
    }

    @Test
    void hexsafedirKeepsSupplementaryNamespacesDistinct() {
        QName first = new QName("urn:ns" + U10000, "doc");
        QName second = new QName("urn:ns" + U10001, "doc");
        assertNotEquals(QNameHelper.hexsafedir(first), QNameHelper.hexsafedir(second));
    }

    @Test
    void xmlNameHexsafedirKeepsSupplementaryNamespacesDistinct() {
        XMLName first = XMLNameHelper.forLNS("doc", "urn:ns" + U10000);
        XMLName second = XMLNameHelper.forLNS("doc", "urn:ns" + U10001);
        assertNotEquals(XMLNameHelper.hexsafedir(first), XMLNameHelper.hexsafedir(second));
    }
}
