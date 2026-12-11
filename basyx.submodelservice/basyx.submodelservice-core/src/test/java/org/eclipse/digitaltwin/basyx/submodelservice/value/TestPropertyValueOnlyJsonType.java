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

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import java.time.Duration;
import java.util.List;
import java.util.Map;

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
	public void storedValueInconsistentWithValueTypeIsWrittenAsString() {
		// As in basyx-go-components: only values the JSON type can represent are written as numbers or booleans
		assertEquals("\"1.5\"", serialize(DataTypeDefXsd.INT, "1.5"));
		assertEquals("\"1e3\"", serialize(DataTypeDefXsd.INT, "1e3"));
		assertEquals("\"1e5\"", serialize(DataTypeDefXsd.DECIMAL, "1e5"));
		assertEquals("\"1e99999999999\"", serialize(DataTypeDefXsd.DECIMAL, "1e99999999999"));
		assertEquals("\"1e99999999999\"", serialize(DataTypeDefXsd.DOUBLE, "1e99999999999"));
		assertEquals("\"1e39\"", serialize(DataTypeDefXsd.FLOAT, "1e39"));
		// Finite, but read back as BigDecimal, which allows only int exponents
		assertEquals("\"1e-99999999999\"", serialize(DataTypeDefXsd.DOUBLE, "1e-99999999999"));
		assertEquals("\"0e99999999999\"", serialize(DataTypeDefXsd.FLOAT, "0e99999999999"));
		assertEquals("\"\u0661\u0662\"", serialize(DataTypeDefXsd.INT, "\u0661\u0662"));
		assertEquals("\"yes\"", serialize(DataTypeDefXsd.BOOLEAN, "yes"));
	}

	@Test
	public void everyWrittenValueIsAcceptedBack() {
		Map<DataTypeDefXsd, List<String>> storedValues = Map.of(DataTypeDefXsd.INT, List.of("5", "+5", "007", "-0", "1.5", "1e3", "abc"), DataTypeDefXsd.INTEGER, List.of("-" + "9".repeat(999), "9".repeat(1001)),
				DataTypeDefXsd.DECIMAL, List.of("1.50", ".5", "5.", "-0.0", "1e5", "1e99999999999", "0." + "0".repeat(998) + "1", "-." + "0".repeat(997) + "1", "." + "1".repeat(999)),
				DataTypeDefXsd.DOUBLE, List.of("-0", "-0.", "-.0e5", "1.5e10", "+.5", "INF", "1e99999999999", "1e400", "1e-99999999999", "-1e-99999999999", "1e-2147483648", "." + "5".repeat(999)),
				DataTypeDefXsd.FLOAT, List.of("1e38", "1e39", "0e99999999999"), DataTypeDefXsd.BOOLEAN, List.of("1", "false", "yes"));

		storedValues.forEach((valueType, values) -> values.forEach(value -> {
			String json = serialize(valueType, value);
			assertDoesNotThrow(() -> deserializeAndSet(valueType, json), valueType + " " + value + " written as " + json);
		}));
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
	public void errorMessageNamesValueTypeAsSerialized() {
		assertEquals("The ValueOnly value of Property 'prop' with valueType 'xs:int' must be a JSON number or string", assertThrows(IllegalArgumentException.class, () -> deserializeAndSet(DataTypeDefXsd.INT, "true")).getMessage());
		assertEquals("The ValueOnly value of Property 'prop' with valueType 'xs:anyURI' must be a JSON string", assertThrows(IllegalArgumentException.class, () -> deserializeAndSet(DataTypeDefXsd.ANY_URI, "18")).getMessage());
		assertEquals("The ValueOnly value of Property 'prop' with valueType 'xs:unsignedLong' must be an integer", assertThrows(IllegalArgumentException.class, () -> deserializeAndSet(DataTypeDefXsd.UNSIGNED_LONG, "1.5")).getMessage());
		assertEquals("The ValueOnly value of Property 'prop' is out of range for valueType 'xs:double'", assertThrows(IllegalArgumentException.class, () -> deserializeAndSet(DataTypeDefXsd.DOUBLE, "1e400")).getMessage());
	}

	@Test
	public void setValueFromPlainPropertyValueIsNotChecked() {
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
		assertEquals("-0.0", deserializeAndSet(DataTypeDefXsd.DOUBLE, "-0"));
		assertEquals("0", deserializeAndSet(DataTypeDefXsd.INT, "-0"));
	}

	@Test
	public void setValueRejectsInfiniteDouble() {
		assertThrows(IllegalArgumentException.class, () -> deserializeAndSet(DataTypeDefXsd.DOUBLE, "1e999999999"));
		assertThrows(IllegalArgumentException.class, () -> deserializeAndSet(DataTypeDefXsd.FLOAT, "1e39"));
	}

	@Test
	public void setValueRejectsDoubleWithExponentOutsideIntRange() {
		Property property = createProperty(DataTypeDefXsd.DOUBLE, null);

		assertThrows(IllegalArgumentException.class, () -> new PropertyValueMapper(property).setValue(new PropertyValue("1e-99999999999", PropertyValue.JsonType.NUMBER)));
	}

	@Test
	public void setValueKeepsDoubleAsSent() {
		assertEquals("0.0000001", deserializeAndSet(DataTypeDefXsd.DOUBLE, "0.0000001"));
		assertEquals("1e2", deserializeAndSet(DataTypeDefXsd.DOUBLE, "1e2"));
		assertEquals("2.50E-3", deserializeAndSet(DataTypeDefXsd.FLOAT, "2.50E-3"));
	}

	@Test
	public void negativeZeroKeepsSign() {
		assertEquals("-0", serialize(DataTypeDefXsd.DOUBLE, "-0."));
		assertEquals("-0.0", serialize(DataTypeDefXsd.DOUBLE, "-.0"));
		assertEquals("-0", serialize(DataTypeDefXsd.DOUBLE, "-00"));
		assertEquals("-0E+4", serialize(DataTypeDefXsd.DOUBLE, "-.0e5"));

		for (String value : List.of("-0.", "-.0", "-00", "-00.0", "-.0e5"))
			assertEquals("-0.0", deserializeAndSet(DataTypeDefXsd.DOUBLE, serialize(DataTypeDefXsd.DOUBLE, value)), value);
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
	public void setValueRejectsNumberLongerThanWrittenNumbers() {
		// Accepted numbers must come back as JSON numbers, which are limited to 1000 characters
		assertEquals("1" + "0".repeat(999), deserializeAndSet(DataTypeDefXsd.INTEGER, "1e999"));
		assertThrows(IllegalArgumentException.class, () -> deserializeAndSet(DataTypeDefXsd.INTEGER, "-1e999"));
		assertThrows(IllegalArgumentException.class, () -> deserializeAndSet(DataTypeDefXsd.DECIMAL, "1e-999"));
	}

	@Test
	public void storedXsdLexicalFormsAreWrittenAsJsonNumbers() {
		assertEquals("5", serialize(DataTypeDefXsd.INT, "+5"));
		assertEquals("7", serialize(DataTypeDefXsd.INT, "007"));
		assertEquals("-0.0", serialize(DataTypeDefXsd.DOUBLE, "-0.0"));
	}

	@Test
	public void storedValueTooLongForJsonNumberIsWrittenAsStringQuickly() {
		// "+" and the decimal point fail the plain JSON number syntax and would reach BigDecimal and double parsing
		for (DataTypeDefXsd valueType : List.of(DataTypeDefXsd.INT, DataTypeDefXsd.DECIMAL, DataTypeDefXsd.DOUBLE)) {
			for (String value : List.of("9".repeat(1_000_000), "+" + "9".repeat(1_000_000), "9".repeat(500_000) + "." + "9".repeat(500_000))) {
				String json = assertTimeoutPreemptively(Duration.ofSeconds(2), () -> serialize(valueType, value));

				assertEquals("\"" + value + "\"", json);
			}
		}
	}

	@Test
	public void numberTypedValueFromJavaWithoutJsonNumberFormIsWrittenAsStringQuickly() {
		String value = "+" + "9".repeat(1_000_000);

		String json = assertTimeoutPreemptively(Duration.ofSeconds(2), () -> mapper.writeValueAsString(new PropertyValue(value, PropertyValue.JsonType.NUMBER)));

		assertEquals("\"" + value + "\"", json);
		assertEquals("\"abc\"", mapper.writeValueAsString(new PropertyValue("abc", PropertyValue.JsonType.NUMBER)));
	}

	@Test
	public void plainPropertyValueIsJsonString() {
		assertEquals(PropertyValue.JsonType.STRING, new PropertyValue("5").getJsonType());
		assertEquals(PropertyValue.JsonType.STRING, new PropertyValue("5", null).getJsonType());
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

	@Test
	public void nestedDoubleIsKeptAsSent() {
		SubmodelElementCollectionValue value = (SubmodelElementCollectionValue) mapper.readValue("{\"prop\":1e2}", SubmodelElementValue.class);

		Property property = createProperty(DataTypeDefXsd.DOUBLE, null);
		new SubmodelElementCollectionValueMapper(new DefaultSubmodelElementCollection.Builder().idShort("c").value(List.of(property)).build()).setValue(value);

		assertEquals("1e2", property.getValue());
	}

	@Test
	public void doubleInListIsKeptAsSent() {
		SubmodelElementListValue value = (SubmodelElementListValue) mapper.readValue("[1e2]", SubmodelElementValue.class);

		assertEquals("1e2", ((PropertyValue) value.getSubmodelElementValues().get(0)).getValue());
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
