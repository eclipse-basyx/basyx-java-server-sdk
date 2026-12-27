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

package org.eclipse.digitaltwin.basyx.submodelservice.http;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.UnsupportedEncodingException;
import java.util.List;

import org.apache.hc.client5.http.ClientProtocolException;
import org.apache.hc.client5.http.classic.methods.HttpPut;
import org.apache.hc.client5.http.entity.mime.FileBody;
import org.apache.hc.client5.http.entity.mime.MultipartEntityBuilder;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.CloseableHttpResponse;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.core5.http.ContentType;
import org.apache.hc.core5.http.HttpEntity;
import org.apache.hc.core5.http.ParseException;
import org.apache.hc.core5.http.io.entity.EntityUtils;
import org.apache.hc.core5.http.message.BasicHeader;
import org.eclipse.digitaltwin.aas4j.v3.model.Submodel;
import org.eclipse.digitaltwin.basyx.http.pagination.Base64UrlEncodedCursor;
import org.eclipse.digitaltwin.basyx.http.serialization.BaSyxHttpTestUtils;
import org.eclipse.digitaltwin.basyx.submodelservice.DummySubmodelFactory;
import org.eclipse.digitaltwin.basyx.submodelservice.SubmodelServiceHelper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.util.ResourceUtils;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.DatabindException;

/**
 * Base testsuite for all Submodel Service HTTP tests related to Submodel
 * Elements
 * 
 * @author schnicke, fried
 *
 */
public abstract class SubmodelServiceSubmodelElementsTestSuiteHTTP {

	protected abstract String getURL();

	private final String CURSOR = "SimpleCollection";
	private final String ENCODED_CURSOR = Base64UrlEncodedCursor.encodeCursor(CURSOR);

	public static Submodel createSubmodel() {
		return DummySubmodelFactory.createSubmodelWithAllSubmodelElements();
	}

	@Test
	public void getSubmodelElements() throws FileNotFoundException, IOException, ParseException {
		String requestedSubmodelElements = requestSubmodelElementsJSON();

		String submodelElementJSON = getJSONValueAsString("SubmodelElements.json");
		BaSyxHttpTestUtils.assertSameJSONContent(submodelElementJSON, getJSONWithoutCursorInfo(requestedSubmodelElements));
	}

	@Test
	public void getPaginatedSubmodelElements() throws FileNotFoundException, IOException, ParseException {
		String actualPaginatedSubmodelElements = requestPaginatedSubmodelElementsJSON();

		String expectedPaginatedSubmodelElementJSON = getJSONValueAsString("SubmodelElementsPaginated.json");
		BaSyxHttpTestUtils.assertSameJSONContent(expectedPaginatedSubmodelElementJSON, getJSONWithoutCursorInfo(actualPaginatedSubmodelElements));
	}

	@Test
	public void getSubmodelElement() throws FileNotFoundException, IOException, ParseException {
		String expectedElement = getJSONValueAsString("SubmodelElement.json");
		CloseableHttpResponse response = requestSubmodelElement(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_PROPERTY_ID_SHORT);

		assertEquals(HttpStatus.OK.value(), response.getCode());
		BaSyxHttpTestUtils.assertSameJSONContent(expectedElement, BaSyxHttpTestUtils.getResponseAsString(response));
	}

	@Test
	public void getPropertyValue() throws IOException, ParseException {
		// IDTA-01001, ValueOnly data type to value mapping: xs:integer is a JSON number
		String expectedValue = "5000";

		CloseableHttpResponse response = requestSubmodelElementValue(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_PROPERTY_ID_SHORT);

		assertEquals(HttpStatus.OK.value(), response.getCode());

		BaSyxHttpTestUtils.assertSameJSONContent(expectedValue, BaSyxHttpTestUtils.getResponseAsString(response));
	}

	@Test
	public void getNonExistingSubmodelElementValue() throws IOException {
		CloseableHttpResponse response = requestSubmodelElementValue("nonExisting");

		assertEquals(HttpStatus.NOT_FOUND.value(), response.getCode());
	}

	@Test
	public void setPropertyValue() throws IOException, ParseException {
		// IDTA-01001, ValueOnly data type to value mapping: xs:integer is a JSON number
		String expectedValue = "2567";

		CloseableHttpResponse writeResponse = writeSubmodelElementValue(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_PROPERTY_ID_SHORT, expectedValue);
		assertEquals(HttpStatus.NO_CONTENT.value(), writeResponse.getCode());

		CloseableHttpResponse response = requestSubmodelElementValue(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_PROPERTY_ID_SHORT);

		BaSyxHttpTestUtils.assertSameJSONContent(expectedValue, BaSyxHttpTestUtils.getResponseAsString(response));
	}

	@Test
	public void setPropertyValueWithJsonStringForNumericValueType() throws IOException, ParseException {
		// As in basyx-go-components, a numeric valueType also accepts its lexical form as a JSON string
		CloseableHttpResponse writeResponse = writeSubmodelElementValue(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_PROPERTY_ID_SHORT, wrapStringValue("2567"));
		assertEquals(HttpStatus.NO_CONTENT.value(), writeResponse.getCode());

		CloseableHttpResponse response = requestSubmodelElementValue(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_PROPERTY_ID_SHORT);
		BaSyxHttpTestUtils.assertSameJSONContent("2567", BaSyxHttpTestUtils.getResponseAsString(response));
	}

	@Test
	public void getPropertyValueInconsistentWithValueTypeCanBeWrittenBack() throws IOException, ParseException {
		String idShort = SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_PROPERTY_ID_SHORT;
		assertEquals(HttpStatus.NO_CONTENT.value(), writeSubmodelElementValue(idShort, wrapStringValue("1.5")).getCode());

		// Not an xs:integer value, so it is written as a JSON string, which is accepted again
		String value = BaSyxHttpTestUtils.getResponseAsString(requestSubmodelElementValue(idShort));
		BaSyxHttpTestUtils.assertSameJSONContent(wrapStringValue("1.5"), value);
		assertEquals(HttpStatus.NO_CONTENT.value(), writeSubmodelElementValue(idShort, value).getCode());
	}

	@Test
	public void setPropertyValueWithJsonBooleanForNumericValueType() throws IOException {
		CloseableHttpResponse writeResponse = writeSubmodelElementValue(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_PROPERTY_ID_SHORT, "true");
		assertEquals(HttpStatus.BAD_REQUEST.value(), writeResponse.getCode());
	}

	@Test
	public void getMultiLanguagePropertyValue() throws IOException, ParseException {
		CloseableHttpResponse response = requestSubmodelElementValue(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_MULTI_LANG_PROP_ID_SHORT);

		assertEquals(HttpStatus.OK.value(), response.getCode());

		String expectedValue = getJSONValueAsString("value/expectedMultiLanguagePropertyValue.json");

		BaSyxHttpTestUtils.assertSameJSONContent(expectedValue, BaSyxHttpTestUtils.getResponseAsString(response));
	}

	@Test
	public void setMultiLanguagePropertyValue() throws IOException, ParseException {
		String expectedValue = getJSONValueAsString("value/setMultiLanguagePropertyValue.json");

		CloseableHttpResponse writeResponse = writeSubmodelElementValue(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_MULTI_LANG_PROP_ID_SHORT, expectedValue);
		assertEquals(HttpStatus.NO_CONTENT.value(), writeResponse.getCode());

		CloseableHttpResponse response = requestSubmodelElementValue(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_MULTI_LANG_PROP_ID_SHORT);

		BaSyxHttpTestUtils.assertSameJSONContent(expectedValue, BaSyxHttpTestUtils.getResponseAsString(response));
	}

	@Test
	public void getRangeValue() throws IOException, ParseException {
		CloseableHttpResponse response = requestSubmodelElementValue(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_RANGE_ID_SHORT);

		assertEquals(HttpStatus.OK.value(), response.getCode());

		String expectedValue = getJSONValueAsString("value/expectedRangeValue.json");

		BaSyxHttpTestUtils.assertSameJSONContent(expectedValue, BaSyxHttpTestUtils.getResponseAsString(response));
	}

