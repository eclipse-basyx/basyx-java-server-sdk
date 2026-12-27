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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import org.eclipse.digitaltwin.aas4j.v3.model.LangStringTextType;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultLangStringTextType;

import org.eclipse.digitaltwin.basyx.submodelservice.value.AnnotatedRelationshipElementValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.EntityValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.MultiLanguagePropertyValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.PropertyValue;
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
		return new SubmodelElementCollectionValue(readFieldsExcept(null));
	}

	// Keep immutable metadata only. Read the editable children from the typed item when
	// a collection is selected, so client edits and local PATCH see the same values.
	Supplier<SubmodelElementCollectionValue> collectionView(SubmodelElementValue typed) {
		if (typed instanceof EntityValue entity)
			return withChildren(readFieldsExcept("statements"), "statements", entity.getStatements());
		if (typed instanceof AnnotatedRelationshipElementValue relationship)
			return withChildren(readFieldsExcept("annotation"), "annotation", relationship.getAnnotation());
		SubmodelElementCollectionValue fields = create();
		return () -> fields;
	}

	private Map<String, SubmodelElementValue> readFieldsExcept(String excluded) {
		Map<String, SubmodelElementValue> fields = new HashMap<>();
		var factory = new SubmodelElementValueDeserializationFactory();
		for (var field : node.properties())
			if (!field.getKey().equals(excluded))
				fields.put(field.getKey(), factory.create(ctxt, field.getValue()));
		return fields;
	}

	private static Supplier<SubmodelElementCollectionValue> withChildren(Map<String, SubmodelElementValue> fields, String name, List<ValueOnly> children) {
		return () -> {
			var current = new HashMap<>(fields);
			current.put(name, namedValues(children));
			return new SubmodelElementCollectionValue(current);
		};
	}

	private static SubmodelElementValue namedValues(List<ValueOnly> children) {
		if (children.stream().allMatch(child -> child.getSubmodelElementValue() instanceof PropertyValue property && property.getJsonType() == PropertyValue.JsonType.STRING)) {
			var languages = new ArrayList<LangStringTextType>();
			for (ValueOnly child : children)
				languages.add(new DefaultLangStringTextType.Builder().language(child.getIdShort()).text(((PropertyValue) child.getSubmodelElementValue()).getValue()).build());
			return new MultiLanguagePropertyValue(languages);
		}
		List<SubmodelElementValue> values = new ArrayList<>();
		for (ValueOnly child : children)
			values.add(new SubmodelElementCollectionValue(new HashMap<>(Map.of(child.getIdShort(), child.getSubmodelElementValue()))));
		return new SubmodelElementListValue(values);
	}
}
