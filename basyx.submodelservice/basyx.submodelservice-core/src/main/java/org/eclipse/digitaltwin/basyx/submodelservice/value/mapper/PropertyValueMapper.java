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

import java.util.EnumSet;
import java.util.Set;

import org.eclipse.digitaltwin.aas4j.v3.model.DataTypeDefXsd;
import org.eclipse.digitaltwin.aas4j.v3.model.Property;
import org.eclipse.digitaltwin.basyx.submodelservice.value.PropertyValue;

import tools.jackson.databind.node.JsonNodeType;

/**
 * Maps {@link Property} value to {@link PropertyValue} 
 * 
 * @author danish
 *
 */
public class PropertyValueMapper implements ValueMapper<PropertyValue> {
	// IDTA-01001, ValueOnly "Data type to value mapping": these types are JSON numbers
	private static final Set<DataTypeDefXsd> NUMBER_TYPES = EnumSet.of(DataTypeDefXsd.DECIMAL, DataTypeDefXsd.INTEGER, DataTypeDefXsd.DOUBLE, DataTypeDefXsd.FLOAT, DataTypeDefXsd.BYTE, DataTypeDefXsd.SHORT, DataTypeDefXsd.INT, DataTypeDefXsd.LONG,
			DataTypeDefXsd.UNSIGNED_BYTE, DataTypeDefXsd.UNSIGNED_SHORT, DataTypeDefXsd.UNSIGNED_INT, DataTypeDefXsd.UNSIGNED_LONG, DataTypeDefXsd.POSITIVE_INTEGER, DataTypeDefXsd.NON_NEGATIVE_INTEGER, DataTypeDefXsd.NEGATIVE_INTEGER,
			DataTypeDefXsd.NON_POSITIVE_INTEGER);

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
		JsonNodeType expected = getJsonType(property.getValueType());

		// Only a value read from ValueOnly JSON carries a JSON type
		if (propertyValue.getJsonType() != null && propertyValue.getJsonType() != expected)
			throw new IllegalArgumentException(String.format("The ValueOnly value of Property '%s' with valueType '%s' must be a JSON %s", property.getIdShort(), property.getValueType(), expected.name().toLowerCase()));

		property.setValue(propertyValue.getValue());
	}

	private static JsonNodeType getJsonType(DataTypeDefXsd valueType) {
		if (NUMBER_TYPES.contains(valueType))
			return JsonNodeType.NUMBER;

		if (valueType == DataTypeDefXsd.BOOLEAN)
			return JsonNodeType.BOOLEAN;

		return JsonNodeType.STRING;
	}
}
