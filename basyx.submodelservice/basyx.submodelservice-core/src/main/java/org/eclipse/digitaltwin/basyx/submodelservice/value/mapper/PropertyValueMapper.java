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
package org.eclipse.digitaltwin.basyx.submodelservice.value.mapper;

import java.math.BigDecimal;
import java.util.EnumSet;
import java.util.Set;
import java.util.regex.Pattern;

import org.eclipse.digitaltwin.aas4j.v3.dataformat.json.JsonSerializer;
import org.eclipse.digitaltwin.aas4j.v3.model.DataTypeDefXsd;
import org.eclipse.digitaltwin.aas4j.v3.model.Property;
import org.eclipse.digitaltwin.basyx.submodelservice.value.PropertyValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.PropertyValue.JsonType;

/**
 * Maps {@link Property} value to {@link PropertyValue} 
 * 
 * @author danish
 *
 */
public class PropertyValueMapper implements ValueMapper<PropertyValue> {
	private static final Set<DataTypeDefXsd> INTEGER_TYPES = EnumSet.of(DataTypeDefXsd.INTEGER, DataTypeDefXsd.BYTE, DataTypeDefXsd.SHORT, DataTypeDefXsd.INT, DataTypeDefXsd.LONG, DataTypeDefXsd.UNSIGNED_BYTE, DataTypeDefXsd.UNSIGNED_SHORT,
			DataTypeDefXsd.UNSIGNED_INT, DataTypeDefXsd.UNSIGNED_LONG, DataTypeDefXsd.POSITIVE_INTEGER, DataTypeDefXsd.NON_NEGATIVE_INTEGER, DataTypeDefXsd.NEGATIVE_INTEGER, DataTypeDefXsd.NON_POSITIVE_INTEGER);

	// IDTA-01001, ValueOnly "Data type to value mapping": these types are JSON numbers
	private static final Set<DataTypeDefXsd> NUMBER_TYPES = EnumSet.of(DataTypeDefXsd.DECIMAL, DataTypeDefXsd.DOUBLE, DataTypeDefXsd.FLOAT);
	static {
		NUMBER_TYPES.addAll(INTEGER_TYPES);
	}

	/**
	 * Longest number written as a JSON number. It is Jackson's default
	 * StreamReadConstraints maxNumberLength, so Jackson clients can read it back.
	 */
	public static final int MAX_NUMBER_LENGTH = 1000;

	// ASCII digits only; Java number parsers also accept other Unicode digits
	private static final Pattern XSD_INTEGER = Pattern.compile("[+-]?[0-9]+");
	private static final Pattern XSD_DECIMAL = Pattern.compile("[+-]?([0-9]+(\\.[0-9]*)?|\\.[0-9]+)");
	private static final Pattern XSD_DOUBLE = Pattern.compile("[+-]?([0-9]+(\\.[0-9]*)?|\\.[0-9]+)([eE][+-]?[0-9]+)?");
	private static final Pattern JSON_NUMBER = Pattern.compile("-?(0|[1-9]\\d*)(\\.\\d+)?([eE][+-]?\\d+)?");

	private static final JsonSerializer SERIALIZER = new JsonSerializer();

	private Property property;
	
	public PropertyValueMapper(Property property) {
		this.property = property;
	}

	@Override
	public PropertyValue getValue() {
		String value = property.getValue();
		JsonType jsonType = getJsonType(property.getValueType());

		// As in basyx-go-components: a stored value that the JSON type cannot represent, e.g. INF or "1.5" for xs:int, stays a string
		if (jsonType == JsonType.NUMBER && !hasJsonNumberForm(value, property.getValueType()))
			jsonType = JsonType.STRING;

		if (jsonType == JsonType.BOOLEAN && !hasJsonBooleanForm(value))
			jsonType = JsonType.STRING;

		return new PropertyValue(value, jsonType);
	}

	@Override
	public void setValue(PropertyValue propertyValue) {
		JsonType expected = getJsonType(property.getValueType());
		JsonType actual = propertyValue.getJsonType();

		// As in basyx-go-components: numbers and booleans may also be sent as their lexical form in a JSON string
		if (actual == JsonType.STRING) {
			property.setValue(propertyValue.getValue());
			return;
		}

		if (actual != expected)
			throw new IllegalArgumentException(String.format("The ValueOnly value of Property '%s' with valueType '%s' must be a JSON %s", property.getIdShort(), toXsdName(property.getValueType()), expected == JsonType.STRING ? "string" : expected.name().toLowerCase() + " or string"));

		property.setValue(actual == JsonType.NUMBER ? toLexicalNumber(propertyValue.getValue(), property.getValueType(), property.getIdShort()) : propertyValue.getValue());
	}

