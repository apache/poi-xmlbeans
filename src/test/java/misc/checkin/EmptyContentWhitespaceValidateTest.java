/*   Copyright 2004 The Apache Software Foundation
 *
 *   Licensed under the Apache License, Version 2.0 (the "License");
 *   you may not use this file except in compliance with the License.
 *   You may obtain a copy of the License at
 *
 *       http://www.apache.org/licenses/LICENSE-2.0
 *
 *   Unless required by applicable law or agreed to in writing, software
 *   distributed under the License is distributed on an "AS IS" BASIS,
 *   WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *   See the License for the specific language governing permissions and
 *  limitations under the License.
 */

package misc.checkin;

import org.apache.xmlbeans.SchemaTypeLoader;
import org.apache.xmlbeans.XmlBeans;
import org.apache.xmlbeans.XmlError;
import org.apache.xmlbeans.XmlErrorCodes;
import org.apache.xmlbeans.XmlObject;
import org.apache.xmlbeans.XmlOptions;
import org.apache.xmlbeans.impl.xb.xsdschema.SchemaDocument;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class EmptyContentWhitespaceValidateTest {

    private static final String XSD =
        "<xs:schema xmlns:xs='http://www.w3.org/2001/XMLSchema' xmlns:t='urn:t' " +
        "targetNamespace='urn:t' elementFormDefault='qualified'>" +
        "  <xs:element name='empty'><xs:complexType>" +
        "    <xs:attribute name='a' type='xs:int'/>" +
        "  </xs:complexType></xs:element>" +
        "  <xs:complexType name='restrictedEmpty'><xs:complexContent>" +
        "    <xs:restriction base='xs:anyType'><xs:attribute name='a' type='xs:int'/></xs:restriction>" +
        "  </xs:complexContent></xs:complexType>" +
        "  <xs:element name='rempty' type='t:restrictedEmpty'/>" +
        "  <xs:element name='elementOnly'><xs:complexType><xs:sequence>" +
        "    <xs:element name='c' type='xs:int'/>" +
        "  </xs:sequence></xs:complexType></xs:element>" +
        "  <xs:element name='mixed'><xs:complexType mixed='true'><xs:sequence>" +
        "    <xs:element name='c' type='xs:int' minOccurs='0'/>" +
        "  </xs:sequence></xs:complexType></xs:element>" +
        "</xs:schema>";

    private static SchemaTypeLoader loader;

    @BeforeAll
    static void compile() throws Exception {
        loader = XmlBeans.loadXsd(new XmlObject[]{SchemaDocument.Factory.parse(XSD)});
    }

    private static List<String> validate(String xml) throws Exception {
        XmlObject doc = loader.parse(xml, null, null);
        List<XmlError> errors = new ArrayList<>();
        boolean valid = doc.validate(new XmlOptions().setErrorListener(errors));
        assertEquals(errors.isEmpty(), valid, errors.toString());
        return errors.stream().map(XmlError::getErrorCode).collect(Collectors.toList());
    }

    @Test
    void whiteSpaceIsContentInAnEmptyContentType() throws Exception {
        String expected = XmlErrorCodes.ELEM_COMPLEX_TYPE_LOCALLY_VALID$EMPTY_WITH_CONTENT;

        assertEquals(List.of(expected), validate("<empty xmlns='urn:t'>   </empty>"));
        assertEquals(List.of(expected), validate("<empty xmlns='urn:t'>\n  </empty>"));
        assertEquals(List.of(expected), validate("<empty xmlns='urn:t'><![CDATA[ ]]></empty>"));
        assertEquals(List.of(expected), validate("<empty xmlns='urn:t' a='1'> </empty>"));
        assertEquals(List.of(expected), validate("<rempty xmlns='urn:t'> </rempty>"));

        // non white space content was already reported
        assertEquals(List.of(expected), validate("<empty xmlns='urn:t'>x</empty>"));
    }

    @Test
    void whiteSpaceStillAllowedElsewhere() throws Exception {
        assertTrue(validate("<empty xmlns='urn:t'/>").isEmpty());
        assertTrue(validate("<empty xmlns='urn:t' a='1'/>").isEmpty());
        assertTrue(validate("<rempty xmlns='urn:t'/>").isEmpty());
        assertTrue(validate("<elementOnly xmlns='urn:t'>\n  <c>1</c>\n</elementOnly>").isEmpty());
        assertTrue(validate("<mixed xmlns='urn:t'> text <c>1</c> more </mixed>").isEmpty());
    }
}
