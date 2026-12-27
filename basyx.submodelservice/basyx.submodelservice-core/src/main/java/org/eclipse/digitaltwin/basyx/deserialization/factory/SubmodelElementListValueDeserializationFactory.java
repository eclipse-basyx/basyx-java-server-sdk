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

import static org.eclipse.digitaltwin.basyx.deserialization.util.SubmodelElementValueDeserializationUtil.isTypeOfEntityValue;
import static org.eclipse.digitaltwin.basyx.deserialization.util.SubmodelElementValueDeserializationUtil.isTypeOfSubmodelElementCollectionValue;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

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
		List<SubmodelElementValue> values = new ArrayList<>();
		Map<SubmodelElementValue, SubmodelElementCollectionValue> originalFields = new IdentityHashMap<>();
		SubmodelElementValueDeserializationFactory factory = new SubmodelElementValueDeserializationFactory();

		// A partial collection can have the same field names as a Range, File or relationship.
		// Keep the typed value for SDK callers and the original fields for collection targets.
		for (JsonNode element : node) {
			if (element.has("statements") && isTypeOfEntityValue(element)) {
				if (!hasEntityStatements(element.get("statements"))) {
					values.add(new SubmodelElementCollectionValueDeserializationFactory(ctxt, element).create());
					continue;
				}
				element = withStatementsLast(element);
			}
			SubmodelElementValue item;
			try {
				item = factory.create(ctxt, element);
			} catch (JacksonException e) {
				if (!isTypeOfSubmodelElementCollectionValue(element))
					throw e;
				item = new SubmodelElementCollectionValueDeserializationFactory(ctxt, element).create();
			}
			if (!(item instanceof SubmodelElementCollectionValue) && isTypeOfSubmodelElementCollectionValue(element))
				originalFields.put(item, new SubmodelElementCollectionValueDeserializationFactory(ctxt, element).create(item));
			values.add(item);
		}

		return new SubmodelElementListValue(values, originalFields);
	}

	// Validate the metadata before reading any nested statements. Otherwise a rejected
	// Entity type makes the collection fallback decode the whole subtree a second time.
	private JsonNode withStatementsLast(JsonNode element) {
		var ordered = ctxt.getNodeFactory().objectNode();
		for (var field : element.properties())
			if (!field.getKey().equals("statements"))
				ordered.set(field.getKey(), field.getValue());
		ordered.set("statements", element.get("statements"));
		return ordered;
	}

	private static boolean hasEntityStatements(JsonNode statements) {
		if (!statements.isArray())
			return false;
		for (JsonNode statement : statements)
			if (!statement.isObject() || statement.size() != 1)
				return false;
		return true;
	}
}
