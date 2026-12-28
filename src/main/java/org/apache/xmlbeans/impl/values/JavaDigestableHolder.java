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

package org.apache.xmlbeans.impl.values;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.stream.Stream;

abstract class JavaDigestableHolder extends XmlObjectBase {
    protected byte[] _value;

    //because computing hashcode is expensive we'll cache it
    protected boolean _hashcached = false;
    protected int hashcode = 0;
    private static final String DIGEST_ALGORITHM;

    static {
        DIGEST_ALGORITHM = Stream.of("MD5", "SHA-1")
            .filter(JavaDigestableHolder::isAvailable)
            .findFirst()
            .orElseThrow(() -> new IllegalStateException("Cannot find any suitable hash algorithm"));
    }

    private static boolean isAvailable(String algorithm) {
        try {
            MessageDigest.getInstance(algorithm);
            return true;
        }
        catch (NoSuchAlgorithmException ex) {
            return false;
        }
    }

    /**
     * A MessageDigest buffers the bytes it is fed, so it cannot be shared: holders in
     * different documents hash at the same time because each document has its own lock.
     */
    private static MessageDigest newDigest() {
        try {
            return MessageDigest.getInstance(DIGEST_ALGORITHM);
        }
        catch (NoSuchAlgorithmException ex) {
            // the algorithm was resolved above
            throw new IllegalStateException(ex);
        }
    }

    protected int value_hash_code() {
        if (_hashcached) {
            return hashcode;
        }

        _hashcached = true;

        if (_value == null) {
            return hashcode = 0;
        }

        byte[] res = newDigest().digest(_value);
        return hashcode = (res[0] << 24) | (res[1] << 16) | (res[2] << 8) | res[3];
    }
}
