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
import static org.eclipse.digitaltwin.basyx.deserialization.util.SubmodelElementValueDeserializationUtil.isTypeOfBasicEventValue;
import static org.eclipse.digitaltwin.basyx.deserialization.util.SubmodelElementValueDeserializationUtil.isTypeOfEntityValue;
import static org.eclipse.digitaltwin.basyx.deserialization.util.SubmodelElementValueDeserializationUtil.isTypeOfFileBlobValue;
import static org.eclipse.digitaltwin.basyx.deserialization.util.SubmodelElementValueDeserializationUtil.isTypeOfMultiLanguagePropertyValue;
import static org.eclipse.digitaltwin.basyx.deserialization.util.SubmodelElementValueDeserializationUtil.isTypeOfPropertyValue;
import static org.eclipse.digitaltwin.basyx.deserialization.util.SubmodelElementValueDeserializationUtil.isTypeOfRangeValue;
import static org.eclipse.digitaltwin.basyx.deserialization.util.SubmodelElementValueDeserializationUtil.isTypeOfReferenceElementValue;
import static org.eclipse.digitaltwin.basyx.deserialization.util.SubmodelElementValueDeserializationUtil.isTypeOfRelationshipElementValue;
import static org.eclipse.digitaltwin.basyx.deserialization.util.SubmodelElementValueDeserializationUtil.isTypeOfSubmodelElementCollectionValue;
import static org.eclipse.digitaltwin.basyx.deserialization.util.SubmodelElementValueDeserializationUtil.isTypeOfSubmodelElementListValue;

import org.eclipse.digitaltwin.basyx.deserialization.exception.SubmodelElementValueDeserializationException;
import org.eclipse.digitaltwin.basyx.deserialization.util.SubmodelElementValueDeserializationUtil.JsonNumberNode;
import org.eclipse.digitaltwin.basyx.submodelservice.value.AnnotatedRelationshipElementValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.BasicEventValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.EntityValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.FileBlobValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.PropertyValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.RangeValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.ReferenceElementValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.ReferenceValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.RelationshipElementValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.SubmodelElementValue;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.DeserializationContext;

/**
 * Factory class to create deserialized {@link SubmodelElementValue} based on
 * the content
 * 
 * @author danish
 *
 */
public class SubmodelElementValueDeserializationFactory {

	/**
	 * Deserializes the corresponding {@link SubmodelElementValue} based on the
	 * JSON content
	 * 
	 * @return SubmodelELementValue
	 * 
	 * @throws JacksonException 
	 * @throws SubmodelElementValueDeserializationException
	 */
	public SubmodelElementValue create(DeserializationContext ctxt, JsonNode node) throws JacksonException {
		if (isTypeOfPropertyValue(node))
			return createPropertyValue(node);
		if (isTypeOfMultiLanguagePropertyValue(node))
			return new MultiLanguagePropertyValueDeserializationFactory(node).create();
		if (isTypeOfSubmodelElementListValue(node))
			return new SubmodelElementListValueDeserializationFactory(ctxt, node).create();

		if (node.isObject()) {
			SubmodelElementValue typed = createTypedObject(ctxt, node);
			if (typed != null)
				return typed;
			if (isTypeOfSubmodelElementCollectionValue(node))
				return new SubmodelElementCollectionValueDeserializationFactory(ctxt, node).create();
		}
		throw new SubmodelElementValueDeserializationException();
	}

	// A collection can share field names with a typed object. Leave collection traversal to the caller.
	SubmodelElementValue createTypedObject(DeserializationContext ctxt, JsonNode node) {
		if (isTypeOfRangeValue(node))
			return ctxt.readTreeAsValue(node, RangeValue.class);
		if (isTypeOfFileBlobValue(node))
			return ctxt.readTreeAsValue(node, FileBlobValue.class);
		if (isTypeOfEntityValue(node))
			return ctxt.readTreeAsValue(node, EntityValue.class);
		if (isTypeOfReferenceElementValue(node))
			return new ReferenceElementValue(ctxt.readTreeAsValue(node, ReferenceValue.class));
		if (isTypeOfRelationshipElementValue(node))
			return ctxt.readTreeAsValue(node, RelationshipElementValue.class);
		if (isTypeOfAnnotatedRelationshipElementValue(node))
			return ctxt.readTreeAsValue(node, AnnotatedRelationshipElementValue.class);
		if (isTypeOfBasicEventValue(node))
			return ctxt.readTreeAsValue(node, BasicEventValue.class);
		return null;
	}

	private static PropertyValue createPropertyValue(JsonNode node) {
		if (node instanceof JsonNumberNode jsonNumber)
			return new PropertyValue(jsonNumber.getText(), PropertyValue.JsonType.NUMBER);

		if (node.isNumber())
			// toString, not toPlainString: 1e999999999 would expand to a billion digits
			return new PropertyValue(node.isDouble() ? node.asString() : node.decimalValue().toString(), PropertyValue.JsonType.NUMBER);

		if (node.isBoolean())
			return new PropertyValue(node.asString(), PropertyValue.JsonType.BOOLEAN);

		return new PropertyValue(node.asString(), PropertyValue.JsonType.STRING);
	}
}
