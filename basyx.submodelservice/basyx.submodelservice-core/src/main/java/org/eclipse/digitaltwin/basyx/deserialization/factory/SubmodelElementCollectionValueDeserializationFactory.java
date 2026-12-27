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

import org.eclipse.digitaltwin.aas4j.v3.dataformat.json.JsonMapperFactory;
import org.eclipse.digitaltwin.aas4j.v3.dataformat.json.SimpleAbstractTypeResolverFactory;
import org.eclipse.digitaltwin.aas4j.v3.model.LangStringTextType;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultLangStringTextType;
import org.eclipse.digitaltwin.basyx.deserialization.SubmodelElementValueJsonDeserializer;
import org.eclipse.digitaltwin.basyx.serialization.SpecificAssetIdValueSerializer;
import org.eclipse.digitaltwin.basyx.submodelservice.value.AnnotatedRelationshipElementValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.EntityValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.FileBlobValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.MultiLanguagePropertyValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.PropertyValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.RangeValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.ReferenceElementValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.SpecificAssetIdValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.SubmodelElementCollectionValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.SubmodelElementListValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.SubmodelElementValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.ValueOnly;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.module.SimpleModule;

/**
 * Factory class to create deserialized {@link SubmodelElementCollectionValue} based on
 * the content
 * 
 * @author danish
 *
 */
public class SubmodelElementCollectionValueDeserializationFactory {
	
	private static final JsonMapper METADATA = new JsonMapperFactory().create(new SimpleAbstractTypeResolverFactory().create()).rebuild()
			.addModule(new SimpleModule().addSerializer(SpecificAssetIdValue.class, new SpecificAssetIdValueSerializer())
					.addDeserializer(SubmodelElementValue.class, new SubmodelElementValueJsonDeserializer()))
			.build();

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
		Map<String, SubmodelElementValue> fields = new HashMap<>();
		var factory = new SubmodelElementValueDeserializationFactory();
		for (var field : node.properties())
			fields.put(field.getKey(), factory.create(ctxt, field.getValue()));
		return new SubmodelElementCollectionValue(fields);
	}

	// Only the scalar DTOs can safely retain the original fields. Mutable keys, asset IDs
	// and child lists must come from the active item at the time of the PATCH.
	Supplier<SubmodelElementCollectionValue> collectionView(SubmodelElementValue typed) {
		if (typed instanceof RangeValue || typed instanceof FileBlobValue) {
			var fields = create();
			return () -> fields;
		}
		return () -> currentFields(typed);
	}

	static boolean preservesMetadata(SubmodelElementValue typed, JsonNode original) {
		return typed instanceof RangeValue || typed instanceof FileBlobValue || metadataOf(typed).equals(original);
	}

	// Exclude recursive children so checking the typed interpretation never walks the subtree.
	private static JsonNode metadataOf(SubmodelElementValue typed) {
		if (typed instanceof EntityValue entity)
			return METADATA.valueToTree(new EntityValue(List.of(), entity.getEntityType(), entity.getGlobalAssetId(), entity.getSpecificAssetIds()));
		if (typed instanceof AnnotatedRelationshipElementValue relationship)
			return METADATA.valueToTree(new AnnotatedRelationshipElementValue(relationship.getFirst(), relationship.getSecond(), List.of()));
		if (typed instanceof ReferenceElementValue reference)
			return METADATA.valueToTree(reference.getReferenceValue());
		return METADATA.valueToTree(typed);
	}

	private static SubmodelElementCollectionValue currentFields(SubmodelElementValue typed) {
		Map<String, SubmodelElementValue> fields = new HashMap<>();
		for (var field : metadataOf(typed).properties())
			fields.put(field.getKey(), METADATA.treeToValue(field.getValue(), SubmodelElementValue.class));
		if (typed instanceof EntityValue entity)
			fields.put("statements", namedValues(entity.getStatements()));
		if (typed instanceof AnnotatedRelationshipElementValue relationship)
			fields.put("annotation", namedValues(relationship.getAnnotation()));
		return new SubmodelElementCollectionValue(fields);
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