	@Test
	public void setRangeValue() throws IOException, ParseException {
		String expectedValue = getJSONValueAsString("value/setRangeValue.json");

		CloseableHttpResponse writeResponse = writeSubmodelElementValue(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_RANGE_ID_SHORT, expectedValue);
		assertEquals(HttpStatus.NO_CONTENT.value(), writeResponse.getCode());

		CloseableHttpResponse response = requestSubmodelElementValue(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_RANGE_ID_SHORT);

		BaSyxHttpTestUtils.assertSameJSONContent(expectedValue, BaSyxHttpTestUtils.getResponseAsString(response));
	}

	@Test
	public void getFileValue() throws IOException, ParseException {
		CloseableHttpResponse response = requestSubmodelElementValue(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_FILE_ID_SHORT);

		assertEquals(HttpStatus.OK.value(), response.getCode());

		String expectedValue = getJSONValueAsString("value/expectedFileValue.json");

		BaSyxHttpTestUtils.assertSameJSONContent(expectedValue, BaSyxHttpTestUtils.getResponseAsString(response));
	}

	@Test
	public void setFileValue() throws IOException, ParseException {
		String expectedValue = getJSONValueAsString("value/setFileValue.json");

		CloseableHttpResponse writeResponse = writeSubmodelElementValue(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_FILE_ID_SHORT, expectedValue);
		assertEquals(HttpStatus.NO_CONTENT.value(), writeResponse.getCode());

		CloseableHttpResponse response = requestSubmodelElementValue(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_FILE_ID_SHORT);
		BaSyxHttpTestUtils.assertSameJSONContent(expectedValue, BaSyxHttpTestUtils.getResponseAsString(response));
	}

	@Test
	public void getBlobValue() throws IOException, ParseException {
		CloseableHttpResponse response = requestSubmodelElementValue(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_BLOB_ID_SHORT);

		assertEquals(HttpStatus.OK.value(), response.getCode());

		String expectedValue = getJSONValueAsString("value/expectedBlobValue.json");

		BaSyxHttpTestUtils.assertSameJSONContent(expectedValue, BaSyxHttpTestUtils.getResponseAsString(response));
	}

	@Test
	public void setBlobValue() throws IOException, ParseException {
		String expectedValue = getJSONValueAsString("value/setBlobValue.json");

		CloseableHttpResponse writeResponse = writeSubmodelElementValue(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_BLOB_ID_SHORT, expectedValue);
		assertEquals(HttpStatus.NO_CONTENT.value(), writeResponse.getCode());

		CloseableHttpResponse response = requestSubmodelElementValue(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_BLOB_ID_SHORT);

		BaSyxHttpTestUtils.assertSameJSONContent(expectedValue, BaSyxHttpTestUtils.getResponseAsString(response));
	}

	@Test
	public void getEntityValue() throws IOException, ParseException {
		CloseableHttpResponse response = requestSubmodelElementValue(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_ENTITY_ID_SHORT);

		assertEquals(HttpStatus.OK.value(), response.getCode());

		String expectedValue = getJSONValueAsString("value/expectedEntityValue.json");

		BaSyxHttpTestUtils.assertSameJSONContent(expectedValue, BaSyxHttpTestUtils.getResponseAsString(response));
	}

	@Test
	public void setEntityValue() throws IOException, ParseException {
		String expectedValue = getJSONValueAsString("value/setEntityValue.json");

		CloseableHttpResponse writeResponse = writeSubmodelElementValue(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_ENTITY_ID_SHORT, expectedValue);
		assertEquals(HttpStatus.NO_CONTENT.value(), writeResponse.getCode());

		CloseableHttpResponse response = requestSubmodelElementValue(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_ENTITY_ID_SHORT);

		BaSyxHttpTestUtils.assertSameJSONContent(expectedValue, BaSyxHttpTestUtils.getResponseAsString(response));
	}

	@Test
	public void setEntityValueMRP() throws IOException, ParseException {
		String minimumRequestPayloadValue = getJSONValueAsString("value/setEntityValueMRP.json");
		String expectedValue = getJSONValueAsString("value/expectedUpdatedMRPEntityValue.json");

		CloseableHttpResponse writeResponse = writeSubmodelElementValue(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_ENTITY_ID_SHORT, minimumRequestPayloadValue);
		assertEquals(HttpStatus.NO_CONTENT.value(), writeResponse.getCode());

		CloseableHttpResponse response = requestSubmodelElementValue(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_ENTITY_ID_SHORT);

		BaSyxHttpTestUtils.assertSameJSONContent(expectedValue, BaSyxHttpTestUtils.getResponseAsString(response));
	}

	@Test
	public void getReferenceElementValue() throws IOException, ParseException {
		CloseableHttpResponse response = requestSubmodelElementValue(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_REFERENCE_ELEMENT_ID_SHORT);

		assertEquals(HttpStatus.OK.value(), response.getCode());

		String expectedValue = getJSONValueAsString("value/expectedReferenceElementValue.json");

		BaSyxHttpTestUtils.assertSameJSONContent(expectedValue, BaSyxHttpTestUtils.getResponseAsString(response));
	}

	@Test
	public void setReferenceElementValue() throws IOException, ParseException {
		String expectedValue = getJSONValueAsString("value/setReferenceElementValue.json");

		CloseableHttpResponse writeResponse = writeSubmodelElementValue(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_REFERENCE_ELEMENT_ID_SHORT, expectedValue);
		assertEquals(HttpStatus.NO_CONTENT.value(), writeResponse.getCode());

		CloseableHttpResponse response = requestSubmodelElementValue(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_REFERENCE_ELEMENT_ID_SHORT);

		BaSyxHttpTestUtils.assertSameJSONContent(expectedValue, BaSyxHttpTestUtils.getResponseAsString(response));
	}

	@Test
	public void getRelationshipElementValue() throws IOException, ParseException {
		CloseableHttpResponse response = requestSubmodelElementValue(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_RELATIONSHIP_ELEMENT_ID_SHORT);

		assertEquals(HttpStatus.OK.value(), response.getCode());

		String expectedValue = getJSONValueAsString("value/expectedRelationshipElementValue.json");

		BaSyxHttpTestUtils.assertSameJSONContent(expectedValue, BaSyxHttpTestUtils.getResponseAsString(response));
	}

	@Test
	public void setRelationshipElementValue() throws IOException, ParseException {
		String expectedValue = getJSONValueAsString("value/setRelationshipElementValue.json");

		CloseableHttpResponse writeResponse = writeSubmodelElementValue(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_RELATIONSHIP_ELEMENT_ID_SHORT, expectedValue);
		assertEquals(HttpStatus.NO_CONTENT.value(), writeResponse.getCode());

		CloseableHttpResponse response = requestSubmodelElementValue(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_RELATIONSHIP_ELEMENT_ID_SHORT);

		BaSyxHttpTestUtils.assertSameJSONContent(expectedValue, BaSyxHttpTestUtils.getResponseAsString(response));
	}

	@Test
	public void getAnnotatedRelationshipElementValue() throws IOException, ParseException {
		CloseableHttpResponse response = requestSubmodelElementValue(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_ANNOTATED_RELATIONSHIP_ELEMENT_ID_SHORT);

		assertEquals(HttpStatus.OK.value(), response.getCode());

		String expectedValue = getJSONValueAsString("value/expectedAnnotatedRelationshipElementValue.json");

		BaSyxHttpTestUtils.assertSameJSONContent(expectedValue, BaSyxHttpTestUtils.getResponseAsString(response));
	}

	@Test
	public void setAnnotatedRelationshipElementValue() throws IOException, ParseException {
		String expectedValue = getJSONValueAsString("value/setAnnotatedRelationshipElementValue.json");

		CloseableHttpResponse writeResponse = writeSubmodelElementValue(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_ANNOTATED_RELATIONSHIP_ELEMENT_ID_SHORT, expectedValue);
		assertEquals(HttpStatus.NO_CONTENT.value(), writeResponse.getCode());

		CloseableHttpResponse response = requestSubmodelElementValue(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_ANNOTATED_RELATIONSHIP_ELEMENT_ID_SHORT);

		BaSyxHttpTestUtils.assertSameJSONContent(expectedValue, BaSyxHttpTestUtils.getResponseAsString(response));
	}

