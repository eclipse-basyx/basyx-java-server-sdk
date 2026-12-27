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


package org.eclipse.digitaltwin.basyx.deserialization.factory;

import static org.eclipse.digitaltwin.basyx.deserialization.util.SubmodelElementValueDeserializationUtil.isTypeOfRangeValue;

import java.util.ArrayList;
import java.util.List;

import org.eclipse.digitaltwin.basyx.submodelservice.value.RangeValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.SubmodelElementCollectionValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.SubmodelElementListValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.SubmodelElementValue;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.DeserializationContext;

/**
 * Factory class to create deserialized {@link SubmodelElementListValue} based on
 * the content
 * 
 * @author danish
 *
 */
public class SubmodelElementListValueDeserializationFactory {
	
	private DeserializationContext ctxt;
	private JsonNode node;
	
	public SubmodelElementListValueDeserializationFactory(DeserializationContext ctxt, JsonNode node) {
		this.ctxt = ctxt;
		this.node = node;
	}
	
	/**
	 * Deserializes the corresponding {@link SubmodelElementListValue} based on the
	 * JSON content
	 * 
	 * @return {@link SubmodelElementListValue}
	 * 
	 */
	public SubmodelElementListValue create() throws JacksonException {
		List<SubmodelElementValue> submodelElementValues = new ArrayList<>();

		// Not ctxt.readTreeAsValue: it would read the numbers again without their text as sent
		for (JsonNode element : node)
			submodelElementValues.add(decodeItem(element));
		
		return new SubmodelElementListValue(submodelElementValues);
	}

	private SubmodelElementValue decodeItem(JsonNode element) {
		if (!isTypeOfRangeValue(element))
			return new SubmodelElementValueDeserializationFactory().create(ctxt, element);

		SubmodelElementCollectionValue fields = new SubmodelElementCollectionValueDeserializationFactory(ctxt, element).create();
		try {
			return new RangeValue.ListItem(ctxt.readTreeAsValue(element, RangeValue.class), fields);
		} catch (JacksonException e) {
			// Collection members can hold values that are not integer range bounds.
			return fields;
		}
	}
}
