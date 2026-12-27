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

import static org.eclipse.digitaltwin.basyx.deserialization.util.SubmodelElementValueDeserializationUtil.isTypeOfAnnotatedRelationshipElementValue;
import static org.eclipse.digitaltwin.basyx.deserialization.util.SubmodelElementValueDeserializationUtil.isTypeOfEntityValue;
import static org.eclipse.digitaltwin.basyx.deserialization.util.SubmodelElementValueDeserializationUtil.isTypeOfSubmodelElementCollectionValue;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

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
 * Factory class to create deserialized {@link SubmodelElementListValue} based on
 * the content
 * 
 * @author danish
 *
 */
public class SubmodelElementListValueDeserializationFactory {
	private static final Set<String> ENTITY_FIELDS = Set.of("entityType", "statements", "globalAssetId", "specificAssetIds");
	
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
		Map<SubmodelElementValue, Supplier<SubmodelElementCollectionValue>> originalFields = new IdentityHashMap<>();
		SubmodelElementValueDeserializationFactory factory = new SubmodelElementValueDeserializationFactory();

		// A partial collection can have the same field names as a Range, File or relationship.
		// Keep the typed value for SDK callers and the original fields for collection targets.
		for (JsonNode element : node) {
			if (!isTypeOfSubmodelElementCollectionValue(element)) {
				values.add(factory.create(ctxt, element));
				continue;
			}

			SubmodelElementValue typed = tryTypedItem(factory, element);
			var fields = new SubmodelElementCollectionValueDeserializationFactory(ctxt, element);
			if (typed == null) {
				values.add(fields.create());
			} else {
				originalFields.put(typed, fields.collectionView(typed));
				values.add(typed);
			}
		}

		return new SubmodelElementListValue(values, originalFields);
	}

	private SubmodelElementValue tryTypedItem(SubmodelElementValueDeserializationFactory factory, JsonNode element) {
		String children = null;
		if (isTypeOfEntityValue(element)) {
			if (!hasEntityFields(element))
				return null;
			children = "statements";
		} else if (isTypeOfAnnotatedRelationshipElementValue(element)) {
			children = "annotation";
		}

		// Only metadata can disambiguate the item. Never retry a failed child as its parent collection.
		JsonNode metadata = element;
		if (children != null) {
			if (!hasNamedValues(element.get(children)))
				return null;
			var copy = ctxt.getNodeFactory().objectNode();
			for (var field : element.properties())
				copy.set(field.getKey(), field.getValue());
			copy.putArray(children);
			metadata = copy;
		}

		SubmodelElementValue typed;
		try {
			typed = factory.createTypedObject(ctxt, metadata);
		} catch (JacksonException invalidMetadata) {
			return null;
		}

		if (typed == null || !SubmodelElementCollectionValueDeserializationFactory.preservesMetadata(typed, metadata))
			return null;

		if (typed instanceof EntityValue entity)
			readChildren(element.get("statements"), entity.getStatements());
		else if (typed instanceof AnnotatedRelationshipElementValue relationship)
			readChildren(element.get("annotation"), relationship.getAnnotation());
		return typed;
	}

	private void readChildren(JsonNode children, List<ValueOnly> values) {
		for (JsonNode child : children)
			values.add(ctxt.readTreeAsValue(child, ValueOnly.class));
	}

	private static boolean hasEntityFields(JsonNode element) {
		if (!ENTITY_FIELDS.containsAll(element.propertyNames()) || !element.get("entityType").isString())
			return false;
		if (element.has("globalAssetId") && !element.get("globalAssetId").isString())
			return false;
		JsonNode ids = element.get("specificAssetIds");
		if (ids == null)
			return true;
		if (!ids.isArray())
			return false;
		for (JsonNode id : ids) {
			if (!id.isObject() || id.size() != (id.has("externalSubjectId") ? 2 : 1))
				return false;
			var pair = id.properties().iterator().next();
			if (pair.getKey().equals("externalSubjectId") || !pair.getValue().isString())
				return false;
		}
		return true;
	}

	private static boolean hasNamedValues(JsonNode children) {
		if (!children.isArray())
			return false;
		for (JsonNode child : children)
			if (!child.isObject() || child.size() != 1)
				return false;
		return true;
	}
}
