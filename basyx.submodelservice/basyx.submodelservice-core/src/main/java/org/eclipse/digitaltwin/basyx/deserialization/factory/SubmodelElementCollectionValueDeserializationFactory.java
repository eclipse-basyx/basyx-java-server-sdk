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

import static org.eclipse.digitaltwin.basyx.deserialization.util.SubmodelElementValueDeserializationUtil.isTypeOfMultiLanguagePropertyValue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.eclipse.digitaltwin.basyx.submodelservice.value.AnnotatedRelationshipElementValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.EntityValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.SubmodelElementCollectionValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.SubmodelElementListValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.SubmodelElementValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.ValueOnly;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.DeserializationContext;

/**
 * Factory class to create deserialized {@link SubmodelElementCollectionValue} based on
 * the content
 * 
 * @author danish
 *
 */
public class SubmodelElementCollectionValueDeserializationFactory {
	
	private DeserializationContext ctxt;
	private JsonNode node;
	
	public SubmodelElementCollectionValueDeserializationFactory(DeserializationContext ctxt, JsonNode node) {
		this.ctxt = ctxt;
		this.node = node;
	}
	
	/**
	 * Deserializes the corresponding {@link SubmodelElementCollectionValue} based on the
	 * JSON content
	 * 
	 * @return {@link SubmodelElementCollectionValue}
	 * 
	 */
	public SubmodelElementCollectionValue create() throws JacksonException {
		return create(null);
	}

	SubmodelElementCollectionValue create(SubmodelElementValue typedItem) {
		Map<String, SubmodelElementValue> fields = new HashMap<>();
		var factory = new SubmodelElementValueDeserializationFactory();
		for (Map.Entry<String, JsonNode> entry : node.properties()) {
			String key = entry.getKey();
			JsonNode field = entry.getValue();
			if (typedItem instanceof EntityValue entity && key.equals("statements") && !isTypeOfMultiLanguagePropertyValue(field))
				fields.put(key, namedValues(entity.getStatements()));
			else if (typedItem instanceof AnnotatedRelationshipElementValue relationship && key.equals("annotation") && !isTypeOfMultiLanguagePropertyValue(field))
				fields.put(key, namedValues(relationship.getAnnotation()));
			else
				fields.put(key, factory.create(ctxt, field));
		}
		return new SubmodelElementCollectionValue(fields);
	}

	// Re-decoding statements or annotations for the collection view doubles the work at each level.
	private static SubmodelElementListValue namedValues(List<ValueOnly> children) {
		List<SubmodelElementValue> values = new ArrayList<>();
		for (ValueOnly child : children)
			values.add(new SubmodelElementCollectionValue(Map.of(child.getIdShort(), child.getSubmodelElementValue())));
		return new SubmodelElementListValue(values);
	}
}