	@Test
	public void getSubmodelElementCollectionValue() throws IOException, ParseException {
		CloseableHttpResponse response = requestSubmodelElementValue(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_SUBMODEL_ELEMENT_COLLECTION_ID_SHORT);

		assertEquals(HttpStatus.OK.value(), response.getCode());

		String expectedValue = getJSONValueAsString("value/expectedSubmodelElementCollectionValue.json");

		BaSyxHttpTestUtils.assertSameJSONContent(expectedValue, BaSyxHttpTestUtils.getResponseAsString(response));
	}

	@Test
	public void setSubmodelElementCollectionValue() throws IOException, ParseException {
		String expectedValue = getJSONValueAsString("value/setSubmodelElementCollectionValue.json");

		CloseableHttpResponse writeResponse = writeSubmodelElementValue(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_SUBMODEL_ELEMENT_COLLECTION_ID_SHORT, expectedValue);
		assertEquals(HttpStatus.NO_CONTENT.value(), writeResponse.getCode());

		CloseableHttpResponse response = requestSubmodelElementValue(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_SUBMODEL_ELEMENT_COLLECTION_ID_SHORT);

		BaSyxHttpTestUtils.assertSameJSONContent(expectedValue, BaSyxHttpTestUtils.getResponseAsString(response));
	}

	// IDTA-01002-3-0, Annex C.1: a shorter list updates existing positions starting at index zero.
	@ParameterizedTest
	@CsvSource(delimiter = '|', textBlock = """
			{"CLst":[1e2, 2.50E-3]}          | NO_CONTENT  | {"CLst":[1e2, 2.50E-3], "Rows":[[], [4, 5]]}
			{"CLst":[3]}                     | NO_CONTENT  | {"CLst":[3, 2], "Rows":[[], [4, 5]]}
			{"CLst":[]}                      | NO_CONTENT  | {"CLst":[1, 2], "Rows":[[], [4, 5]]}
			{"Rows":[[], [3]]}               | NO_CONTENT  | {"CLst":[1, 2], "Rows":[[], [3, 5]]}
			{"CLst":[3], "Rows":[[], [6]]}   | NO_CONTENT  | {"CLst":[3, 2], "Rows":[[], [6, 5]]}
			{"CLst":[3, 4, 5]}               | NOT_FOUND   | {"CLst":[1, 2], "Rows":[[], [4, 5]]}
			{"Rows":[[3]]}                   | NOT_FOUND   | {"CLst":[1, 2], "Rows":[[], [4, 5]]}
			{"Missing":[3]}                  | NOT_FOUND   | {"CLst":[1, 2], "Rows":[[], [4, 5]]}
			{"CLst":[3, {"min":1,"max":2}]}  | BAD_REQUEST | {"CLst":[1, 2], "Rows":[[], [4, 5]]}
			{"CLst":[{"en":"text"}]}         | BAD_REQUEST | {"CLst":[1, 2], "Rows":[[], [4, 5]]}
			""")
	public void patchNestedListValuesByPosition(String patch, HttpStatus status, String expected) throws IOException, ParseException {
		createCollection(getJSONValueAsString("CollectionWithLists.json"));
		assertCollectionPatch(patch, status, expected);
	}

	@Test
	public void patchSingleStringFieldsInListOfCollections() throws IOException, ParseException {
		createCollection("""
				{"modelType":"SubmodelElementCollection", "idShort":"Coll", "value":[
					{"modelType":"SubmodelElementList", "idShort":"Items", "typeValueListElement":"SubmodelElementCollection", "value":[
						{"modelType":"SubmodelElementCollection", "value":[{"modelType":"Property", "idShort":"Label", "valueType":"xs:string", "value":"Old"}]}
					]},
					{"modelType":"MultiLanguageProperty", "idShort":"Title", "value":[{"language":"en","text":"Old"}]}
				]}
				""");

		String patch = "{\"Items\":[{\"Label\":\"New\"}], \"Title\":[{\"en\":\"Updated\"}]}";
		assertCollectionPatch(patch, HttpStatus.NO_CONTENT, patch);

		String items = "[{\"Label\":\"Changed\"}]";
		assertValuePatch("Coll.Items", items, HttpStatus.NO_CONTENT, items);
	}

	@ParameterizedTest
	@CsvSource({ "5, 6", "5.5, 6", "3000000000, 4000000000" })
	public void patchListEntriesWithRangeFields(String min, String max) throws IOException, ParseException {
		createCollection("""
				{"modelType":"SubmodelElementCollection", "idShort":"Coll", "value":[
					{"modelType":"SubmodelElementList", "idShort":"Items", "typeValueListElement":"SubmodelElementCollection", "value":[
						{"modelType":"SubmodelElementCollection", "value":[
							{"modelType":"Property", "idShort":"min", "valueType":"xs:double", "value":"1"},
							{"modelType":"Property", "idShort":"max", "valueType":"xs:double", "value":"2"},
							{"modelType":"Property", "idShort":"Unit", "valueType":"xs:string", "value":"bar"}
						]}
					]},
					{"modelType":"SubmodelElementList", "idShort":"Ranges", "typeValueListElement":"Range", "valueTypeListElement":"xs:int",
					 "value":[{"modelType":"Range", "valueType":"xs:int", "min":"1", "max":"2"}]}
				]}
				""");

		String patch = "{\"Items\":[{\"min\":%s,\"max\":%s}], \"Ranges\":[{\"min\":5,\"max\":6}]}".formatted(min, max);
		String expected = "{\"Items\":[{\"min\":%s,\"max\":%s,\"Unit\":\"bar\"}], \"Ranges\":[{\"min\":5,\"max\":6}]}".formatted(min, max);
		assertCollectionPatch(patch, HttpStatus.NO_CONTENT, expected);
	}

	@Test
	public void rejectDirectCollectionPatchWithLossyRangeConversion() throws IOException, ParseException {
		createCollection("""
				{"modelType":"SubmodelElementCollection", "idShort":"Coll", "value":[
					{"modelType":"Property", "idShort":"min", "valueType":"xs:double", "value":"1"},
					{"modelType":"Property", "idShort":"max", "valueType":"xs:double", "value":"2"}
				]}
				""");

		assertCollectionPatch("{\"min\":1.75,\"max\":6.25}", HttpStatus.BAD_REQUEST, "{\"min\":1,\"max\":2}");
	}

	@ParameterizedTest
	@CsvSource({ "null, 66", "3, null" })
	public void rejectDirectRangeListPatchWithNullBound(String min, String max) throws IOException, ParseException {
		createCollection("""
				{"modelType":"SubmodelElementCollection", "idShort":"Coll", "value":[
					{"modelType":"SubmodelElementList", "idShort":"Ranges", "typeValueListElement":"Range", "valueTypeListElement":"xs:int",
					 "value":[{"modelType":"Range", "valueType":"xs:int", "min":"1", "max":"2"}]}
				]}
				""");

		String bounds = "[{\"min\":%s,\"max\":%s}]";
		assertValuePatch("Coll.Ranges", bounds.formatted(min, max), HttpStatus.BAD_REQUEST, bounds.formatted(1, 2));
	}

	@ParameterizedTest
	@CsvSource({ "5.0, NO_CONTENT, 5", "1e2, NO_CONTENT, 100", "5.5, BAD_REQUEST, 1", "3000000000, BAD_REQUEST, 1" })
	public void patchRangeListAcceptsExactIntegerBounds(String min, HttpStatus status, String expected) throws IOException, ParseException {
		createCollection("""
				{"modelType":"SubmodelElementCollection", "idShort":"Coll", "value":[
					{"modelType":"SubmodelElementList", "idShort":"Ranges", "typeValueListElement":"Range", "valueTypeListElement":"xs:double",
					 "value":[{"modelType":"Range", "valueType":"xs:double", "min":"1", "max":"200"}]}
				]}
				""");

		String bounds = """
				{"Ranges":[{"min":%s,"max":200}]}
				""";
		assertCollectionPatch(bounds.formatted(min), status, bounds.formatted(expected));
	}

