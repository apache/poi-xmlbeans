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
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * The id map behind getElementById is filled as the document is loaded and is not
 * refreshed by every edit, so the lookup has to confirm an entry before answering
 * with it.
 */
public class DomGetElementByIdTest {

    private static Document parse() throws XmlException {
        return (Document) XmlObject.Factory.parse("<root><alpha id='a'/><beta id='b'/></root>").getDomNode();
    }

    private static Element first(Document d) {
        return (Element) d.getDocumentElement().getFirstChild();
    }

    @Test
    void resolvesIdsOfALoadedDocument() throws XmlException {
        Document d = parse();
        Element alpha = first(d);
        assertSame(alpha, d.getElementById("a"));
        assertSame(alpha.getNextSibling(), d.getElementById("b"));
        assertNull(d.getElementById("c"));
    }

    @Test
    void detachedElementIsNotResolved() throws XmlException {
        Document d = parse();
        Element alpha = first(d);
        d.getDocumentElement().removeChild(alpha);
        // the entry used to be dropped but returned anyway, so the first lookup
        // answered with the detached element and only the second one returned null
        assertNull(d.getElementById("a"));
        assertNull(d.getElementById("a"));
    }

    @Test
    void renamedIdIsNotResolvedUnderItsOldValue() throws XmlException {
        Document d = parse();
        Element alpha = first(d);
        alpha.setAttribute("id", "z");
        assertNull(d.getElementById("a"));
        assertSame(alpha, d.getElementById("z"));

        d = parse();
        alpha = first(d);
        alpha.getAttributeNode("id").setValue("z");
        assertNull(d.getElementById("a"));
        assertSame(alpha, d.getElementById("z"));
    }

    @Test
    void idRewrittenThroughTheAttributeTextNodeIsNotResolved() throws XmlException {
        Document d = parse();
        Element alpha = first(d);
        alpha.getAttributeNode("id").getFirstChild().setNodeValue("z");
        assertNull(d.getElementById("a"));
    }

    @Test
    void replacedAttributeNodeIsNotResolvedUnderItsOldValue() throws XmlException {
        Document d = parse();
        Element alpha = first(d);
        Attr replacement = d.createAttribute("id");
        replacement.setValue("z");
        alpha.setAttributeNode(replacement);
        assertNull(d.getElementById("a"));
    }

    @Test
    void idMovedToAnotherElementResolvesToThatElement() throws XmlException {
        Document d = parse();
        Element alpha = first(d);
        Element beta = (Element) alpha.getNextSibling();
        alpha.setAttribute("id", "q");
        beta.setAttribute("id", "a");
        assertSame(beta, d.getElementById("a"));
        assertSame(alpha, d.getElementById("q"));
    }

    @Test
    void idTakenOverByAnotherElementStaysResolvable() throws XmlException {
        Document d = parse();
        Element alpha = first(d);
        Element beta = (Element) alpha.getNextSibling();
        // beta takes the id while alpha still holds it; alpha letting go of it afterwards
        // must not drop beta's entry
        beta.setAttribute("id", "a");
        alpha.setAttribute("id", "q");
        assertSame(beta, d.getElementById("a"));
        assertSame(alpha, d.getElementById("q"));
        assertNull(d.getElementById("b"));

        d = parse();
        alpha = first(d);
        beta = (Element) alpha.getNextSibling();
        beta.setAttribute("id", "a");
        alpha.removeAttribute("id");
        assertSame(beta, d.getElementById("a"));
    }

    @Test
    void detachedIdAttributeCanBeChanged() throws XmlException {
        Document d = parse();
        Element alpha = first(d);
        Attr id = alpha.removeAttributeNode(alpha.getAttributeNode("id"));
        // the attribute has no owner element any more, so there is nothing to map
        id.setValue("z");
        assertEquals("z", id.getValue());
        assertNull(d.getElementById("a"));
        assertNull(d.getElementById("z"));
    }

    @Test
    void concurrentLookupsAndEditsDoNotDisturbEachOther() throws Exception {
        Document d = parse();
        Element alpha = first(d);
        Element beta = (Element) alpha.getNextSibling();
        AtomicReference<Throwable> failure = new AtomicReference<>();

        // the lookup reads attribute values, which goes through state shared by the whole
        // document, so it has to take the same lock as the edits
        Thread reader = new Thread(() -> {
            try {
                for (int i = 0; i < 20000; i++) {
                    assertSame(alpha, d.getElementById("a"));
                }
            } catch (Throwable t) {
                failure.set(t);
            }
        });
        reader.start();
        try {
            for (int i = 0; i < 20000; i++) {
                String value = "value" + i;
                beta.setAttribute("other", value);
                assertEquals(value, beta.getAttribute("other"));
            }
        } finally {
            reader.join();
        }
        assertNull(failure.get());
    }

    @Test
    void removedIdAttributeIsNotResolved() throws XmlException {
        Document d = parse();
        first(d).removeAttribute("id");
        assertNull(d.getElementById("a"));
    }
}
