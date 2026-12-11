/*******************************************************************************
 * Copyright (C) 2026 the Eclipse BaSyx Authors
 * 
 * Permission is hereby granted, free of charge, to any person obtaining
 * a copy of this software and associated documentation files (the
 * "Software"), to deal in the Software without restriction, including
 * without limitation the rights to use, copy, modify, merge, publish,
 * distribute, sublicense, and/or sell copies of the Software, and to
 * permit persons to whom the Software is furnished to do so, subject to
 * the following conditions:
 * 
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 * 
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND,
 * EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF
 * MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND
 * NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE
 * LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION
 * OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION
 * WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 * 
 * SPDX-License-Identifier: MIT
 ******************************************************************************/

package org.eclipse.digitaltwin.basyx.serialization;

import org.eclipse.digitaltwin.aas4j.v3.dataformat.core.DeserializationException;
import org.eclipse.digitaltwin.aas4j.v3.dataformat.core.SerializationException;
import org.eclipse.digitaltwin.aas4j.v3.dataformat.json.JsonDeserializer;
import org.eclipse.digitaltwin.aas4j.v3.dataformat.json.JsonSerializer;
import org.eclipse.digitaltwin.basyx.core.exceptions.FailedToDeepCopyException;

/**
 * Deep copies AAS metamodel objects through their JSON serialization
 */
public final class DeepCopyUtil {

	// Reused: creating them builds a new Jackson mapper, which costs more than copying a small element
	private static final JsonSerializer SERIALIZER = new JsonSerializer();
	private static final JsonDeserializer DESERIALIZER = new JsonDeserializer();

	private DeepCopyUtil() {
	}

	/**
	 * @param object the object to copy
	 * @param type   the metamodel interface to read the copy as, e.g.
	 *               SubmodelElement.class
	 * @param id     the id or idShort of the object, for the error message
	 * @return a deep copy of the object
	 * @throws FailedToDeepCopyException
	 */
	public static <T> T deepCopy(T object, Class<T> type, String id) {
		try {
			return DESERIALIZER.read(SERIALIZER.write(object), type);
		} catch (SerializationException | DeserializationException e) {
			throw new FailedToDeepCopyException(id, e);
		}
	}
}