	@ParameterizedTest
	@CsvSource({ "5.5, BAD_REQUEST, 1, 2", "5.0, NO_CONTENT, 5, 6" })
	public void patchRangeInsideAListEntryWithoutTruncation(String min, HttpStatus status, String expectedMin, String expectedMax) throws IOException, ParseException {
		createCollection("""
				{"modelType":"SubmodelElementCollection", "idShort":"Coll", "value":[
					{"modelType":"SubmodelElementList", "idShort":"Items", "typeValueListElement":"SubmodelElementCollection", "value":[
						{"modelType":"SubmodelElementCollection", "value":[
							{"modelType":"Property","idShort":"Label","valueType":"xs:string","value":"bar"},
							{"modelType":"Range","idShort":"Pressure","valueType":"xs:double","min":"1","max":"2"}
						]}
					]}
				]}
				""");

		String patch = """
				{"Items":[{"Pressure":{"min":%s,"max":6}}]}
				""".formatted(min);
		String expected = """
				{"Items":[{"Label":"bar","Pressure":{"min":%s,"max":%s}}]}
				""".formatted(expectedMin, expectedMax);
		assertCollectionPatch(patch, status, expected);
	}

	@ParameterizedTest
	@CsvSource({ "contentType, value", "first, second" })
	public void patchListEntryWithAmbiguousFieldNames(String first, String second) throws IOException, ParseException {
		createCollection("""
				{"modelType":"SubmodelElementCollection", "idShort":"Coll", "value":[
					{"modelType":"SubmodelElementList", "idShort":"Items", "typeValueListElement":"SubmodelElementCollection", "value":[
						{"modelType":"SubmodelElementCollection", "value":[
							{"modelType":"Property", "idShort":"%s", "valueType":"xs:string", "value":"old"},
							{"modelType":"Property", "idShort":"%s", "valueType":"xs:string", "value":"old"},
							{"modelType":"Property", "idShort":"Unit", "valueType":"xs:string", "value":"bar"}
						]}
					]}
				]}
				""".formatted(first, second));

		String patch = """
				{"Items":[{"%s":"a","%s":"b"}]}
				""".formatted(first, second);
		String expected = """
				{"Items":[{"%s":"a","%s":"b","Unit":"bar"}]}
				""".formatted(first, second);
		assertCollectionPatch(patch, HttpStatus.NO_CONTENT, expected);
	}

	@ParameterizedTest
	@CsvSource({ "20.0, NO_CONTENT", "2e1, NO_CONTENT", "20.5, BAD_REQUEST" })
	public void patchRangeInListAnnotation(String min, HttpStatus status) throws IOException, ParseException {
		createCollection("""
				{"modelType":"SubmodelElementCollection","idShort":"Coll","value":[
					{"modelType":"SubmodelElementList","idShort":"Items","typeValueListElement":"AnnotatedRelationshipElement","value":[{
						"modelType":"AnnotatedRelationshipElement",
						"first":{"type":"ExternalReference","keys":[{"type":"GlobalReference","value":"urn:first"}]},
						"second":{"type":"ExternalReference","keys":[{"type":"GlobalReference","value":"urn:second"}]},
						"annotations":[
							{"modelType":"Property","idShort":"MaxRotationSpeed","valueType":"xs:int","value":"1"},
							{"modelType":"Range","idShort":"RotationSpeedRange","valueType":"xs:int","min":"1","max":"2"}
						]
					}]}
				]}
				""");

		String value = "{\"Items\":[" + getJSONValueAsString("value/setAnnotatedRelationshipElementValue.json") + "]}";
		String patch = value.replaceFirst("20", min);
		assertCollectionPatch(patch, status, status == HttpStatus.NO_CONTENT ? value : readCollectionValue());
	}

	@ParameterizedTest
	@CsvSource({ "RelationshipElement, setAnnotatedRelationshipElementValue.json", "AnnotatedRelationshipElement, setRelationshipElementValue.json" })
	public void rejectMismatchedRelationshipListEntry(String type, String valueFile) throws IOException, ParseException {
		createCollection("""
				{"modelType":"SubmodelElementCollection", "idShort":"Coll", "value":[
					{"modelType":"SubmodelElementList", "idShort":"Items", "typeValueListElement":"%1$s", "value":[{
						"modelType":"%1$s",
						"first":{"type":"ExternalReference", "keys":[{"type":"GlobalReference", "value":"urn:first"}]},
						"second":{"type":"ExternalReference", "keys":[{"type":"GlobalReference", "value":"urn:second"}]}
					}]}
				]}
				""".formatted(type));

		String patch = "{\"Items\":[" + getJSONValueAsString("value/" + valueFile) + "]}";
		assertCollectionPatch(patch, HttpStatus.BAD_REQUEST, readCollectionValue());
		assertValuePatch("Coll.Items", "[{\"first\":null,\"second\":null}]", HttpStatus.BAD_REQUEST, readValue("Coll.Items"));
	}

	private void createCollection(String collection) throws IOException {
		try (CloseableHttpResponse response = BaSyxHttpTestUtils.executePostOnURL(createSubmodelElementsURL(), collection)) {
			assertEquals(HttpStatus.CREATED.value(), response.getCode());
		}
	}

	private void assertCollectionPatch(String patch, HttpStatus status, String expected) throws IOException, ParseException {
		assertValuePatch("Coll", patch, status, expected);
	}

	private void assertValuePatch(String path, String patch, HttpStatus status, String expected) throws IOException, ParseException {
		try (CloseableHttpResponse response = writeSubmodelElementValue(path, patch)) {
			assertEquals(status.value(), response.getCode());
			if (status.isError())
				BaSyxHttpTestUtils.assertJSONValueEquals(BaSyxHttpTestUtils.getResponseAsString(response), "/messages/0/code", Integer.toString(status.value()));
		}

		BaSyxHttpTestUtils.assertSameJSONContent(expected, readValue(path));
	}

	private String readCollectionValue() throws IOException, ParseException {
		return readValue("Coll");
	}

	private String readValue(String path) throws IOException, ParseException {
		try (CloseableHttpResponse response = requestSubmodelElementValue(path)) {
			assertEquals(HttpStatus.OK.value(), response.getCode());
			return BaSyxHttpTestUtils.getResponseAsString(response);
		}
	}

	@Test
	public void getSubmodelElementListValue() throws IOException, ParseException {
		CloseableHttpResponse response = requestSubmodelElementValue(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_SUBMODEL_ELEMENT_LIST_ID_SHORT);

		assertEquals(HttpStatus.OK.value(), response.getCode());

		String expectedValue = getJSONValueAsString("value/expectedSubmodelElementListValue.json");

		BaSyxHttpTestUtils.assertSameJSONContent(expectedValue, BaSyxHttpTestUtils.getResponseAsString(response));
	}

	@Test
	public void setSubmodelElementListValue() throws IOException, ParseException {
		String patch = getJSONValueAsString("value/setSubmodelElementListValue.json");
		assertValuePatch(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_SUBMODEL_ELEMENT_LIST_ID_SHORT, patch, HttpStatus.NO_CONTENT, patch);
	}

	@ParameterizedTest
	@CsvSource(delimiter = '|', textBlock = """
			Coll.CLst        | [7, 3]                 | NO_CONTENT  | [7, 3]
			Coll.CLst        | [5]                    | NO_CONTENT  | [5, 2]
			Coll.CLst        | []                     | NO_CONTENT  | [1, 2]
			Coll.CLst        | [null, 6]              | NO_CONTENT  | [null, 6]
			Coll.Rows        | [[], [6]]              | NO_CONTENT  | [[], [6, 5]]
			Coll.Rows%5B0%5D | []                     | NO_CONTENT  | []
			Coll.Rows%5B1%5D | [7]                    | NO_CONTENT  | [7, 5]
			Coll.CLst        | [3, 4, 5]              | NOT_FOUND   | [1, 2]
			Coll.CLst        | [3, {"min":1,"max":2}] | BAD_REQUEST | [1, 2]
			Coll.CLst        | [{"unknown":null}]     | BAD_REQUEST | [1, 2]
			Coll.CLst        | 5                      | BAD_REQUEST | [1, 2]
			Coll.Rows        | [null]                 | BAD_REQUEST | [[], [4, 5]]
			""")
	public void patchDirectListValue(String path, String patch, HttpStatus status, String expected) throws IOException, ParseException {
		createCollection(getJSONValueAsString("CollectionWithLists.json"));
		assertValuePatch(path, patch, status, expected);
	}

