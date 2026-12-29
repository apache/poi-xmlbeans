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

import org.apache.xmlbeans.XmlBeans;
import org.apache.xmlbeans.XmlCursor;
import org.apache.xmlbeans.XmlObject;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import javax.xml.namespace.QName;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

public class LocaleQNameCacheThreadTest {

    private static final String URI = "urn:LocaleQNameCacheThreadTest";

    /**
     * A QNameCache is not thread safe, each thread has its own. A document that is created on
     * one thread and used on another must pool its names in the cache of the thread using it.
     */
    @Test
    void documentUsesTheQNameCacheOfTheCallingThread() throws Exception {
        AtomicReference<XmlObject> created = new AtomicReference<>();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Thread creator = new Thread(() -> {
            try {
                created.set(XmlObject.Factory.parse("<root/>"));
            } catch (Throwable t) {
                failure.set(t);
            }
        });
        creator.start();
        creator.join();
        assertNull(failure.get());

        XmlObject doc = created.get();
        Document dom = (Document) doc.getDomNode();
        Element child = dom.createElementNS(URI, "p:child");
        dom.getDocumentElement().appendChild(child);

        QName name;
        try (XmlCursor cursor = doc.newCursor()) {
            cursor.toFirstChild();
            cursor.toFirstChild();
            name = cursor.getName();
        }

        assertEquals(new QName(URI, "child", "p"), name);
        assertSame(XmlBeans.getQNameCache().getName(URI, "child", "p"), name,
            "the name was pooled in the cache of another thread");
    }
}
