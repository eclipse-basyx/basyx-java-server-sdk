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

package org.eclipse.digitaltwin.basyx.deserialization.util;

import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import org.eclipse.digitaltwin.basyx.submodelservice.value.AnnotatedRelationshipElementValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.BasicEventValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.EntityValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.FileBlobValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.RangeValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.ReferenceValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.RelationshipElementValue;

import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.DecimalNode;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;

/**
 * An utility class to check and validate the type for Deserialization
 * 
 * @author danish
 *
 */
public class SubmodelElementValueDeserializationUtil {

	private SubmodelElementValueDeserializationUtil() {
		throw new IllegalStateException("Utility class");
	}

	/**
	 * Reads a JSON tree like {@link DeserializationContext#readTree(JsonParser)},
	 * but keeps floating-point numbers exact (as {@link JsonNumberNode}, -0.0 as
	 * double) instead of rounding them to double, so that ValueOnly values keep
	 * the number as sent
	 */
	public static JsonNode readTreeWithExactNumbers(JsonParser p, DeserializationContext ctxt) {
		JsonNodeFactory nodeFactory = ctxt.getNodeFactory();
		JsonToken token = p.currentToken();

		if (token == JsonToken.START_OBJECT || token == JsonToken.PROPERTY_NAME) {
			ObjectNode objectNode = nodeFactory.objectNode();

			if (token == JsonToken.START_OBJECT)
				token = p.nextToken();

			for (; token == JsonToken.PROPERTY_NAME; token = p.nextToken()) {
				String name = p.currentName();
				p.nextToken();
				objectNode.set(name, readTreeWithExactNumbers(p, ctxt));
			}

			return objectNode;
		}

		if (token == JsonToken.START_ARRAY) {
			ArrayNode arrayNode = nodeFactory.arrayNode();

			while (p.nextToken() != JsonToken.END_ARRAY)
				arrayNode.add(readTreeWithExactNumbers(p, ctxt));

			return arrayNode;
		}

		// Keeps the sign of -0 for xs:double and xs:float, as -0.0 below
		if (token == JsonToken.VALUE_NUMBER_INT && p.getString().equals("-0"))
			return nodeFactory.numberNode(-0.0d);

		if (token == JsonToken.VALUE_NUMBER_FLOAT) {
			BigDecimal number = p.getDecimalValue();

			// BigDecimal has no negative zero
			if (number.signum() == 0 && p.getString().startsWith("-"))
				return nodeFactory.numberNode(-0.0d);

			// Keeps the number as sent, e.g. 1e2 not 1E+2
			return new JsonNumberNode(number, p.getString());
		}

		return ctxt.readTree(p);
	}

	/**
	 * A JSON number that keeps its text as sent
	 */
	public static class JsonNumberNode extends DecimalNode {
		private static final long serialVersionUID = 1L;

		private final String text;

		public JsonNumberNode(BigDecimal value, String text) {
			super(value);
			this.text = text;
		}

		public String getText() {
			return text;
		}
	}

	public static boolean isTypeOfPropertyValue(JsonNode node) {
		return node.isString() || node.isNumber() || node.isBoolean();
	}

	public static boolean isTypeOfBasicEventValue(JsonNode node) {
		return isTypeOf(BasicEventValue.class, node);
	}

	public static boolean isTypeOfFileBlobValue(JsonNode node) {
		return isTypeOf(FileBlobValue.class, node);
	}

	public static boolean isTypeOfRangeValue(JsonNode node) {
		return isTypeOf(RangeValue.class, node);
	}

	public static boolean isTypeOfMultiLanguagePropertyValue(JsonNode node) {
		return node.isArray() && hasStructureOfMultiLanguagePropertyValue(node);
	}

	public static boolean isTypeOfEntityValue(JsonNode node) {
		return isTypeOf(EntityValue.class, node);
	}

	public static boolean isTypeOfReferenceElementValue(JsonNode node) {
		return isTypeOf(ReferenceValue.class, node);
	}

	public static boolean isTypeOfRelationshipElementValue(JsonNode node) {
		return isTypeOf(RelationshipElementValue.class, node);
	}

	public static boolean isTypeOfAnnotatedRelationshipElementValue(JsonNode node) {
		return isTypeOf(AnnotatedRelationshipElementValue.class, node);
	}

