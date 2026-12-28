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

package misc.checkin;

import org.apache.xmlbeans.XmlBeans;
import org.apache.xmlbeans.XmlDouble;
import org.apache.xmlbeans.XmlException;
import org.apache.xmlbeans.XmlFloat;
import org.apache.xmlbeans.XmlObject;
import org.apache.xmlbeans.impl.xb.xsdschema.SchemaDocument;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * NaN equals itself and is incomparable with every other float or double, so
 * compareValue has to answer 2 for it and not place it above every number.
 */
public class NanCompareValueTest {

    private static final int INCOMPARABLE = 2;

    private static XmlObject dbl(String lexical) {
        return XmlDouble.type.newValue(lexical);
    }

    private static XmlObject flt(String lexical) {
        return XmlFloat.type.newValue(lexical);
    }

    @Test
    void nanIsIncomparableWithEveryOtherDouble() {
        for (String other : new String[]{"0", "-1.5", "INF", "-INF"}) {
            assertEquals(INCOMPARABLE, dbl("NaN").compareValue(dbl(other)), "NaN vs " + other);
            assertEquals(INCOMPARABLE, dbl(other).compareValue(dbl("NaN")), other + " vs NaN");
            assertFalse(dbl("NaN").valueEquals(dbl(other)), "NaN vs " + other);
        }
    }

    @Test
    void nanIsIncomparableWithEveryOtherFloat() {
        for (String other : new String[]{"0", "-1.5", "INF", "-INF"}) {
            assertEquals(INCOMPARABLE, flt("NaN").compareValue(flt(other)), "NaN vs " + other);
            assertEquals(INCOMPARABLE, flt(other).compareValue(flt("NaN")), other + " vs NaN");
            assertFalse(flt("NaN").valueEquals(flt(other)), "NaN vs " + other);
        }
    }

    @Test
    void nanEqualsItself() {
        assertEquals(0, dbl("NaN").compareValue(dbl("NaN")));
        assertEquals(0, flt("NaN").compareValue(flt("NaN")));
        assertTrue(dbl("NaN").valueEquals(dbl("NaN")));
        assertTrue(flt("NaN").valueEquals(flt("NaN")));
        assertEquals(0, dbl("NaN").compareTo(dbl("NaN")));
        assertEquals(0, flt("NaN").compareTo(flt("NaN")));
    }

    @Test
    void compareToRejectsNanAgainstANumber() {
        // compareTo has no result for an incomparable pair, so it throws as it does
        // for the other partially ordered types
        assertThrows(ClassCastException.class, () -> dbl("NaN").compareTo(dbl("0")));
        assertThrows(ClassCastException.class, () -> dbl("0").compareTo(dbl("NaN")));
        assertThrows(ClassCastException.class, () -> flt("NaN").compareTo(flt("0")));
        assertThrows(ClassCastException.class, () -> flt("0").compareTo(flt("NaN")));
    }

    @Test
    void numbersKeepTheirOrder() {
        assertEquals(-1, dbl("0").compareValue(dbl("1")));
        assertEquals(1, dbl("INF").compareValue(dbl("1")));
        assertEquals(-1, dbl("-INF").compareValue(dbl("1")));
        assertEquals(0, dbl("-0").compareValue(dbl("0")));
        assertEquals(-1, flt("0").compareValue(flt("1")));
        assertEquals(1, flt("INF").compareValue(flt("1")));
        assertEquals(-1, flt("-INF").compareValue(flt("1")));
        assertEquals(0, flt("-0").compareValue(flt("0")));
    }

    @Test
    void nanBoundCannotRestrictANumberBound() throws Exception {
        // a derived bound has to be comparable with the bound it restricts, so the schema
        // compiler rejects NaN over a number and a number over NaN
        for (String type : new String[]{"float", "double"}) {
            for (String facet : new String[]{"minInclusive", "minExclusive", "maxInclusive", "maxExclusive"}) {
                // a tighter number is still accepted
                String tighter = facet.startsWith("min") ? "1" : "-1";
                assertTrue(compiles(type, facet, "0", tighter), type + " " + facet + " " + tighter + " over 0");
                assertFalse(compiles(type, facet, "0", "NaN"), type + " " + facet + " NaN over 0");
                assertFalse(compiles(type, facet, "NaN", "0"), type + " " + facet + " 0 over NaN");
            }
        }
    }

    private static boolean compiles(String type, String facet, String baseBound, String derivedBound)
        throws XmlException {
        String xsd =
            "<xs:schema xmlns:xs='http://www.w3.org/2001/XMLSchema' xmlns:t='urn:t' targetNamespace='urn:t'>" +
            "  <xs:simpleType name='base'>" +
            "    <xs:restriction base='xs:" + type + "'><xs:" + facet + " value='" + baseBound + "'/></xs:restriction>" +
            "  </xs:simpleType>" +
            "  <xs:simpleType name='derived'>" +
            "    <xs:restriction base='t:base'><xs:" + facet + " value='" + derivedBound + "'/></xs:restriction>" +
            "  </xs:simpleType>" +
            "</xs:schema>";
        try {
            XmlBeans.loadXsd(SchemaDocument.Factory.parse(xsd));
            return true;
        } catch (XmlException e) {
            return false;
        }
    }
}