	@Test
	public void patchDirectListInitializesMissingReference() throws IOException, ParseException {
		createCollection("""
				{"modelType":"SubmodelElementCollection", "idShort":"Coll", "value":[
					{"modelType":"SubmodelElementList", "idShort":"Items", "typeValueListElement":"ReferenceElement",
					 "value":[{"modelType":"ReferenceElement"}]}
				]}
				""");

		String patch = """
				[{"type":"ExternalReference","keys":[{"type":"GlobalReference","value":"urn:example"}]}]
				""";
		assertValuePatch("Coll.Items", patch, HttpStatus.NO_CONTENT, patch);
		for (String keys : List.of("[null]", "[]", "[{}]"))
			assertValuePatch("Coll.Items", "[{\"type\":\"ExternalReference\",\"keys\":" + keys + "}]", HttpStatus.BAD_REQUEST, patch);
		assertValuePatch("Coll.Items", "[null]", HttpStatus.NO_CONTENT, "[null]");
		assertValuePatch("Coll.Items", patch, HttpStatus.NO_CONTENT, patch);
		assertValuePatch("Coll.Items", "[{}]", HttpStatus.NO_CONTENT, "[null]");
	}

	@ParameterizedTest
	@CsvSource({ "Entity, statements, statements", "AnnotatedRelationshipElement, annotations, annotation" })
	public void replayClearedReferenceInListItem(String type, String modelField, String valueField) throws IOException, ParseException {
		String attributes = type.equals("Entity") ? "\"entityType\":\"CoManagedEntity\",\"specificAssetIds\":[]" : """
				"first":{"type":"ExternalReference","keys":[{"type":"GlobalReference","value":"urn:first"}]},
				"second":{"type":"ExternalReference","keys":[{"type":"GlobalReference","value":"urn:second"}]}
				""";
		createCollection("""
				{"modelType":"SubmodelElementCollection","idShort":"Coll","value":[
					{"modelType":"SubmodelElementList","idShort":"Items","typeValueListElement":"%1$s","value":[{
						"modelType":"%1$s",%2$s,"%3$s":[{"modelType":"ReferenceElement","idShort":"Link",
							"value":{"type":"ExternalReference","keys":[{"type":"GlobalReference","value":"urn:example"}]}}]
					}]}
				]}
				""".formatted(type, attributes, modelField));

		String patch = """
				[{%s,"%s":[{"Link":{}}]}]
				""".formatted(attributes, valueField);
		assertValuePatch("Coll.Items", patch, HttpStatus.NO_CONTENT, patch);
		assertValuePatch("Coll.Items", readValue("Coll.Items"), HttpStatus.NO_CONTENT, patch);
	}

	@ParameterizedTest
	@CsvSource(delimiter = '|', textBlock = """
			[{"Speed":5}]                          | NO_CONTENT  | 5
			[{"Speed":5},{"Load":9},{"Load":true}] | BAD_REQUEST | 1
			[{"Speed":5},{"Load":9},{"Load":10}]   | BAD_REQUEST | 1
			[{"Speed":5},{"Load":9},{"Other":3}]   | NOT_FOUND   | 1
			""")
	public void patchEntityListStatementsByName(String statements, HttpStatus status, String speed) throws IOException, ParseException {
		createCollection("""
				{"modelType":"SubmodelElementCollection","idShort":"Coll","value":[
					{"modelType":"SubmodelElementList","idShort":"Items","typeValueListElement":"Entity","value":[{
						"modelType":"Entity","entityType":"SelfManagedEntity","globalAssetId":"urn:asset","statements":[
							{"modelType":"Property","idShort":"Speed","valueType":"xs:int","value":"1"},
							{"modelType":"Property","idShort":"Load","valueType":"xs:int","value":"2"}
						]
					}]}
				]}
				""");

		String patch = """
				[{"entityType":"SelfManagedEntity","statements":%s}]
				""".formatted(statements);
		String expected = """
				[{"entityType":"SelfManagedEntity","globalAssetId":"urn:asset","specificAssetIds":[],
				  "statements":[{"Speed":%s},{"Load":2}]}]
				""".formatted(speed);
		assertValuePatch("Coll.Items", patch, status, expected);
	}

	@ParameterizedTest
	@CsvSource(delimiter = '|', textBlock = """
			[{"MaxRotationSpeed":5,"RotationSpeedRange":{"min":1,"max":2}}]
			[{}]
			[null]
			null
			""")
	public void rejectMalformedEntityStatements(String statements) throws IOException, ParseException {
		String path = SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_ENTITY_ID_SHORT;
		String patch = """
				{"entityType":"CoManagedEntity","statements":%s}
				""".formatted(statements);
		assertValuePatch(path, patch, HttpStatus.BAD_REQUEST, readValue(path));
	}

	@ParameterizedTest
	@CsvSource(delimiter = '|', textBlock = """
			{"entityType":null,"statements":[{"MaxRotationSpeed":5}]}
			{"entityType":"SelfManagedEntity","statements":[{"MaxRotationSpeed":5}],"specificAssetIds":[{"serial":"s1","part":"part2"}]}
			""")
	public void rejectMalformedPartialEntityPatch(String patch) throws IOException, ParseException {
		String path = SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_ENTITY_ID_SHORT;
		assertValuePatch(path, patch, HttpStatus.BAD_REQUEST, readValue(path));
	}

	@Test
	public void rejectInvalidExternalSubjectInEntityList() throws IOException, ParseException {
		createCollection("""
				{"modelType":"SubmodelElementCollection","idShort":"Coll","value":[
					{"modelType":"SubmodelElementList","idShort":"Items","typeValueListElement":"Entity","value":[{
						"modelType":"Entity","entityType":"SelfManagedEntity","specificAssetIds":[{"name":"serial","value":"s0"}]
					}]}
				]}
				""");

		String patch = """
				[{"entityType":"SelfManagedEntity","statements":[],"specificAssetIds":[
					{"serial":"s1","externalSubjectId":{"type":"ExternalReference","keys":%s}}
				]}]
				""";
		String valid = patch.formatted("[{\"type\":\"GlobalReference\",\"value\":\"urn:example\"}]");
		assertValuePatch("Coll.Items", valid, HttpStatus.NO_CONTENT, valid);
		assertValuePatch("Coll.Items", patch.formatted("[null]"), HttpStatus.BAD_REQUEST, valid);
		assertValuePatch("Coll.Items", patch.formatted("[]"), HttpStatus.BAD_REQUEST, valid);
	}

	@Test
	public void patchDirectListClearsReferenceInCollection() throws IOException, ParseException {
		createCollection("""
				{"modelType":"SubmodelElementCollection", "idShort":"Coll", "value":[
					{"modelType":"SubmodelElementList", "idShort":"Items", "typeValueListElement":"SubmodelElementCollection", "value":[
						{"modelType":"SubmodelElementCollection", "value":[
							{"modelType":"ReferenceElement", "idShort":"Link",
							 "value":{"type":"ExternalReference","keys":[{"type":"GlobalReference","value":"urn:example"}]}}
						]}
					]}
				]}
				""");

		assertValuePatch("Coll.Items", "[{\"Link\":{}}]", HttpStatus.NO_CONTENT, "[{}]");
	}

	@ParameterizedTest
	@CsvSource(delimiter = '|', textBlock = """
			Blob   | "contentType":"text/plain","value":"YQ=="    | [{"contentType":"text/plain","value":null}]
			File   | "contentType":"text/plain","value":"old.txt" | [{"contentType":null,"value":"new.txt"}]
			Entity | "entityType":"CoManagedEntity"               | [{"entityType":null,"statements":[]}]
			""")
	public void rejectDirectListItemWithNullField(String type, String initial, String patch) throws IOException, ParseException {
		createCollection("""
				{"modelType":"SubmodelElementCollection", "idShort":"Coll", "value":[
					{"modelType":"SubmodelElementList", "idShort":"Items", "typeValueListElement":"%1$s",
					 "value":[{"modelType":"%1$s",%2$s}]}
				]}
				""".formatted(type, initial));

		assertValuePatch("Coll.Items", patch, HttpStatus.BAD_REQUEST, readValue("Coll.Items"));
	}

	@Test
	public void createSubmodelElementCollidingId() throws IOException {
		String element = getJSONValueAsString("SubmodelElement.json");
		CloseableHttpResponse createdResponse = BaSyxHttpTestUtils.executePostOnURL(createSubmodelElementsURL(), element);

		assertEquals(HttpStatus.CONFLICT.value(), createdResponse.getCode());
	}