	/**
	 * Converts a JSON number to the lexical form of the Property's valueType
	 */
	private static String toLexicalNumber(String jsonNumber, DataTypeDefXsd valueType, String idShort) {
		// The JSON number syntax is a valid xs:double and xs:float lexical form
		if (valueType == DataTypeDefXsd.DOUBLE || valueType == DataTypeDefXsd.FLOAT) {
			// BigDecimal is how the value is read back; it rejects exponents outside the int range, e.g. 1e-99999999999
			if (!isFinite(jsonNumber, valueType) || !isBigDecimal(jsonNumber))
				throw new IllegalArgumentException(String.format("The ValueOnly value of Property '%s' is out of range for valueType '%s'", idShort, toXsdName(valueType)));

			return jsonNumber;
		}

		BigDecimal number = new BigDecimal(jsonNumber);

		// Checked before toPlainString(), which would expand 1e999999999 to a billion digits
		if (number.precision() - number.scale() > MAX_NUMBER_LENGTH || number.scale() > MAX_NUMBER_LENGTH)
			throw tooLong(idShort);

		String lexical;
		if (valueType == DataTypeDefXsd.DECIMAL) {
			lexical = number.toPlainString();
		} else {
			try {
				lexical = number.toBigIntegerExact().toString();
			} catch (ArithmeticException e) {
				throw new IllegalArgumentException(String.format("The ValueOnly value of Property '%s' with valueType '%s' must be an integer", idShort, toXsdName(valueType)));
			}
		}

		// Longer values would be written back as a JSON string
		if (lexical.length() > MAX_NUMBER_LENGTH)
			throw tooLong(idShort);

		return lexical;
	}

	private static IllegalArgumentException tooLong(String idShort) {
		return new IllegalArgumentException(String.format("The ValueOnly value of Property '%s' is longer than %d characters", idShort, MAX_NUMBER_LENGTH));
	}

	/**
	 * Converts a numeric lexical value to JSON number syntax
	 * 
	 * @return the JSON number, or null if it has none or would be longer than
	 *         {@link #MAX_NUMBER_LENGTH}
	 */
	public static String toJsonNumber(String lexical) {
		// Checked first: BigDecimal parsing is quadratic in the number of digits
		if (lexical == null || lexical.length() > MAX_NUMBER_LENGTH)
			return null;

		if (JSON_NUMBER.matcher(lexical).matches())
			return lexical;

		// XSD lexical forms that JSON does not allow, e.g. "+5", "007", ".5"
		String number;
		try {
			number = new BigDecimal(lexical).toString();
		} catch (NumberFormatException e) {
			return null;
		}

		// BigDecimal has no negative zero, e.g. "-.0"
		if (lexical.startsWith("-") && !number.startsWith("-"))
			number = "-" + number;

		return number.length() > MAX_NUMBER_LENGTH ? null : number;
	}

	/**
	 * Whether a stored lexical value is written as a JSON number. Every such value
	 * is accepted again as a JSON number by {@link #setValue(PropertyValue)}.
	 */
	private static boolean hasJsonNumberForm(String lexical, DataTypeDefXsd valueType) {
		// Checked first: BigDecimal and double parsing are slow on very long input
		if (lexical == null || lexical.length() > MAX_NUMBER_LENGTH)
			return false;

		String trimmed = lexical.trim();
		Pattern lexicalForm = valueType == DataTypeDefXsd.DOUBLE || valueType == DataTypeDefXsd.FLOAT ? XSD_DOUBLE : valueType == DataTypeDefXsd.DECIMAL ? XSD_DECIMAL : XSD_INTEGER;
		String jsonNumber = lexicalForm.matcher(trimmed).matches() ? toJsonNumber(trimmed) : null;

		if (jsonNumber == null)
			return false;

		// The same check as when the written number is sent back
		try {
			toLexicalNumber(jsonNumber, valueType, null);
			return true;
		} catch (IllegalArgumentException e) {
			return false;
		}
	}

	private static boolean hasJsonBooleanForm(String lexical) {
		return lexical != null && Set.of("true", "false", "1", "0").contains(lexical.trim());
	}

	private static boolean isFinite(String number, DataTypeDefXsd valueType) {
		try {
			return valueType == DataTypeDefXsd.FLOAT ? Float.isFinite(Float.parseFloat(number)) : Double.isFinite(Double.parseDouble(number));
		} catch (NumberFormatException e) {
			return false;
		}
	}

	private static boolean isBigDecimal(String number) {
		try {
			new BigDecimal(number);
			return true;
		} catch (NumberFormatException e) {
			return false;
		}
	}

	/**
	 * @return the name of the valueType as serialized, e.g. xs:int
	 */
	private static String toXsdName(DataTypeDefXsd valueType) {
		return SERIALIZER.toNode(valueType).asString();
	}

	private static JsonType getJsonType(DataTypeDefXsd valueType) {
		if (NUMBER_TYPES.contains(valueType))
			return JsonType.NUMBER;

		if (valueType == DataTypeDefXsd.BOOLEAN)
			return JsonType.BOOLEAN;

		return JsonType.STRING;
	}
}
