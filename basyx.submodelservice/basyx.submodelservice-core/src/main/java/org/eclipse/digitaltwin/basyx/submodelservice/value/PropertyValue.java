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
package org.eclipse.digitaltwin.basyx.submodelservice.value;

import java.util.Objects;

import org.eclipse.digitaltwin.aas4j.v3.model.Property;

import com.fasterxml.jackson.annotation.JsonIgnore;

/**
 * Represents the submodel element {@link Property} value
 * 
 * @author danish
 *
 */
public class PropertyValue implements SubmodelElementValue {

	/**
	 * JSON type of a Property value in the ValueOnly serialization
	 * (IDTA-01001, data type to value mapping)
	 */
	public enum JsonType {
		STRING, NUMBER, BOOLEAN
	}

	private String value;
	private JsonType jsonType = JsonType.STRING;
	
	@SuppressWarnings("unused")
	private PropertyValue() {
		super();
	}

	/**
	 * Creates a value that is written as a JSON string. The server accepts
	 * numbers and booleans in this form too.
	 */
	public PropertyValue(String value) {
		this.value = value;
	}

	/**
	 * @param value    the lexical value
	 * @param jsonType the JSON type of the ValueOnly representation (IDTA-01001,
	 *                 data type to value mapping); null means STRING
	 */
	public PropertyValue(String value, JsonType jsonType) {
		this.value = value;
		this.jsonType = jsonType == null ? JsonType.STRING : jsonType;
	}

	public String getValue() {
		return value;
	}

	/**
	 * @return the JSON type of the ValueOnly representation
	 */
	@JsonIgnore
	public JsonType getJsonType() {
		return jsonType;
	}
	
	@Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (obj == null || getClass() != obj.getClass()) return false;
        PropertyValue that = (PropertyValue) obj;
        return Objects.equals(value, that.value);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(value);
    }
}