	@Test
	public void createSubmodelElement() throws FileNotFoundException, IOException, ParseException {
		String element = getJSONValueAsString("SubmodelElementNew.json");
		CloseableHttpResponse createdResponse = BaSyxHttpTestUtils.executePostOnURL(createSubmodelElementsURL(), element);

		assertEquals(HttpStatus.CREATED.value(), createdResponse.getCode());
		BaSyxHttpTestUtils.assertSameJSONContent(element, BaSyxHttpTestUtils.getResponseAsString(createdResponse));
	}
	
	@Test
	public void updateNonFileSME() throws FileNotFoundException, IOException, ParseException {
		String element = getJSONValueAsString("PropertySubmodelElementUpdate.json");
		
		String idShortPathPropertyInSmeCol = SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_SUBMODEL_ELEMENT_COLLECTION_ID_SHORT + "." + SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_PROPERTY_ID_SHORT;
		
		CloseableHttpResponse updatedResponse = updateElement(createSpecificSubmodelElementURL(idShortPathPropertyInSmeCol), element);
		assertEquals(HttpStatus.NO_CONTENT.value(), updatedResponse.getCode());

		CloseableHttpResponse fetchedResponse = requestSubmodelElement(idShortPathPropertyInSmeCol);
		BaSyxHttpTestUtils.assertSameJSONContent(element, BaSyxHttpTestUtils.getResponseAsString(fetchedResponse));
	}

	@Test
	public void updateNonFileSMEWithFileSME() throws FileNotFoundException, IOException, ParseException {
		String element = getJSONValueAsString("FileSubmodelElementUpdate.json");
		
		String idShortPathPropertyInSmeCol = SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_SUBMODEL_ELEMENT_COLLECTION_ID_SHORT + "." + SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_PROPERTY_ID_SHORT;
		
		CloseableHttpResponse updatedResponse = updateElement(createSpecificSubmodelElementURL(idShortPathPropertyInSmeCol), element);
		assertEquals(HttpStatus.NO_CONTENT.value(), updatedResponse.getCode());
		
		CloseableHttpResponse fetchedResponse = requestSubmodelElement(idShortPathPropertyInSmeCol);
		BaSyxHttpTestUtils.assertSameJSONContent(element, BaSyxHttpTestUtils.getResponseAsString(fetchedResponse));
	}
	
	@Test
	public void updateNonExistingSME() throws FileNotFoundException, IOException, ParseException {
		String element = getJSONValueAsString("PropertySubmodelElementUpdate.json");
		
		String idShortPathPropertyInSmeCol = SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_SUBMODEL_ELEMENT_COLLECTION_ID_SHORT + ".NonExistingSMEIdShort";
		
		CloseableHttpResponse updatedResponse = updateElement(createSpecificSubmodelElementURL(idShortPathPropertyInSmeCol), element);
		assertEquals(HttpStatus.NOT_FOUND.value(), updatedResponse.getCode());
	}

	@Test
	public void deleteSubmodelElement() throws FileNotFoundException, IOException, ParseException {
		CloseableHttpResponse deleteResponse = BaSyxHttpTestUtils.executeDeleteOnURL(createSpecificSubmodelElementURL(DummySubmodelFactory.SUBMODEL_ELEMENT_SIMPLE_DATA_ID_SHORT));
		assertEquals(HttpStatus.NO_CONTENT.value(), deleteResponse.getCode());

		CloseableHttpResponse fetchedResponse = requestSubmodelElement(DummySubmodelFactory.SUBMODEL_ELEMENT_SIMPLE_DATA_ID_SHORT);
		assertEquals(HttpStatus.NOT_FOUND.value(), fetchedResponse.getCode());
	}

	@Test
	public void createNestedSubmodelElementInSubmodelElementCollection() throws FileNotFoundException, IOException, ParseException {
		String element = getJSONValueAsString("SubmodelElementNew.json");
		CloseableHttpResponse createdInCollectionResponse = BaSyxHttpTestUtils.executePostOnURL(createSpecificSubmodelElementURL(DummySubmodelFactory.SUBMODEL_ELEMENT_COLLECTION_SIMPLE), element);
		assertEquals(HttpStatus.CREATED.value(), createdInCollectionResponse.getCode());
		CloseableHttpResponse fetchedNestedInCollectionResponse = requestSubmodelElement(createCollectionNestedIdShortPath("MaxRotationSpeedNew"));
		BaSyxHttpTestUtils.assertSameJSONContent(element, BaSyxHttpTestUtils.getResponseAsString(fetchedNestedInCollectionResponse));

	}

	@Test
	public void createNestedSubmodelElementInSubmodelElementList() throws IOException, JacksonException, DatabindException, ParseException {
		String element = getJSONValueAsString("SubmodelElementNew.json");
		CloseableHttpResponse createdInListResponse = BaSyxHttpTestUtils.executePostOnURL(createSpecificSubmodelElementURL(DummySubmodelFactory.SUBMODEL_ELEMENT_LIST_SIMPLE), element);
		assertEquals(HttpStatus.CREATED.value(), createdInListResponse.getCode());
		CloseableHttpResponse fetchedNestedInListResponse = requestSubmodelElement(createListNestedIdShortPath(1));
		BaSyxHttpTestUtils.assertSameJSONContent(element, BaSyxHttpTestUtils.getResponseAsString(fetchedNestedInListResponse));
	}

	@Test
	public void deleteNestedSubmodelElementFromSubmodelElementCollection() throws FileNotFoundException, IOException, ParseException {
		String nestedIdShortPathInCollection = createCollectionNestedIdShortPath(DummySubmodelFactory.SUBMODEL_ELEMENT_FIRST_ID_SHORT);
		CloseableHttpResponse deleteResponse = BaSyxHttpTestUtils.executeDeleteOnURL(createSpecificSubmodelElementURL(nestedIdShortPathInCollection));
		assertEquals(HttpStatus.NO_CONTENT.value(), deleteResponse.getCode());

		CloseableHttpResponse fetchedNestedInCollectionResponse = requestSubmodelElement(nestedIdShortPathInCollection);
		assertEquals(HttpStatus.NOT_FOUND.value(), fetchedNestedInCollectionResponse.getCode());
	}

	@Test
	public void deleteNestedSubmodelElementFromSubmodelElementList() throws IOException {
		String nestedIdShortSmeList = createListNestedIdShortPath(0);
		CloseableHttpResponse deleteResponse = BaSyxHttpTestUtils.executeDeleteOnURL(createSpecificSubmodelElementURL(nestedIdShortSmeList));
		assertEquals(HttpStatus.NO_CONTENT.value(), deleteResponse.getCode());

		CloseableHttpResponse fetchedNestedInListResponse = requestSubmodelElement(createListNestedIdShortPath(1));
		assertEquals(HttpStatus.NOT_FOUND.value(), fetchedNestedInListResponse.getCode());
	}

	@Test
	public void setNonExistingSubmodelElementValue() throws IOException {
		String valueToWrite = getJSONValueAsString("value/setFileValue.json");

		CloseableHttpResponse response = writeSubmodelElementValue("nonExisting", valueToWrite);
		assertEquals(HttpStatus.NOT_FOUND.value(), response.getCode());
	}

	@Test
	public void getValuesSerializationOfSubmodel() throws IOException, ParseException {
		CloseableHttpResponse response = requestSubmodelValues();

		assertEquals(HttpStatus.OK.value(), response.getCode());

		String expectedValue = getJSONValueAsString("value/expectedValueOnlySerializationOfSubmodel.json");

		BaSyxHttpTestUtils.assertSameJSONContent(expectedValue, BaSyxHttpTestUtils.getResponseAsString(response));
	}

	@Test
	public void patchSubmodelValues() throws FileNotFoundException, IOException, ParseException {
		String patch = getJSONValueAsString("value/newSubmodelValue.json");

		CloseableHttpResponse patchResponse = BaSyxHttpTestUtils.executePatchOnURL(createSubmodelValueURL(), patch);
		assertEquals(HttpStatus.NO_CONTENT.value(), patchResponse.getCode());
		
		CloseableHttpResponse getResponse = BaSyxHttpTestUtils.executeGetOnURL(createSubmodelValueURL());

		String expected = getJSONValueAsString("value/expectedNewSubmodelValue.json");

		BaSyxHttpTestUtils.assertSameJSONContent(expected, BaSyxHttpTestUtils.getResponseAsString(getResponse));
	}