	public static boolean isTypeOfSubmodelElementCollectionValue(JsonNode node) {
		return node.isObject() && hasStructureOfSubmodelElementCollectionValue(node);
	}
	
	public static boolean isTypeOfSubmodelElementListValue(JsonNode node) {
		return node.isArray() && hasStructureOfSubmodelElementListValue(node);
	}

	private static boolean isTypeOf(Class<?> clazz, JsonNode node) {
		Field[] superClassFields = clazz.getSuperclass().getDeclaredFields();
		Field[] fields = clazz.getDeclaredFields();

		if (superClassFields.length != 0)
			fields = merge(superClassFields, fields);

		int countOfOptionalAttributes = getOptionalAttributesCount(fields);
		int totalCountOfAttributes = fields.length;

		if (!isSizeOfAttributesValid(node.size(), countOfOptionalAttributes, totalCountOfAttributes))
			return false;

		for (Field field : fields) {
			if (!isOptionalAttribute(field) && !node.has(field.getName()))
				return false;
		}

		return true;
	}

	private static boolean isSizeOfAttributesValid(int nodeSize, int countOfOptionalAttributes,
			int totalCountOfAttributes) {
		if (countOfOptionalAttributes == 0)
			return nodeSize == totalCountOfAttributes;

		return nodeSize >= (totalCountOfAttributes - countOfOptionalAttributes);
	}

	private static int getOptionalAttributesCount(Field[] fields) {
		int count = 0;

		for (Field field : fields) {
			if (isOptionalAttribute(field))
				count++;
		}

		return count;
	}

	private static boolean isOptionalAttribute(Field field) {
		return Optional.class.isAssignableFrom(field.getType());
	}

	private static Field[] merge(Field[] fieldArray1, Field[] fieldArray2) {
		int lengthFieldArray1 = Array.getLength(fieldArray1);
		int lengthFieldArray2 = Array.getLength(fieldArray2);
		Field[] result = (Field[]) Array.newInstance(Field.class, lengthFieldArray1 + lengthFieldArray2);
		System.arraycopy(fieldArray1, 0, result, 0, lengthFieldArray1);
		System.arraycopy(fieldArray2, 0, result, lengthFieldArray1, lengthFieldArray2);

		return result;
	}

	private static boolean hasStructureOfMultiLanguagePropertyValue(JsonNode node) {
		for (JsonNode element : node) {
			if (!isValidLanguagePropertyValue(element))
				return false;
		}

		return true;
	}

	private static boolean hasStructureOfSubmodelElementCollectionValue(JsonNode node) {
		Iterator<Map.Entry<String, JsonNode>> fields = node.properties().iterator();
		while (fields.hasNext()) {
			Map.Entry<String, JsonNode> field = fields.next();
			if (!isInstanceOfSubmodelElementValue(field.getValue())) {
				return false;
			}
		}

		return true;
	}
	
	private static boolean hasStructureOfSubmodelElementListValue(JsonNode node) {
		for (JsonNode element : node) {
			if (!element.isNull() && !isInstanceOfSubmodelElementValue(element))
				return false;
		}

		return true;
	}

	private static boolean isValidValueOnly(JsonNode element) {
		String idShort = element.propertyNames().iterator().next();

		return isInstanceOfSubmodelElementValue(element.get(idShort));
	}

	private static boolean isInstanceOfSubmodelElementValue(JsonNode node) {
		return Stream.of(isTypeOfRangeValue(node), isTypeOfMultiLanguagePropertyValue(node),
				isTypeOfFileBlobValue(node), isTypeOfPropertyValue(node), isTypeOfEntityValue(node),
				isTypeOfReferenceElementValue(node), isTypeOfRelationshipElementValue(node),
				isTypeOfAnnotatedRelationshipElementValue(node), isTypeOfSubmodelElementCollectionValue(node), isTypeOfSubmodelElementListValue(node))
				.anyMatch(result -> result);
	}

	private static boolean isValidLanguagePropertyValue(JsonNode element) {
		return element.isObject() && ((ObjectNode) element).size() == 1 && isLanguageTextOfTypeText(element);
	}

	private static boolean isLanguageTextOfTypeText(JsonNode element) {
		String language = element.propertyNames().iterator().next();

		return element.get(language).isString();
	}

}
