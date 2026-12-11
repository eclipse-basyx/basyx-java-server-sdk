/*******************************************************************************
 * Copyright (C) 2026 the Eclipse BaSyx Authors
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

package org.eclipse.digitaltwin.basyx.submodelservice.value;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.eclipse.digitaltwin.aas4j.v3.model.DataTypeDefXsd;
import org.eclipse.digitaltwin.aas4j.v3.model.Property;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultProperty;
import org.eclipse.digitaltwin.basyx.deserialization.SubmodelElementValueJsonDeserializer;
import org.eclipse.digitaltwin.basyx.serialization.PropertyValueSerializer;
import org.eclipse.digitaltwin.basyx.submodelservice.value.mapper.PropertyValueMapper;
import org.junit.jupiter.api.Test;

import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.module.SimpleModule;

/**
 * Tests the ValueOnly JSON type of {@link PropertyValue} as defined by the data
 * type to value mapping of IDTA-01001 (ValueOnly serialization)
 */
public class TestPropertyValueOnlyJsonType {

	private final JsonMapper mapper = JsonMapper.builder()
			.addModule(new SimpleModule().addSerializer(PropertyValue.class, new PropertyValueSerializer())
					.addDeserializer(SubmodelElementValue.class, new SubmodelElementValueJsonDeserializer()))
			.build();

	@Test
	public void numericValueTypesAreJsonNumbers() {
		assertEquals("5000", serialize(DataTypeDefXsd.INT, "5000"));
		assertEquals("-1.5", serialize(DataTypeDefXsd.DOUBLE, "-1.5"));
		assertEquals("126789672374892739424.543233", serialize(DataTypeDefXsd.DECIMAL, "126789672374892739424.543233"));
		assertEquals("18446744073709551615", serialize(DataTypeDefXsd.UNSIGNED_LONG, "18446744073709551615"));
	}

	@Test
	public void booleanValueTypeIsJsonBoolean() {
		assertEquals("true", serialize(DataTypeDefXsd.BOOLEAN, "true"));
		assertEquals("false", serialize(DataTypeDefXsd.BOOLEAN, "0"));
	}

	@Test
	public void otherValueTypesAreJsonStrings() {
		assertEquals("\"5000\"", serialize(DataTypeDefXsd.STRING, "5000"));
		assertEquals("\"2000-01-01\"", serialize(DataTypeDefXsd.DATE, "2000-01-01"));
	}

	@Test
	public void storedValueWithoutJsonNumberFormIsWrittenAsString() {
		// IDTA-01001, ValueOnly Note 2: JSON number has no INF or NaN
		assertEquals("\"INF\"", serialize(DataTypeDefXsd.DOUBLE, "INF"));
		assertEquals("\"NaN\"", serialize(DataTypeDefXsd.FLOAT, "NaN"));
	}

	@Test
	public void setValueFromMatchingJsonType() {
		assertEquals("18", deserializeAndSet(DataTypeDefXsd.INT, "18"));
		assertEquals("0.5", deserializeAndSet(DataTypeDefXsd.DOUBLE, "0.5"));
		assertEquals("true", deserializeAndSet(DataTypeDefXsd.BOOLEAN, "true"));
		assertEquals("18", deserializeAndSet(DataTypeDefXsd.STRING, "\"18\""));
	}

	@Test
	public void setValueFromMismatchingJsonTypeIsRejected() {
		assertThrows(IllegalArgumentException.class, () -> deserializeAndSet(DataTypeDefXsd.INT, "\"18\""));
		assertThrows(IllegalArgumentException.class, () -> deserializeAndSet(DataTypeDefXsd.BOOLEAN, "\"true\""));
		assertThrows(IllegalArgumentException.class, () -> deserializeAndSet(DataTypeDefXsd.STRING, "18"));
		assertThrows(IllegalArgumentException.class, () -> deserializeAndSet(DataTypeDefXsd.DOUBLE, "false"));
	}

	@Test
	public void setValueWithoutJsonTypeIsNotChecked() {
		Property property = createProperty(DataTypeDefXsd.INT, "1");
		new PropertyValueMapper(property).setValue(new PropertyValue("18"));

		assertEquals("18", property.getValue());
	}

	private String serialize(DataTypeDefXsd valueType, String value) {
		return mapper.writeValueAsString(new PropertyValueMapper(createProperty(valueType, value)).getValue());
	}

	private String deserializeAndSet(DataTypeDefXsd valueType, String json) {
		Property property = createProperty(valueType, null);
		new PropertyValueMapper(property).setValue((PropertyValue) mapper.readValue(json, SubmodelElementValue.class));

		return property.getValue();
	}

	private static Property createProperty(DataTypeDefXsd valueType, String value) {
		return new DefaultProperty.Builder().idShort("prop").valueType(valueType).value(value).build();
	}
}
