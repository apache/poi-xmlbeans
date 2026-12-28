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

import org.apache.xmlbeans.SchemaType;
import org.apache.xmlbeans.SchemaTypeLoader;
import org.apache.xmlbeans.XmlBeans;
import org.apache.xmlbeans.XmlObject;
import org.apache.xmlbeans.impl.xb.xsdschema.SchemaDocument;
import org.junit.jupiter.api.Test;

import javax.xml.namespace.QName;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class BinaryValueHashCodeTest {

    private static final String XSD = "http://www.w3.org/2001/XMLSchema";

    private static final int THREADS = 8;

    private static SchemaType type(String localName) {
        return XmlBeans.getBuiltinTypeSystem().findType(new QName(XSD, localName));
    }

    private static List<Throwable> runConcurrently(int rounds, Runnable body) throws InterruptedException {
        List<Throwable> thrown = Collections.synchronizedList(new ArrayList<>());
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(THREADS);

        for (int t = 0; t < THREADS; t++) {
            Thread thread = new Thread(() -> {
                try {
                    start.await();
                    for (int i = 0; i < rounds; i++) {
                        body.run();
                    }
                } catch (Throwable e) {
                    thrown.add(e);
                } finally {
                    done.countDown();
                }
            });
            thread.setDaemon(true);
            thread.start();
        }

        start.countDown();
        assertTrue(done.await(2, TimeUnit.MINUTES), "threads did not finish");
        return thrown;
    }

    @Test
    void concurrentValueHashCodeIsStable() throws Exception {
        String[][] values = {{"hexBinary", "0011223344556677"}, {"base64Binary", "QUJDREVGRw=="}};

        for (String[] value : values) {
            SchemaType type = type(value[0]);
            int expected = type.newValue(value[1]).valueHashCode();

            Set<Integer> seen = ConcurrentHashMap.newKeySet();
            List<Throwable> thrown = runConcurrently(1000,
                () -> seen.add(type.newValue(value[1]).valueHashCode()));

            assertEquals(Collections.emptyList(), thrown,
                "xs:" + value[0] + " valueHashCode() threw");
            assertEquals(Collections.singleton(expected), seen,
                "xs:" + value[0] + " '" + value[1] + "' hashes differently across threads");
        }
    }

    @Test
    void concurrentValidationReportsDuplicateBinaryKey() throws Exception {
        String xsd =
            "<xs:schema xmlns:xs='http://www.w3.org/2001/XMLSchema' " +
            "xmlns:t='urn:t' targetNamespace='urn:t' elementFormDefault='qualified'>" +
            "  <xs:element name='root'>" +
            "    <xs:complexType>" +
            "      <xs:sequence>" +
            "        <xs:element name='i' maxOccurs='unbounded'>" +
            "          <xs:complexType>" +
            "            <xs:attribute name='k' type='xs:hexBinary'/>" +
            "          </xs:complexType>" +
            "        </xs:element>" +
            "      </xs:sequence>" +
            "    </xs:complexType>" +
            "    <xs:unique name='u'>" +
            "      <xs:selector xpath='t:i'/>" +
            "      <xs:field xpath='@k'/>" +
            "    </xs:unique>" +
            "  </xs:element>" +
            "</xs:schema>";

        SchemaTypeLoader loader = XmlBeans.loadXsd(new XmlObject[]{SchemaDocument.Factory.parse(xsd)});
        String xml = "<t:root xmlns:t='urn:t'><t:i k='0011223344556677'/><t:i k='0011223344556677'/></t:root>";

        // the key table buckets field values by valueHashCode, so a hash that depends on what
        // other documents are hashing hides the duplicate
        AtomicInteger missed = new AtomicInteger();
        List<Throwable> thrown = runConcurrently(500, () -> {
            try {
                if (loader.parse(xml, null, null).validate()) {
                    missed.incrementAndGet();
                }
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });

        assertEquals(Collections.emptyList(), thrown, "validate() threw");
        assertEquals(0, missed.get(), "duplicate xs:unique key was not reported");
    }
}
