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

	// Bounds the digits a short exponent form like 1e999999999 expands to
	private static final int MAX_DIGITS = 1000;

	private Property property;
	
	public PropertyValueMapper(Property property) {
		this.property = property;
	}

	@Override
	public PropertyValue getValue() {
		return new PropertyValue(property.getValue(), getJsonType(property.getValueType()));
	}

	@Override
	public void setValue(PropertyValue propertyValue) {
		JsonType expected = getJsonType(property.getValueType());
		JsonType actual = propertyValue.getJsonType();

		// As in basyx-go-components: numbers and booleans may also be sent as their lexical form in a JSON string.
		// Only a value read from ValueOnly JSON carries a JSON type.
		if (actual == null || actual == JsonType.STRING) {
			property.setValue(propertyValue.getValue());
			return;
		}

		if (actual != expected)
			throw new IllegalArgumentException(String.format("The ValueOnly value of Property '%s' with valueType '%s' must be a JSON %s", property.getIdShort(), property.getValueType(), expected == JsonType.STRING ? "string" : expected.name().toLowerCase() + " or string"));

		property.setValue(actual == JsonType.NUMBER ? toLexicalNumber(propertyValue.getValue()) : propertyValue.getValue());
	}

	/**
	 * Converts a JSON number to the lexical form of the Property's valueType
	 */
	private String toLexicalNumber(String jsonNumber) {
		DataTypeDefXsd valueType = property.getValueType();

		// The JSON number syntax is a valid xs:double and xs:float lexical form
		if (valueType == DataTypeDefXsd.DOUBLE || valueType == DataTypeDefXsd.FLOAT)
			return jsonNumber;

		BigDecimal number = new BigDecimal(jsonNumber);

		if (number.precision() - number.scale() > MAX_DIGITS || number.scale() > MAX_DIGITS)
			throw new IllegalArgumentException(String.format("The ValueOnly value of Property '%s' has more than %d digits", property.getIdShort(), MAX_DIGITS));

		if (valueType == DataTypeDefXsd.DECIMAL)
			return number.toPlainString();

		try {
			return number.toBigIntegerExact().toString();
		} catch (ArithmeticException e) {
			throw new IllegalArgumentException(String.format("The ValueOnly value of Property '%s' with valueType '%s' must be an integer", property.getIdShort(), valueType));
		}
	}

	private static JsonType getJsonType(DataTypeDefXsd valueType) {
		if (NUMBER_TYPES.contains(valueType))
			return JsonType.NUMBER;

		if (valueType == DataTypeDefXsd.BOOLEAN)
			return JsonType.BOOLEAN;

		return JsonType.STRING;
	}
}
