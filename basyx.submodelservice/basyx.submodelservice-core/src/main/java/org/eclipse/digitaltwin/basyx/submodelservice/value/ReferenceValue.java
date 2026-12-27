/*******************************************************************************
 * Copyright (C) 2023 the Eclipse BaSyx Authors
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
package org.eclipse.digitaltwin.basyx.submodelservice.value;

import java.util.List;

import org.eclipse.digitaltwin.aas4j.v3.model.Key;
import org.eclipse.digitaltwin.aas4j.v3.model.Reference;
import org.eclipse.digitaltwin.aas4j.v3.model.ReferenceTypes;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultReference;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Represents the model element {@link Reference} value
 * 
 * @author danish
 *
 */
public class ReferenceValue {
	private ReferenceTypes type;
	private List<Key> keys;
	
	@JsonCreator
	private static ReferenceValue fromJson(@JsonProperty("type") ReferenceTypes type, @JsonProperty("keys") List<Key> keys) {
		if (type == null || keys == null || keys.isEmpty() || keys.stream().anyMatch(key -> key == null || key.getType() == null || key.getValue() == null))
			throw new IllegalArgumentException("Expected a reference type and non-empty keys with type and value");

		return new ReferenceValue(type, keys);
	}
	
	public ReferenceValue(ReferenceTypes type, List<Key> keys) {
		this.type = type;
		this.keys = keys;
	}

	public ReferenceValue(Reference reference) {
		this.type = reference.getType();
		this.keys = reference.getKeys();
	}

	public ReferenceTypes getType() {
		return type;
	}

	public List<Key> getKeys() {
		return keys;
	}

	public Reference toReference() {
		return new DefaultReference.Builder().type(type).keys(keys).build();
	}
}