	@Test
	public void invokeOperation() throws FileNotFoundException, IOException, ParseException {
		String parameters = getJSONValueAsString("operation/parameters.json");
		CloseableHttpResponse response = requestOperationInvocation(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_OPERATION_ID, parameters);

		assertEquals(HttpStatus.OK.value(), response.getCode());
		String expectedValue = getJSONValueAsString("operation/result.json");
		BaSyxHttpTestUtils.assertSameJSONContent(expectedValue, BaSyxHttpTestUtils.getResponseAsString(response));

	}

	@Test
	public void invokeInOutOperation() throws IOException, ParseException {
		String parameters = getJSONValueAsString("operation/parameters-inout.json");
		CloseableHttpResponse response = requestOperationInvocation(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_OPERATIONINOUT_ID, parameters);

		assertEquals(HttpStatus.OK.value(), response.getCode());
		String expectedValue = getJSONValueAsString("operation/result-inout.json");
		BaSyxHttpTestUtils.assertSameJSONContent(expectedValue, BaSyxHttpTestUtils.getResponseAsString(response));

	}

	@Test
	public void updateFileSMEWithNonFileSME() throws FileNotFoundException, IOException, ParseException {
		String element = getJSONValueAsString("PropertySubmodelElementUpdateWithNewIdShort.json");

		String idShortPathPropertyInSmeCol = SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_SUBMODEL_ELEMENT_COLLECTION_ID_SHORT + "." + SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_FILE_ID_SHORT;

		uploadFileToSubmodelElement(idShortPathPropertyInSmeCol);

		CloseableHttpResponse fileResponse = BaSyxHttpTestUtils.executeGetOnURL(createSMEFileGetURL(idShortPathPropertyInSmeCol));
		assertEquals(HttpStatus.OK.value(), fileResponse.getCode());

		CloseableHttpResponse updatedResponse = updateElement(createSpecificSubmodelElementURL(idShortPathPropertyInSmeCol), element);
		assertEquals(HttpStatus.NO_CONTENT.value(), updatedResponse.getCode());

		CloseableHttpResponse fetchedResponse = BaSyxHttpTestUtils.executeGetOnURL(createSpecificSubmodelElementURL(idShortPathPropertyInSmeCol));
		BaSyxHttpTestUtils.assertSameJSONContent(element, BaSyxHttpTestUtils.getResponseAsString(fetchedResponse));
	}

	@Test
	public void updateFileSMEWithFileSME() throws FileNotFoundException, IOException, ParseException {
		String element = getJSONValueAsString("FileSubmodelElementUpdateWithNewIdShort.json");

		String idShortPathPropertyInSmeCol = SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_SUBMODEL_ELEMENT_COLLECTION_ID_SHORT + "." + SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_FILE_ID_SHORT;

		uploadFileToSubmodelElement(idShortPathPropertyInSmeCol);

		CloseableHttpResponse fileResponse = BaSyxHttpTestUtils.executeGetOnURL(createSMEFileGetURL(idShortPathPropertyInSmeCol));
		assertEquals(HttpStatus.OK.value(), fileResponse.getCode());

		CloseableHttpResponse updatedResponse = updateElement(createSpecificSubmodelElementURL(idShortPathPropertyInSmeCol), element);
		assertEquals(HttpStatus.NO_CONTENT.value(), updatedResponse.getCode());

		CloseableHttpResponse fetchedResponse = BaSyxHttpTestUtils.executeGetOnURL(createSpecificSubmodelElementURL(idShortPathPropertyInSmeCol));
		BaSyxHttpTestUtils.assertSameJSONContent(element, BaSyxHttpTestUtils.getResponseAsString(fetchedResponse));
	}


	@Test
	public void uploadFileToFileSubmodelElement() throws IOException {
		CloseableHttpResponse submodelElementFileUploadResponse = uploadFileToSubmodelElement(DummySubmodelFactory.SUBMODEL_ELEMENT_FILE_ID_SHORT);

		assertEquals(HttpStatus.NO_CONTENT.value(), submodelElementFileUploadResponse.getCode());
	}

	@Test
	public void uploadFileToNonFileSubmodelElement() throws FileNotFoundException, UnsupportedEncodingException, ClientProtocolException, IOException {
		CloseableHttpResponse submodelElementFileUploadResponse = uploadFileToSubmodelElement(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_PROPERTY_ID_SHORT);

		assertEquals(HttpStatus.PRECONDITION_FAILED.value(), submodelElementFileUploadResponse.getCode());
	}

	@Test
	public void uploadFileToNotExistElement() throws FileNotFoundException, UnsupportedEncodingException, ClientProtocolException, IOException {
		CloseableHttpResponse submodelElementFileUploadResponse = uploadFileToSubmodelElement("ElementNotExist");

		assertEquals(HttpStatus.NOT_FOUND.value(), submodelElementFileUploadResponse.getCode());
	}

	@Test
	public void uploadFileWithPathTraversalFileName() throws IOException {
		String maliciousFileName = "..%2F..%2F..%2F..%2Ftmp%2Fbasyx-pwned.txt";
		CloseableHttpResponse submodelElementFileUploadResponse = uploadFileToSubmodelElement(DummySubmodelFactory.SUBMODEL_ELEMENT_FILE_ID_SHORT, maliciousFileName);

		assertEquals(HttpStatus.BAD_REQUEST.value(), submodelElementFileUploadResponse.getCode());
	}

	@Test
	public void deleteFile() throws FileNotFoundException, IOException {
		uploadFileToSubmodelElement(DummySubmodelFactory.SUBMODEL_ELEMENT_FILE_ID_SHORT);

		CloseableHttpResponse response = BaSyxHttpTestUtils.executeDeleteOnURL(createSMEFileDeleteURL(DummySubmodelFactory.SUBMODEL_ELEMENT_FILE_ID_SHORT));
		assertEquals(HttpStatus.OK.value(), response.getCode());

		response = BaSyxHttpTestUtils.executeGetOnURL(createSMEFileGetURL(DummySubmodelFactory.SUBMODEL_ELEMENT_FILE_ID_SHORT));
		assertEquals(HttpStatus.NOT_FOUND.value(), response.getCode());
	}

	@Test
	public void deleteFileToNonFileSubmodelElement() throws FileNotFoundException, UnsupportedEncodingException, ClientProtocolException, IOException {
		uploadFileToSubmodelElement(DummySubmodelFactory.SUBMODEL_ELEMENT_FILE_ID_SHORT);

		CloseableHttpResponse response = BaSyxHttpTestUtils.executeDeleteOnURL(createSMEFileGetURL(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_PROPERTY_ID_SHORT));

		assertEquals(HttpStatus.PRECONDITION_FAILED.value(), response.getCode());
	}

	@Test
	public void deleteFileFromNotExistElement() throws FileNotFoundException, UnsupportedEncodingException, ClientProtocolException, IOException {
		CloseableHttpResponse response = BaSyxHttpTestUtils.executeDeleteOnURL(createSMEFileGetURL("ElementNotExist"));

		assertEquals(HttpStatus.NOT_FOUND.value(), response.getCode());
	}

	@Test
	public void getFile() throws FileNotFoundException, IOException, ParseException {
		String fileName = DummySubmodelFactory.FILE_NAME;

		byte[] expectedFile = readBytesFromClasspath(fileName);

		uploadFileToSubmodelElement(DummySubmodelFactory.SUBMODEL_ELEMENT_FILE_ID_SHORT);

		CloseableHttpResponse response = BaSyxHttpTestUtils.executeGetOnURL(createSMEFileGetURL(DummySubmodelFactory.SUBMODEL_ELEMENT_FILE_ID_SHORT), new BasicHeader("Accept", ContentType.IMAGE_PNG.getMimeType()));
		assertEquals(HttpStatus.OK.value(), response.getCode());
		assertEquals(ContentType.IMAGE_PNG.getMimeType(), response.getFirstHeader("Content-Type").getValue());

		byte[] actualFile = EntityUtils.toByteArray(response.getEntity());

		response.close();

		assertArrayEquals(expectedFile, actualFile);
	}

