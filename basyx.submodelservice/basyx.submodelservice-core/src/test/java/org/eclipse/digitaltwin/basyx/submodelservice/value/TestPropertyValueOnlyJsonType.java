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
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import java.time.Duration;
import java.util.List;

import org.eclipse.digitaltwin.aas4j.v3.model.DataTypeDefXsd;
import org.eclipse.digitaltwin.aas4j.v3.model.Property;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultProperty;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultSubmodelElementCollection;
import org.eclipse.digitaltwin.basyx.deserialization.SubmodelElementValueJsonDeserializer;
import org.eclipse.digitaltwin.basyx.serialization.PropertyValueSerializer;
import org.eclipse.digitaltwin.basyx.submodelservice.value.mapper.PropertyValueMapper;
import org.eclipse.digitaltwin.basyx.submodelservice.value.mapper.SubmodelElementCollectionValueMapper;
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
	public void setValueFromLexicalFormInJsonString() {
		// As in basyx-go-components, numeric and boolean types also accept their lexical form as a JSON string
		assertEquals("18", deserializeAndSet(DataTypeDefXsd.INT, "\"18\""));
		assertEquals("true", deserializeAndSet(DataTypeDefXsd.BOOLEAN, "\"true\""));
	}

	@Test
	public void setValueFromMismatchingJsonTypeIsRejected() {
		assertThrows(IllegalArgumentException.class, () -> deserializeAndSet(DataTypeDefXsd.STRING, "18"));
		assertThrows(IllegalArgumentException.class, () -> deserializeAndSet(DataTypeDefXsd.DATE, "true"));
		assertThrows(IllegalArgumentException.class, () -> deserializeAndSet(DataTypeDefXsd.DOUBLE, "false"));
		assertThrows(IllegalArgumentException.class, () -> deserializeAndSet(DataTypeDefXsd.BOOLEAN, "1"));
	}

	@Test
	public void setValueWithoutJsonTypeIsNotChecked() {
		Property property = createProperty(DataTypeDefXsd.INT, "1");
		new PropertyValueMapper(property).setValue(new PropertyValue("18"));

		assertEquals("18", property.getValue());
	}

	@Test
	public void setValueKeepsAllDigits() {
		// IDTA-01001 sample values for xs:decimal and xs:unsignedLong
		assertEquals("126789672374892739424.543233", deserializeAndSet(DataTypeDefXsd.DECIMAL, "126789672374892739424.543233"));
		assertEquals("18446744073709551615", deserializeAndSet(DataTypeDefXsd.UNSIGNED_LONG, "18446744073709551615"));
	}

	@Test
	public void roundTripKeepsValue() {
		assertRoundTrip(DataTypeDefXsd.DECIMAL, "126789672374892739424.543233");
		assertRoundTrip(DataTypeDefXsd.UNSIGNED_LONG, "18446744073709551615");
		assertRoundTrip(DataTypeDefXsd.DOUBLE, "-0.0");
	}

	@Test
	public void setValueNormalizesNumbersToValueTypeLexicalForm() {
		assertEquals("100", deserializeAndSet(DataTypeDefXsd.INT, "1e2"));
		assertEquals("5", deserializeAndSet(DataTypeDefXsd.INT, "5.0"));
		assertEquals("1000", deserializeAndSet(DataTypeDefXsd.DECIMAL, "1E3"));
		assertEquals("-0.0", deserializeAndSet(DataTypeDefXsd.DOUBLE, "-0.0"));
	}

	@Test
	public void setValueRejectsNonIntegerForIntegerValueType() {
		assertThrows(IllegalArgumentException.class, () -> deserializeAndSet(DataTypeDefXsd.INT, "1.5"));
	}

	@Test
	public void setValueRejectsNumberThatExpandsToTooManyDigits() {
		assertThrows(IllegalArgumentException.class, () -> deserializeAndSet(DataTypeDefXsd.INTEGER, "1e999999999"));
		assertThrows(IllegalArgumentException.class, () -> deserializeAndSet(DataTypeDefXsd.DECIMAL, "1e-999999999"));
	}

	@Test
	public void storedXsdLexicalFormsAreWrittenAsJsonNumbers() {
		assertEquals("5", serialize(DataTypeDefXsd.INT, "+5"));
		assertEquals("7", serialize(DataTypeDefXsd.INT, "007"));
		assertEquals("-0.0", serialize(DataTypeDefXsd.DOUBLE, "-0.0"));
	}

	@Test
	public void storedValueTooLongForJsonNumberIsWrittenAsStringQuickly() {
		String digits = "9".repeat(1_000_000);

		String json = assertTimeoutPreemptively(Duration.ofSeconds(2), () -> serialize(DataTypeDefXsd.INT, digits));

		assertEquals("\"" + digits + "\"", json);
	}

	@Test
	public void jsonTypeIsNotSerializedByPlainMapper() {
		assertEquals("{\"value\":\"5\"}", JsonMapper.builder().build().writeValueAsString(new PropertyValue("5", PropertyValue.JsonType.NUMBER)));
	}

	@Test
	public void nestedValueKeepsAllDigits() {
		SubmodelElementCollectionValue value = (SubmodelElementCollectionValue) mapper.readValue("{\"prop\":126789672374892739424.543233}", SubmodelElementValue.class);

		Property property = createProperty(DataTypeDefXsd.DECIMAL, null);
		new SubmodelElementCollectionValueMapper(new DefaultSubmodelElementCollection.Builder().idShort("c").value(List.of(property)).build()).setValue(value);

		assertEquals("126789672374892739424.543233", property.getValue());
	}

	private void assertRoundTrip(DataTypeDefXsd valueType, String value) {
		Property property = createProperty(valueType, null);
		new PropertyValueMapper(property).setValue((PropertyValue) mapper.readValue(serialize(valueType, value), SubmodelElementValue.class));

		assertEquals(serialize(valueType, value), serialize(valueType, property.getValue()));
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
