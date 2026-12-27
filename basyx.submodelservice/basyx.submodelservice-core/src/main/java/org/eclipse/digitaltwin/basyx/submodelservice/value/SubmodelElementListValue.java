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
import java.util.Map;
import java.util.function.Supplier;

import org.eclipse.digitaltwin.aas4j.v3.model.SubmodelElement;
import org.eclipse.digitaltwin.aas4j.v3.model.SubmodelElementCollection;
import org.eclipse.digitaltwin.aas4j.v3.model.SubmodelElementList;

/**
 * Represents the submodel element {@link SubmodelElementList} value
 * 
 * @author danish
 *
 */
public class SubmodelElementListValue implements SubmodelElementValue {
	private List<SubmodelElementValue> submodelElementValues;
	private Map<SubmodelElementValue, Supplier<SubmodelElementCollectionValue>> originalFields = Map.of();
	
	@SuppressWarnings("unused")
	private SubmodelElementListValue() {
		super();
	}

	public SubmodelElementListValue(List<SubmodelElementValue> submodelElementValues) {
		this.submodelElementValues = submodelElementValues;
	}

	public SubmodelElementListValue(List<SubmodelElementValue> values, Map<SubmodelElementValue, Supplier<SubmodelElementCollectionValue>> originalFields) {
		this(values);
		this.originalFields = originalFields;
	}

	/** Select the collection interpretation of an ambiguous JSON item before editing its fields. */
	public SubmodelElementValue useCollectionValue(int index) {
		SubmodelElementValue item = submodelElementValues.get(index);
		SubmodelElementValue selected = collectionValue(item);
		if (selected != item)
			submodelElementValues.set(index, selected);
		return selected;
	}

	/** Resolve a PATCH against the stored element without changing the caller’s list. */
	public SubmodelElementValue valueForTarget(int index, SubmodelElement target) {
		SubmodelElementValue item = submodelElementValues.get(index);
		return target instanceof SubmodelElementCollection ? collectionValue(item) : item;
	}

	/** Preserve JSON scalars when integer or string getters would coerce the original values. */
	public SubmodelElementValue valueForSerialization(SubmodelElementValue item) {
		return item instanceof RangeValue || item instanceof FileBlobValue ? collectionValue(item) : item;
	}

	private SubmodelElementValue collectionValue(SubmodelElementValue item) {
		var fields = originalFields.get(item);
		return fields == null ? item : fields.get();
	}

	public List<SubmodelElementValue> getSubmodelElementValues() {
		return submodelElementValues;
	}

}