	@Test
	public void getFilePreservesStoredJsonMediaType() throws FileNotFoundException, IOException, ParseException {
		String fileName = DummySubmodelFactory.FILE_NAME;

		byte[] expectedFile = readBytesFromClasspath(fileName);

		uploadFileToSubmodelElement(DummySubmodelFactory.SUBMODEL_ELEMENT_FILE_ID_SHORT, fileName, ContentType.APPLICATION_JSON);

		CloseableHttpResponse response = BaSyxHttpTestUtils.executeGetOnURL(createSMEFileGetURL(DummySubmodelFactory.SUBMODEL_ELEMENT_FILE_ID_SHORT));
		assertEquals(HttpStatus.OK.value(), response.getCode());
		assertEquals(ContentType.APPLICATION_JSON.getMimeType(), ContentType.parse(response.getFirstHeader("Content-Type").getValue()).getMimeType());

		byte[] actualFile = EntityUtils.toByteArray(response.getEntity());

		response.close();

		assertArrayEquals(expectedFile, actualFile);
	}

	@Test
	public void getFileFromNonFileSubmodelElement() throws FileNotFoundException, UnsupportedEncodingException, ClientProtocolException, IOException {
		CloseableHttpResponse response = BaSyxHttpTestUtils.executeGetOnURL(createSMEFileGetURL(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_PROPERTY_ID_SHORT));

		assertEquals(HttpStatus.PRECONDITION_FAILED.value(), response.getCode());
	}

	@Test
	public void getFileFromNotExistElement() throws FileNotFoundException, UnsupportedEncodingException, ClientProtocolException, IOException {
		CloseableHttpResponse response = BaSyxHttpTestUtils.executeGetOnURL(createSMEFileGetURL("ElementNotExist"));

		assertEquals(HttpStatus.NOT_FOUND.value(), response.getCode());
	}
	

	private CloseableHttpResponse updateElement(String url, String element) throws IOException {
		return BaSyxHttpTestUtils.executePutOnURL(url, element);
	}
	
	private String getJSONWithoutCursorInfo(String response) throws DatabindException, JacksonException  {
		return BaSyxHttpTestUtils.removeCursorFromJSON(response);
	}

	private CloseableHttpResponse requestOperationInvocation(String operationId, String parameters) throws IOException {
		return BaSyxHttpTestUtils.executePostOnURL(createSpecificSubmodelElementURL(operationId) + "/invoke", parameters);
	}

	private String createCollectionNestedIdShortPath(String idShort) {
		return DummySubmodelFactory.SUBMODEL_ELEMENT_COLLECTION_SIMPLE + "." + idShort;
	}

	private String createListNestedIdShortPath(int index) {
		return DummySubmodelFactory.SUBMODEL_ELEMENT_LIST_SIMPLE.concat("%5B" + index + "%5D");
	}

	private String wrapStringValue(String value) {
		// The value needs to be wrapped to ensure that it is correctly identified as
		// string and not parsed to another primitive, e.g., int
		return "\"" + value + "\"";
	}

	private CloseableHttpResponse writeSubmodelElementValue(String smeIdShort, String value) throws IOException {
		return BaSyxHttpTestUtils.executePatchOnURL(createSubmodelElementValueURL(smeIdShort), value);
	}

	private CloseableHttpResponse requestSubmodelElementValue(String smeIdShort) throws IOException {
		return BaSyxHttpTestUtils.executeGetOnURL(createSubmodelElementValueURL(smeIdShort));

	}

	private CloseableHttpResponse requestSubmodelValues() throws IOException {
		return BaSyxHttpTestUtils.executeGetOnURL(createSubmodelValueURL());
	}

	private String requestSubmodelElementsJSON() throws IOException, ParseException, ParseException {
		CloseableHttpResponse response = requestSubmodelElements();

		return BaSyxHttpTestUtils.getResponseAsString(response);
	}

	private String requestPaginatedSubmodelElementsJSON() throws IOException, ParseException, ParseException {
		CloseableHttpResponse response = requestPaginatedSubmodelElements();

		return BaSyxHttpTestUtils.getResponseAsString(response);
	}

	private CloseableHttpResponse requestSubmodelElement(String smeIdShort) throws IOException {
		return BaSyxHttpTestUtils.executeGetOnURL(createSpecificSubmodelElementURL(smeIdShort));
	}

	private String createSubmodelElementValueURL(String smeIdShort) {
		return createSpecificSubmodelElementURL(smeIdShort) + "/$value";
	}

	private String createSubmodelValueURL() {
		return getURL() + "/$value";
	}

	private String createSpecificSubmodelElementURL(String smeIdShortPath) {
		return getURL() + "/submodel-elements/" + smeIdShortPath;
	}

	private String createSubmodelElementsURL() {
		return getURL() + "/submodel-elements";
	}

	private String createPaginatedSubmodelElementsURL() {
		return getURL() + "/submodel-elements?limit=1&cursor=" + ENCODED_CURSOR;
	}

	private CloseableHttpResponse requestSubmodelElements() throws IOException {
		return BaSyxHttpTestUtils.executeGetOnURL(createSubmodelElementsURL());
	}

	private CloseableHttpResponse requestPaginatedSubmodelElements() throws IOException {
		return BaSyxHttpTestUtils.executeGetOnURL(createPaginatedSubmodelElementsURL());
	}

	private String getJSONValueAsString(String fileName) throws FileNotFoundException, IOException {
		return BaSyxHttpTestUtils.readJSONStringFromClasspath(fileName);
	}

	private CloseableHttpResponse uploadFileToSubmodelElement(String submodelElementIdShort) throws IOException {
		String fileName = DummySubmodelFactory.FILE_NAME;
		return uploadFileToSubmodelElement(submodelElementIdShort, fileName);
	}

	private CloseableHttpResponse uploadFileToSubmodelElement(String submodelElementIdShort, String fileName) throws IOException {
		return uploadFileToSubmodelElement(submodelElementIdShort, fileName, ContentType.IMAGE_PNG);
	}

	private CloseableHttpResponse uploadFileToSubmodelElement(String submodelElementIdShort, String fileName, ContentType contentType) throws IOException {
		CloseableHttpClient client = HttpClients.createDefault();

		java.io.File file = ResourceUtils.getFile("classpath:" + DummySubmodelFactory.FILE_NAME);

		HttpPut putRequest = createPutRequestWithFile(submodelElementIdShort, fileName, file, contentType);

		return executePutRequest(client, putRequest);
	}

	private HttpPut createPutRequestWithFile(String submodelElementIdShort, String fileName, java.io.File file, ContentType contentType) {
		HttpPut putRequest = new HttpPut(createSMEFileUploadURL(submodelElementIdShort, fileName));

		MultipartEntityBuilder builder = MultipartEntityBuilder.create();

		builder.addPart("file", new FileBody(file, contentType, fileName));
		builder.setContentType(ContentType.MULTIPART_FORM_DATA);

		HttpEntity multipart = builder.build();
		putRequest.setEntity(multipart);
		return putRequest;
	}

	private String createSMEFileUploadURL(String submodelElementIdShort, String fileName) {
		return getURL() + "/submodel-elements/" + submodelElementIdShort + "/attachment?fileName=" + fileName;
	}

	private String createSMEFileDeleteURL(String submodelElementIdShort) {
		return getURL() + "/submodel-elements/" + submodelElementIdShort + "/attachment";
	}

	private String createSMEFileGetURL( String submodelElementIdShort) {
		return getURL() + "/submodel-elements/" + submodelElementIdShort + "/attachment";
	}


	private CloseableHttpResponse executePutRequest(CloseableHttpClient client, HttpPut putRequest) throws IOException {
		CloseableHttpResponse response = client.execute(putRequest);

		HttpEntity responseEntity = response.getEntity();

		EntityUtils.consume(responseEntity);
		return response;
	}

	private byte[] readBytesFromClasspath(String fileName) throws FileNotFoundException, IOException {
		ClassPathResource classPathResource = new ClassPathResource(fileName);
		InputStream in = classPathResource.getInputStream();

		return in.readAllBytes();
	}
}
