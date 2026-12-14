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

package org.apache.xmlbeans.impl.tool;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class SchemaCopyFindRelativeTest {

    private static final String SCHEMA =
        "<xs:schema xmlns:xs='http://www.w3.org/2001/XMLSchema'>" +
        "<xs:include schemaLocation='sub/inside.xsd'/>" +
        "<xs:include schemaLocation='../outside.xsd'/>" +
        "<xs:import namespace='urn:escaped' schemaLocation='../../../../../../escaped.xsd'/>" +
        "</xs:schema>";

    @Test
    void relativeLocationsStayUnderTheTargetDirectory(@TempDir File dir) throws IOException {
        File source = new File(dir, "source.xsd");
        Files.write(source.toPath(), SCHEMA.getBytes(StandardCharsets.UTF_8));

        URI target = new File(new File(dir, "copy"), "source.xsd").toURI();
        URI targetRoot = target.resolve(".");

        Map<URI, URI> copies = SchemaCopy.findAllRelative(source.toURI(), target);

        for (URI copied : copies.values()) {
            assertTrue(copied.toString().startsWith(targetRoot.toString()),
                copied + " is outside " + targetRoot);
        }
        assertEquals(2, copies.size());
        assertEquals(targetRoot.resolve("sub/inside.xsd"),
            copies.get(source.toURI().resolve("sub/inside.xsd")));
    }
}
