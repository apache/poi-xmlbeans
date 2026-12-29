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

package org.apache.xmlbeans.impl.store;

import org.apache.xmlbeans.XmlException;
import org.apache.xmlbeans.XmlObject;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Attr;
import org.w3c.dom.DOMException;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * The reserved xmlns prefix and the xmlns namespace only go together, and an
 * attribute that uses one without the other ends up written out as a namespace
 * declaration the caller never asked for.
 */
public class DomXmlnsAttributeNameTest {

    private static final String XMLNS_URI = "http://www.w3.org/2000/xmlns/";

    private static XmlObject parse() throws XmlException {
        return XmlObject.Factory.parse("<root/>");
    }

    private static Document doc() throws XmlException {
        return (Document) parse().getDomNode();
    }

    @Test
    void xmlnsPrefixNeedsTheXmlnsNamespace() throws XmlException {
        Document doc = doc();

        DOMException e = assertThrows(DOMException.class,
            () -> doc.createAttributeNS("http://example.org/ns", "xmlns:p"));

        assertEquals(DOMException.NAMESPACE_ERR, e.code);
    }

    @Test
    void xmlnsNamespaceNeedsTheXmlnsPrefix() throws XmlException {
        Document doc = doc();

        DOMException e = assertThrows(DOMException.class,
            () -> doc.createAttributeNS(XMLNS_URI, "foo:bar"));

        assertEquals(DOMException.NAMESPACE_ERR, e.code);
    }

    @Test
    void namespaceDeclarationsAreStillCreatable() throws XmlException {
        Document doc = doc();

        Attr prefixed = doc.createAttributeNS(XMLNS_URI, "xmlns:p");
        assertEquals("xmlns", prefixed.getPrefix());
        assertEquals("p", prefixed.getLocalName());
        assertEquals(XMLNS_URI, prefixed.getNamespaceURI());

        Attr dflt = doc.createAttributeNS(XMLNS_URI, "xmlns");
        assertEquals("xmlns", dflt.getNodeName());
        assertEquals(XMLNS_URI, dflt.getNamespaceURI());
    }

    @Test
    void settingANamespaceDeclarationStillWorks() throws XmlException {
        XmlObject xo = parse();
        Element root = ((Document) xo.getDomNode()).getDocumentElement();

        root.setAttributeNS(XMLNS_URI, "xmlns:p", "http://example.org/ns");

        assertEquals("<root xmlns:p=\"http://example.org/ns\"/>", xo.xmlText());
    }
}
