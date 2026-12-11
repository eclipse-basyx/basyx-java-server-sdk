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


package org.eclipse.digitaltwin.basyx.serialization;

import java.math.BigDecimal;
import java.util.regex.Pattern;

import org.eclipse.digitaltwin.basyx.submodelservice.value.PropertyValue;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.ValueSerializer;
import tools.jackson.databind.SerializationContext;

/**
 * Serializes a {@link PropertyValue} as described in DotAAS Part 2
 * 
 * @author danish
 *
 */
public class PropertyValueSerializer extends ValueSerializer<PropertyValue> {

	// Jackson's default StreamReadConstraints maxNumberLength: longer numbers cannot be read back by Jackson clients
	private static final int MAX_NUMBER_LENGTH = 1000;
	private static final Pattern JSON_NUMBER = Pattern.compile("-?(0|[1-9]\\d*)(\\.\\d+)?([eE][+-]?\\d+)?");

	@Override
	public void serialize(PropertyValue value, JsonGenerator gen, SerializationContext serializers) {
		String lexical = value.getValue();

		if (lexical != null && value.getJsonType() == PropertyValue.JsonType.NUMBER) {
			String number = toJsonNumber(lexical.trim());

			if (number != null) {
				gen.writeNumber(number);
				return;
			}
		}

		if (lexical != null && value.getJsonType() == PropertyValue.JsonType.BOOLEAN) {
			Boolean bool = parseBoolean(lexical);

			if (bool != null) {
				gen.writeBoolean(bool);
				return;
			}
		}

		// Strings, unknown types and stored values without a JSON form (e.g. INF, NaN)
		gen.writeString(lexical);
	}

	/**
	 * @return the value in JSON number syntax, or null if it has none
	 */
	private static String toJsonNumber(String lexical) {
		// Checked first: BigDecimal parsing is quadratic in the number of digits
		if (lexical.length() > MAX_NUMBER_LENGTH)
			return null;

		if (JSON_NUMBER.matcher(lexical).matches())
			return lexical;

		// XSD lexical forms that JSON does not allow, e.g. "+5", "007", ".5"
		try {
			return new BigDecimal(lexical).toString();
		} catch (NumberFormatException e) {
			return null;
		}
	}

	private static Boolean parseBoolean(String lexical) {
		return switch (lexical.trim()) {
		case "true", "1" -> Boolean.TRUE;
		case "false", "0" -> Boolean.FALSE;
		default -> null;
		};
	}

}
