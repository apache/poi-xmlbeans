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

package org.apache.xmlbeans.impl.tool;

import static org.junit.jupiter.api.Assertions.*;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import org.apache.xmlbeans.impl.common.IOUtil;
import org.junit.jupiter.api.Test;

public class SchemaCodeGeneratorTempDirTest {

    @Test
    public void testTempDirIsPrivateToItsOwner() throws IOException {
        Path tmpDir = IOUtil.getTempDir();
        Set<String> before = listXbeanTempFiles(tmpDir);

        File dir = SchemaCodeGenerator.createTempDir();
        try {
            assertTrue(dir.isDirectory(), dir + " was not created");
            assertEquals(0, dir.list().length, dir + " is not a fresh directory");

            // the name must not be derived from a temp file left sitting in the shared
            // temp directory, where it can be read before the directory itself exists
            assertEquals(before, listXbeanTempFiles(tmpDir), "stray temp file left behind");

            PosixFileAttributeView posix =
                Files.getFileAttributeView(dir.toPath(), PosixFileAttributeView.class);
            if (posix != null) {
                Set<PosixFilePermission> expected = PosixFilePermissions.fromString("rwx------");
                assertEquals(expected, posix.readAttributes().permissions(),
                    "generated sources and classes are readable by other local users");
            }
        } finally {
            SchemaCodeGenerator.tryHardToDelete(dir);
        }
    }

    private static Set<String> listXbeanTempFiles(Path tmpDir) {
        String[] names = tmpDir.toFile().list(
            (d, n) -> n.startsWith("xbean") && n.endsWith(".tmp") && new File(d, n).isFile());
        return names == null ? new HashSet<>() : new HashSet<>(Arrays.asList(names));
    }
}
