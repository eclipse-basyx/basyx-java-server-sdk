/*******************************************************************************
 * Copyright (C) 2024 the Eclipse BaSyx Authors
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

package org.eclipse.digitaltwin.basyx.submodelservice;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.ByteArrayInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.apache.commons.io.FileUtils;
import org.apache.commons.io.FilenameUtils;
import org.apache.commons.lang3.NotImplementedException;
import org.eclipse.digitaltwin.aas4j.v3.model.*;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.*;
import org.eclipse.digitaltwin.basyx.core.exceptions.*;
import org.eclipse.digitaltwin.basyx.core.pagination.CursorResult;
import org.eclipse.digitaltwin.basyx.core.pagination.PaginationInfo;
import org.eclipse.digitaltwin.basyx.submodelservice.value.FileBlobValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.MultiLanguagePropertyValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.PropertyValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.RangeValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.SubmodelElementCollectionValue;
import org.junit.jupiter.api.Test;

/**
 * Testsuite for implementations of the SubmodelService interface
 * 
 * @author schnicke, danish, mateusmolina
 *
 */
public abstract class SubmodelServiceSuite {
	protected abstract SubmodelService getSubmodelService(Submodel submodel);

	/**
	 * SubmodelService independent way to check if a file exists in storage
	 *
	 * @param fileValue
	 * @return
	 */
	protected abstract boolean fileExistsInStorage(String fileValue);

	private static final String DUMMY_JSON_1 = "{\"name\":\"SampleJsonFile\",\"description\":\"A JSON file for verification\",\"version\":1}";
	private static final String DUMMY_JSON_2 = "{\"name\":\"SampleJsonFile\",\"description\":\"A JSON file for verification\",\"version\":2}";
	private static final String ID = "testId";

	@Test
	public void getSubmodel() {
		Submodel technicalData = DummySubmodelFactory.createTechnicalDataSubmodel();
		SubmodelService smService = getSubmodelService(technicalData);

		assertEquals(technicalData, smService.getSubmodel());
	}

	@Test
	public void getSubmodelElements() {
		Submodel technicalData = DummySubmodelFactory.createTechnicalDataSubmodel();
		SubmodelService smService = getSubmodelService(technicalData);

		assertTrue(technicalData.getSubmodelElements().containsAll(smService.getSubmodelElements(PaginationInfo.NO_LIMIT).getResult()));
	}

	@Test
	public void getSubmodelElement() {
		Submodel technicalData = DummySubmodelFactory.createTechnicalDataSubmodel();

		SubmodelElement smElement = getSubmodelService(technicalData).getSubmodelElement(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_PROPERTY_ID_SHORT);

		assertEquals(SubmodelServiceHelper.getDummySubmodelElement(technicalData, SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_PROPERTY_ID_SHORT), smElement);
	}

	@Test
	public void getNonExistingSubmodelElement() {
		assertThrows(ElementDoesNotExistException.class, () -> {
			Submodel technicalData = DummySubmodelFactory.createTechnicalDataSubmodel();

			getSubmodelService(technicalData).getSubmodelElement("nonExisting");
		});
	}

	@Test
	public void getDeepNestedSubmodelElement() {
		Submodel operationalData = DummySubmodelFactory.createOperationalDataSubmodelWithHierarchicalSubmodelElements();
		String idShortPath = generateNestedIdShortPath();
		SubmodelElement submodelElement = getSubmodelService(operationalData).getSubmodelElement(idShortPath);
		assertEquals(DummySubmodelFactory.SUBMODEL_ELEMENT_FIRST_ID_SHORT, submodelElement.getIdShort());
	}

	@Test
	public void getHierachicalSubmodelElementValue() {
		Submodel operationalData = DummySubmodelFactory.createOperationalDataSubmodelWithHierarchicalSubmodelElements();
		String idShortPath = generateIdShortPath();
		PropertyValue submodelElementValue = (PropertyValue) getSubmodelService(operationalData).getSubmodelElementValue(idShortPath);
		assertEquals(DummySubmodelFactory.SUBMODEL_OPERATIONAL_DATA_PROPERTY_VALUE, submodelElementValue.getValue());
	}

	@Test
	public void getHierarchicalSubmodelElementWhenFirstElementIsList() {
		Submodel operationalData = DummySubmodelFactory.createOperationalDataSubmodelWithHierarchicalSubmodelElements();

		List<SubmodelElement> submodelElementsList = new ArrayList<>();

		SubmodelElementList submodelElementList = new DefaultSubmodelElementList.Builder().orderRelevant(true).build();
		submodelElementList.setIdShort("testList");
		List<SubmodelElement> listElements = new ArrayList<>();
		Property testProperty = new DefaultProperty.Builder().idShort("propIdShort").category("cat1").value("123").valueType(DataTypeDefXsd.INTEGER).build();
		listElements.add(testProperty);
		submodelElementList.setValue(listElements);
		submodelElementsList.add(submodelElementList);

		operationalData.setSubmodelElements(submodelElementsList);
		SubmodelElement submodelElement = getSubmodelService(operationalData).getSubmodelElement("testList[0]");
		assertTrue(submodelElement instanceof Property);
	}

	@Test
	public void getHierarchicalSubmodelElementWithFirstAndSecondSameIdShort() {
		Submodel operationalData = DummySubmodelFactory.createOperationalDataSubmodelWithHierarchicalSubmodelElements();

		List<SubmodelElement> submodelElementsCollection = new ArrayList<>();

		SubmodelElementCollection submodelElementCollection = createDummySubmodelElementCollection("test");

		List<SubmodelElement> listElements = new ArrayList<>();
		Property testProperty = createDummyProperty("test");

		listElements.add(testProperty);
		submodelElementCollection.setValue(listElements);
		submodelElementsCollection.add(submodelElementCollection);
		operationalData.setSubmodelElements(submodelElementsCollection);

		SubmodelElement submodelElement = getSubmodelService(operationalData).getSubmodelElement("test.test");

		assertTrue(submodelElement instanceof DefaultProperty);
	}

	@Test
	public void getHierarchicalSubmodelElementFromEntity() {
		Submodel operationalData = DummySubmodelFactory.createOperationalDataSubmodelWithHierarchicalSubmodelElements();

		List<SubmodelElement> submodelElementsCollection = createHierarchicalSubmodelElement();

		operationalData.setSubmodelElements(submodelElementsCollection);

		SubmodelElement submodelElement = getSubmodelService(operationalData).getSubmodelElement("test.testList[0].testProperty");

		assertTrue(submodelElement instanceof DefaultProperty);
	}

	@Test
	public void getNonExistentHierachicalSubmodelElementValue() {
		assertThrows(ElementDoesNotExistException.class, () -> {
			Submodel operationalData = DummySubmodelFactory.createOperationalDataSubmodelWithHierarchicalSubmodelElements();
			String idShortPath = generateNonExistentIdShortPath();
			getSubmodelService(operationalData).getSubmodelElementValue(idShortPath);
		});
	}

	@Test
	public void setHierachicalSubmodelElementValue() {
		Submodel operationalData = DummySubmodelFactory.createOperationalDataSubmodelWithHierarchicalSubmodelElements();
		String idShortPath = generateIdShortPath();
		SubmodelService service = getSubmodelService(operationalData);
		PropertyValue expectedValue = new PropertyValue("205");
		service.setSubmodelElementValue(idShortPath, expectedValue);
		assertEquals(expectedValue.getValue(), ((PropertyValue) service.getSubmodelElementValue(idShortPath)).getValue());
	}

	@Test
	public void setNonExistentHierachicalSubmodelElementValue() {
		assertThrows(ElementDoesNotExistException.class, () -> {
			Submodel operationalData = DummySubmodelFactory.createOperationalDataSubmodelWithHierarchicalSubmodelElements();
			String idShortPath = generateNonExistentIdShortPath();
			getSubmodelService(operationalData).setSubmodelElementValue(idShortPath, new PropertyValue("205"));
		});
	}

	@Test
	public void getPropertyValue() {
		Submodel technicalData = DummySubmodelFactory.createTechnicalDataSubmodel();

		String expected = ((Property) SubmodelServiceHelper.getDummySubmodelElement(technicalData, SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_PROPERTY_ID_SHORT)).getValue();

		PropertyValue submodelElementValue = (PropertyValue) getSubmodelService(technicalData).getSubmodelElementValue(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_PROPERTY_ID_SHORT);

		assertEquals(expected, submodelElementValue.getValue());
	}

	@Test
	public void getNonExistingSubmodelElementValue() {
		assertThrows(ElementDoesNotExistException.class, () -> {
			Submodel technicalData = DummySubmodelFactory.createTechnicalDataSubmodel();

			getSubmodelService(technicalData).getSubmodelElementValue("nonExisting");
		});
	}

	@Test
	public void setPropertyValue() {
		Submodel technicalData = DummySubmodelFactory.createTechnicalDataSubmodel();
		SubmodelService smService = getSubmodelService(technicalData);

		String expected = "200";

		PropertyValue submodelElementValue = new PropertyValue(expected);

		smService.setSubmodelElementValue(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_PROPERTY_ID_SHORT, submodelElementValue);

		PropertyValue propertyElementValue = (PropertyValue) smService.getSubmodelElementValue(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_PROPERTY_ID_SHORT);

		assertEquals(expected, propertyElementValue.getValue());
	}

	@Test
	public void setSubmodelElementCollectionValueWithRejectedNestedValueLeavesCollectionUnchanged() {
		SubmodelService smService = getSubmodelService(DummySubmodelFactory.createTechnicalDataSubmodel());
		String idShortPath = SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_SUBMODEL_ELEMENT_COLLECTION_ID_SHORT;

		// FileData comes before MaxRotationSpeed (xs:integer), whose JSON boolean is rejected
		SubmodelElementCollectionValue value = new SubmodelElementCollectionValue(Map.of(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_FILE_ID_SHORT, new FileBlobValue("text/plain", "changed.txt"),
				SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_PROPERTY_ID_SHORT, new PropertyValue("true", PropertyValue.JsonType.BOOLEAN)));

		assertThrows(RuntimeException.class, () -> smService.setSubmodelElementValue(idShortPath, value));

		SubmodelElementCollectionValue actual = (SubmodelElementCollectionValue) smService.getSubmodelElementValue(idShortPath);
		assertEquals(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_FILE_VALUE, ((FileBlobValue) actual.getValue().get(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_FILE_ID_SHORT)).getValue());
	}

	@Test
	public void setNonExistingSubmodelElementValue() {
		assertThrows(ElementDoesNotExistException.class, () -> {
			Submodel technicalData = DummySubmodelFactory.createTechnicalDataSubmodel();

			String expected = "doesNotMatter";

			PropertyValue submodelElementValue = new PropertyValue(expected);

			getSubmodelService(technicalData).setSubmodelElementValue("nonExisting", submodelElementValue);
		});
	}

	@Test
	public void getRangeValue() {
		Submodel technicalData = DummySubmodelFactory.createTechnicalDataSubmodel();

		Range expected = ((Range) SubmodelServiceHelper.getDummySubmodelElement(technicalData, SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_RANGE_ID_SHORT));

		RangeValue retrievedValue = (RangeValue) getSubmodelService(technicalData).getSubmodelElementValue(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_RANGE_ID_SHORT);

		assertEquals(expected.getMin(), String.valueOf(retrievedValue.getMin()));

		assertEquals(expected.getMax(), String.valueOf(retrievedValue.getMax()));
	}

	@Test
	public void getMultiLanguagePropertyValue() {
		Submodel technicalData = DummySubmodelFactory.createTechnicalDataSubmodel();

		List<LangStringTextType> expectedValue = Arrays.asList(new DefaultLangStringTextType.Builder().text("Hello").language("en").build(), new DefaultLangStringTextType.Builder().text("Hallo").language("de").build());

		MultiLanguagePropertyValue submodelElementValue = (MultiLanguagePropertyValue) getSubmodelService(technicalData).getSubmodelElementValue(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_MULTI_LANG_PROP_ID_SHORT);

		assertEquals(expectedValue, submodelElementValue.getValue());
	}

	@Test
	public void getFileValue() {
		Submodel technicalData = DummySubmodelFactory.createTechnicalDataSubmodel();

		String expectedValue = ((File) SubmodelServiceHelper.getDummySubmodelElement(technicalData, SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_FILE_ID_SHORT)).getValue();

		FileBlobValue submodelElementValue = (FileBlobValue) getSubmodelService(technicalData).getSubmodelElementValue(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_FILE_ID_SHORT);

		assertEquals(expectedValue, submodelElementValue.getValue());
	}

	@Test
	public void createSubmodelElement() {
		Submodel technicalData = DummySubmodelFactory.createTechnicalDataSubmodel();
		Property property = new DefaultProperty();
		property.setIdShort("test123");
		property.setValue("205");

		SubmodelService submodelService = getSubmodelService(technicalData);
		submodelService.createSubmodelElement(property);

		SubmodelElement submodelEl = submodelService.getSubmodelElement("test123");
		assertEquals("test123", submodelEl.getIdShort());
	}

	@Test
	public void deleteSubmodelElement() {
		Submodel technicalData = DummySubmodelFactory.createTechnicalDataSubmodel();
		SubmodelService submodelService = getSubmodelService(technicalData);
		submodelService.deleteSubmodelElement(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_PROPERTY_ID_SHORT);

		try {
			submodelService.getSubmodelElement(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_PROPERTY_ID_SHORT);
			fail();
		} catch (ElementDoesNotExistException expected) {
		}
	}

	@Test
	public void createNestedSubmodelElement() {
		Submodel operationDataSubmodel = DummySubmodelFactory.createOperationalDataSubmodelWithHierarchicalSubmodelElements();
		SubmodelService submodelService = getSubmodelService(operationDataSubmodel);

		Property propertyInSmeCol = new DefaultProperty.Builder().idShort("test123").category("cat1").value("305").valueType(DataTypeDefXsd.INTEGER).build();

		Property propertyInSmeList = new DefaultProperty.Builder().idShort("test456").category("cat1").value("305").valueType(DataTypeDefXsd.INTEGER).build();

		String idShortPathPropertyInSmeCol = DummySubmodelFactory.SUBMODEL_OPERATIONAL_DATA_ELEMENT_COLLECTION_ID_SHORT;
		submodelService.createSubmodelElement(idShortPathPropertyInSmeCol, propertyInSmeCol);

		String idShortPathPropertyInSmeList = DummySubmodelFactory.SUBMODEL_OPERATIONAL_DATA_ELEMENT_COLLECTION_ID_SHORT + "." + DummySubmodelFactory.SUBMODEL_OPERATIONAL_DATA_ELEMENT_LIST_ID_SHORT;
		submodelService.createSubmodelElement(idShortPathPropertyInSmeList, propertyInSmeList);

		idShortPathPropertyInSmeCol = idShortPathPropertyInSmeCol.concat(".test123");
		SubmodelElement propertyInCollectionCreated = submodelService.getSubmodelElement(idShortPathPropertyInSmeCol);
		assertEquals("test123", propertyInCollectionCreated.getIdShort());

		idShortPathPropertyInSmeList = idShortPathPropertyInSmeList.concat("[1]");
		SubmodelElement propertyInSmeListCreated = submodelService.getSubmodelElement(idShortPathPropertyInSmeList);
		assertEquals("test456", propertyInSmeListCreated.getIdShort());
	}

	@Test
	public void updateNonFileSME() {
		Submodel technicalSubmodel = DummySubmodelFactory.createTechnicalDataSubmodel();
		SubmodelService submodelService = getSubmodelService(technicalSubmodel);

		String idShortPathPropertyInSmeCol = SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_SUBMODEL_ELEMENT_COLLECTION_ID_SHORT + "." + SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_PROPERTY_ID_SHORT;

		Property newProperty = SubmodelServiceHelper.createDummyProperty(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_PROPERTY_ID_SHORT, "arbitraryValue", DataTypeDefXsd.STRING);

		submodelService.updateSubmodelElement(idShortPathPropertyInSmeCol, newProperty);

		Property updatedProperty = (Property) submodelService.getSubmodelElement(idShortPathPropertyInSmeCol);

		assertEquals(newProperty, updatedProperty);
	}

	@Test
	public void updateNonNestedSME() {
		Submodel technicalSubmodel = DummySubmodelFactory.createTechnicalDataSubmodel();
		SubmodelService submodelService = getSubmodelService(technicalSubmodel);

		String idShortPath = "dummyProperty";

		Property property = createDummyProperty(idShortPath);
		submodelService.createSubmodelElement(property);

		Property expectedUpdatedProperty = SubmodelServiceHelper.createDummyProperty(idShortPath, "arbitraryValue", DataTypeDefXsd.STRING);
		submodelService.updateSubmodelElement(idShortPath, expectedUpdatedProperty);

		Property actualUpdatedProperty = (Property) submodelService.getSubmodelElement(idShortPath);
		assertEquals(expectedUpdatedProperty, actualUpdatedProperty);
	}

	@Test
	public void updateNonNestedSMEWithoutChange() {
		Submodel technicalSubmodel = DummySubmodelFactory.createTechnicalDataSubmodel();
		SubmodelService submodelService = getSubmodelService(technicalSubmodel);

		String idShortPath = "dummyProperty";

		Property property = createDummyProperty(idShortPath);
		submodelService.createSubmodelElement(property);

		submodelService.updateSubmodelElement(idShortPath, property);
	}

	@Test
	public void updateNonFileSMEWithFileSME() {
		Submodel technicalSubmodel = DummySubmodelFactory.createTechnicalDataSubmodel();
		SubmodelService submodelService = getSubmodelService(technicalSubmodel);

		String idShortPathPropertyInSmeCol = SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_SUBMODEL_ELEMENT_COLLECTION_ID_SHORT + "." + SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_PROPERTY_ID_SHORT;

		org.eclipse.digitaltwin.aas4j.v3.model.File newFileSME = SubmodelServiceHelper.createDummyFile(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_PROPERTY_ID_SHORT, "text/plain", "arbitraryFileValue");

		submodelService.updateSubmodelElement(idShortPathPropertyInSmeCol, newFileSME);

		org.eclipse.digitaltwin.aas4j.v3.model.File updatedFile = (org.eclipse.digitaltwin.aas4j.v3.model.File) submodelService.getSubmodelElement(idShortPathPropertyInSmeCol);

		assertEquals(newFileSME, updatedFile);
	}

	@Test
	public void updateNonExistingSME() {
		assertThrows(ElementDoesNotExistException.class, () -> {
			Submodel technicalSubmodel = DummySubmodelFactory.createTechnicalDataSubmodel();
			SubmodelService submodelService = getSubmodelService(technicalSubmodel);

			String idShortPathPropertyInSmeCol = SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_SUBMODEL_ELEMENT_COLLECTION_ID_SHORT + "." + "NonExistingSMEIdShort";

			Property newNonExistingProperty = SubmodelServiceHelper.createDummyProperty(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_PROPERTY_ID_SHORT, "arbitraryPropertyValue", DataTypeDefXsd.STRING);

			submodelService.updateSubmodelElement(idShortPathPropertyInSmeCol, newNonExistingProperty);
		});
	}

	@Test
	public void updateFileSMEWithNonFileSME() throws FileNotFoundException, IOException {
		Submodel technicalDataSubmodel = DummySubmodelFactory.createTechnicalDataSubmodel();
		SubmodelService submodelService = getSubmodelService(technicalDataSubmodel);

		String idShortPathPropertyInSmeCol = SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_SUBMODEL_ELEMENT_COLLECTION_ID_SHORT + "." + SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_FILE_ID_SHORT;

		submodelService.setFileValue(idShortPathPropertyInSmeCol, "jsonFile1.json", "application/json", getInputStreamOfDummyFile(DUMMY_JSON_1));

		String fileValue = ((File) submodelService.getSubmodelElement(idShortPathPropertyInSmeCol)).getValue();

		assertTrue(fileExistsInStorage(fileValue));

		Property newProperty = SubmodelServiceHelper.createDummyProperty(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_FILE_ID_SHORT, "4005", DataTypeDefXsd.INT);

		submodelService.updateSubmodelElement(idShortPathPropertyInSmeCol, newProperty);

		Property updatedProperty = (Property) submodelService.getSubmodelElement(idShortPathPropertyInSmeCol);

		assertEquals(newProperty, updatedProperty);
		assertFalse(fileExistsInStorage(fileValue));
	}

	@Test
	public void updateFileSMEWithFileSME() throws FileNotFoundException, IOException {
		Submodel technicalDataSubmodel = DummySubmodelFactory.createTechnicalDataSubmodel();
		SubmodelService submodelService = getSubmodelService(technicalDataSubmodel);

		String idShortPathPropertyInSmeCol = SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_SUBMODEL_ELEMENT_COLLECTION_ID_SHORT + "." + SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_FILE_ID_SHORT;

		submodelService.setFileValue(idShortPathPropertyInSmeCol, "jsonFile1.json", "application/json", getInputStreamOfDummyFile(DUMMY_JSON_1));

		assertStoredFileContentEquals(submodelService, idShortPathPropertyInSmeCol, DUMMY_JSON_1);

		File newFileSME = SubmodelServiceHelper.createDummyFile(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_FILE_ID_SHORT, "text/plain", "someArbitraryPlainText");
		submodelService.updateSubmodelElement(idShortPathPropertyInSmeCol, newFileSME);

		submodelService.setFileValue(idShortPathPropertyInSmeCol, "jsonFile2.json", "application/json", getInputStreamOfDummyFile(DUMMY_JSON_2));

		assertStoredFileContentEquals(submodelService, idShortPathPropertyInSmeCol, DUMMY_JSON_2);
	}

	@Test
	public void updateSMEInSubmodelElementList(){
		Submodel operationDataSubmodel = DummySubmodelFactory.createOperationalDataSubmodelWithHierarchicalSubmodelElements();
		SubmodelService submodelService = getSubmodelService(operationDataSubmodel);

		DefaultProperty submodelElement = (DefaultProperty) submodelService.getSubmodelElement(generateIdShortPath());

		String expectedValue = "1308";
		submodelElement.setValue(expectedValue);

		submodelService.updateSubmodelElement(generateIdShortPath(), submodelElement);

		DefaultProperty actualElement = (DefaultProperty) submodelService.getSubmodelElement(generateIdShortPath());

        assertEquals(expectedValue, actualElement.getValue());
	}

	@Test
	public void deleteNestedSubmodelElementInSubmodelElementCollection() {
		Submodel operationDataSubmodel = DummySubmodelFactory.createOperationalDataSubmodelWithHierarchicalSubmodelElements();
		SubmodelService submodelService = getSubmodelService(operationDataSubmodel);

		String idShortPathPropertyInSmeCol = DummySubmodelFactory.SUBMODEL_OPERATIONAL_DATA_ELEMENT_COLLECTION_ID_SHORT + "." + DummySubmodelFactory.SUBMODEL_ELEMENT_SECOND_ID_SHORT;

		submodelService.deleteSubmodelElement(idShortPathPropertyInSmeCol);

		try {
			submodelService.getSubmodelElement(idShortPathPropertyInSmeCol);
			fail();
		} catch (ElementDoesNotExistException expected) {
		}
	}

	@Test
	public void deleteNestedSubmodelElementInSubmodelElementList() {
		Submodel operationDataSubmodel = DummySubmodelFactory.createOperationalDataSubmodelWithHierarchicalSubmodelElements();
		SubmodelService submodelService = getSubmodelService(operationDataSubmodel);

		submodelService.deleteSubmodelElement(generateIdShortPath());

		try {
			submodelService.getSubmodelElement(generateIdShortPath());
			fail();
		} catch (ElementDoesNotExistException expected) {
		}
	}

	@Test
	public void getPaginatedSubmodelElement() {
		Submodel technicalData = DummySubmodelFactory.createTechnicalDataSubmodel();
		SubmodelService submodelService = getSubmodelService(technicalData);
		CursorResult<List<SubmodelElement>> cursorResult = submodelService.getSubmodelElements(new PaginationInfo(1, ""));
		assertEquals(1, cursorResult.getResult().size());
	}

	@Test
	public void paginationCursor() {
		Submodel technicalData = DummySubmodelFactory.createTechnicalDataSubmodel();
		SubmodelService submodelService = getSubmodelService(technicalData);
		CursorResult<List<SubmodelElement>> cursorResult = submodelService.getSubmodelElements(new PaginationInfo(1, SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_ANNOTATED_RELATIONSHIP_ELEMENT_ID_SHORT));
		assertEquals(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_BLOB_ID_SHORT, cursorResult.getCursor());
	}

	// Has to be overwritten if backend does not support operations
	@Test
	public void invokeOperation() {
		Submodel invokableSubmodel = DummySubmodelFactory.createSubmodelWithAllSubmodelElements();
		SubmodelService submodelService = getSubmodelService(invokableSubmodel);

		Property val = new DefaultProperty.Builder().idShort("in").value("2").build();

		OperationVariable[] result = submodelService.invokeOperation(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_OPERATION_ID, new OperationVariable[] { SubmodelServiceHelper.createOperationVariable(val) });

		Property ret = (Property) result[0].getValue();

		assertEquals("4", ret.getValue());
	}

	// Has to be overwritten if backend does not support operations
	@Test
	public void invokeNonOperation() {
		assertThrows(NotInvokableException.class, () -> {
			Submodel invokableSubmodel = DummySubmodelFactory.createSubmodelWithAllSubmodelElements();
			SubmodelService submodelService = getSubmodelService(invokableSubmodel);

			submodelService.invokeOperation(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_ANNOTATED_RELATIONSHIP_ELEMENT_ID_SHORT, new OperationVariable[0]);
		});
	}

	@Test
	public void deleteFileSubmodelElementDeletesFile() throws ElementDoesNotExistException, ElementNotAFileException, FileNotFoundException, IOException {
		Submodel technicalDataSubmodel = DummySubmodelFactory.createTechnicalDataSubmodel();
		SubmodelService submodelService = getSubmodelService(technicalDataSubmodel);

		submodelService.setFileValue(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_FILE_ID_SHORT, "jsonFile1.json", "application/json", getInputStreamOfDummyFile(DUMMY_JSON_1));

		SubmodelElement submodelElement = submodelService.getSubmodelElement(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_FILE_ID_SHORT);
		String fileValue = ((File) submodelElement).getValue();

		assertTrue(fileExistsInStorage(fileValue));

		submodelService.deleteSubmodelElement(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_FILE_ID_SHORT);

		assertFalse(fileExistsInStorage(fileValue));
	}

	@Test
	public void getFile() throws FileNotFoundException, IOException {
		Submodel technicalDataSubmodel = DummySubmodelFactory.createTechnicalDataSubmodel();
		SubmodelService submodelService = getSubmodelService(technicalDataSubmodel);
		String expectedFileExtension = "json";

		submodelService.setFileValue(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_FILE_ID_SHORT, "jsonFile1.json", "application/json", getInputStreamOfDummyFile(DUMMY_JSON_1));

		java.io.File retrievedValue = submodelService.getFileByPath(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_FILE_ID_SHORT);

		assertEquals(expectedFileExtension, getExtension(retrievedValue.getName()));
		assertStoredFileContentEquals(submodelService, SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_FILE_ID_SHORT, DUMMY_JSON_1);
	}

	@Test
	public void getFileByFilePath() throws IOException {
		Submodel technicalDataSubmodel = DummySubmodelFactory.createTechnicalDataSubmodel();
		SubmodelService submodelService = getSubmodelService(technicalDataSubmodel);

		submodelService.setFileValue(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_FILE_ID_SHORT, "jsonFile1.json", "application/json", getInputStreamOfDummyFile(DUMMY_JSON_1));

		String filePath = ((File)submodelService.getSubmodelElement(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_FILE_ID_SHORT)).getValue();

		InputStream retrievedValue = submodelService.getFileByFilePath(filePath);
		InputStream expectedValue = getInputStreamOfDummyFile(DUMMY_JSON_1);

		assertEquals(expectedValue.readAllBytes().length, retrievedValue.readAllBytes().length);

	}

	@Test
	public void getNonExistingFile() {
		assertThrows(FileDoesNotExistException.class, () -> {
			Submodel technicalDataSubmodel = DummySubmodelFactory.createTechnicalDataSubmodel();
			SubmodelService submodelService = getSubmodelService(technicalDataSubmodel);
			deleteFileIfExisted(submodelService, SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_FILE_ID_SHORT);

			submodelService.getFileByPath(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_FILE_ID_SHORT);
		});
	}

	@Test
	public void deleteFile() throws ElementDoesNotExistException, ElementNotAFileException, FileNotFoundException, IOException {
		Submodel technicalDataSubmodel = DummySubmodelFactory.createTechnicalDataSubmodel();
		SubmodelService submodelService = getSubmodelService(technicalDataSubmodel);

		submodelService.setFileValue(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_FILE_ID_SHORT, "jsonFile1.json", "application/json", getInputStreamOfDummyFile(DUMMY_JSON_1));

		submodelService.deleteFileValue(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_FILE_ID_SHORT);

		try {
			submodelService.getFileByPath(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_FILE_ID_SHORT);
			fail();
		} catch (FileDoesNotExistException expected) {
		}
	}

	@Test
	public void updateFile() throws ElementDoesNotExistException, ElementNotAFileException, FileNotFoundException, IOException {
		Submodel technicalDataSubmodel = DummySubmodelFactory.createTechnicalDataSubmodel();
		SubmodelService submodelService = getSubmodelService(technicalDataSubmodel);

		submodelService.setFileValue(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_FILE_ID_SHORT, "jsonFile1.json", "application/json", getInputStreamOfDummyFile(DUMMY_JSON_1));

		assertStoredFileContentEquals(submodelService, SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_FILE_ID_SHORT, DUMMY_JSON_1);

		submodelService.setFileValue(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_FILE_ID_SHORT, "jsonFile2.json", "application/json", getInputStreamOfDummyFile(DUMMY_JSON_2));

		assertStoredFileContentEquals(submodelService, SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_FILE_ID_SHORT, DUMMY_JSON_2);
	}

	@Test
	public void getFileFromNonFileSME() {
		assertThrows(ElementNotAFileException.class, () -> {
			Submodel technicalDataSubmodel = DummySubmodelFactory.createTechnicalDataSubmodel();
			SubmodelService submodelService = getSubmodelService(technicalDataSubmodel);

			submodelService.getFileByPath(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_MULTI_LANG_PROP_ID_SHORT);
		});
	}

	@Test
	public void deleteNonExistingFile() throws IOException {
		assertThrows(FileDoesNotExistException.class, () -> {
			Submodel technicalDataSubmodel = DummySubmodelFactory.createTechnicalDataSubmodel();
			SubmodelService submodelService = getSubmodelService(technicalDataSubmodel);
			deleteFileIfExisted(submodelService, SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_FILE_ID_SHORT);

			submodelService.deleteFileValue(SubmodelServiceHelper.SUBMODEL_TECHNICAL_DATA_FILE_ID_SHORT);
		});
	}

	@Test
	public void patchSubmodelElements() {

		List<SubmodelElement> submodelElements = buildDummySubmodelElements();
		Submodel submodel = buildDummySubmodelWithSmElement(ID, submodelElements);
		SubmodelService submodelService = getSubmodelService(submodel);

		List<SubmodelElement> submodelElementsPatch = buildDummySubmodelElementsToPatch();
		submodelService.patchSubmodelElements(submodelElementsPatch);

		Submodel patchedSubmodel = submodelService.getSubmodel();

		assertEquals(submodel.getSubmodelElements().size(), patchedSubmodel.getSubmodelElements().size());
		assertEquals(submodelElementsPatch, patchedSubmodel.getSubmodelElements());
	}

	@Test
	public void addEntityToEntity() {
		List<SubmodelElement> submodelElements = new ArrayList<>();
		Entity entity = new DefaultEntity.Builder().idShort("MainEntity").build();
		submodelElements.add(entity);
		Submodel submodel = buildDummySubmodelWithSmElement(ID, submodelElements);
		SubmodelService submodelService = getSubmodelService(submodel);

		Entity subEntity = new DefaultEntity.Builder().idShort("SubEntity").build();
		submodelService.createSubmodelElement("MainEntity", subEntity);


		Entity sub_subEntity = new DefaultEntity.Builder().idShort("Sub_SubEntity").build();
		submodelService.createSubmodelElement("MainEntity.SubEntity", sub_subEntity);

		SubmodelElement sme = submodelService.getSubmodelElement("MainEntity.SubEntity.Sub_SubEntity");
		assertEquals(sub_subEntity.getIdShort(), sme.getIdShort());
	}

	@Test
	public void addDataElementToARE(){
		List<SubmodelElement> submodelElements = new ArrayList<>();
		AnnotatedRelationshipElement topAre = new DefaultAnnotatedRelationshipElement.Builder().idShort("MainAre").build();
		Property property = createDummyProperty("Test");
		submodelElements.add(topAre);
		Submodel submodel = buildDummySubmodelWithSmElement(ID, submodelElements);
		SubmodelService submodelService = getSubmodelService(submodel);

		submodelService.createSubmodelElement("MainAre", property);
		SubmodelElement sme = submodelService.getSubmodelElement("MainAre.Test");
		assertEquals(sme.getIdShort(), sme.getIdShort());
	}

	@Test
	public void addNonDataElementToAre() {
		assertThrows(SubmodelElementNotADataElementException.class, () -> {
			List<SubmodelElement> submodelElements = new ArrayList<>();
			AnnotatedRelationshipElement topAre = new DefaultAnnotatedRelationshipElement.Builder().idShort("MainAre").build();
			AnnotatedRelationshipElement subAre = new DefaultAnnotatedRelationshipElement.Builder().idShort("SubAre").build();
			submodelElements.add(topAre);
			Submodel submodel = buildDummySubmodelWithSmElement(ID, submodelElements);
			SubmodelService submodelService = getSubmodelService(submodel);
			submodelService.createSubmodelElement("MainAre", subAre);
		});
	}

	protected Submodel buildDummySubmodelWithSmElement(String id, List<SubmodelElement> submodelElements) {
		return new DefaultSubmodel.Builder().id(id).submodelElements(submodelElements).build();
	}

	protected Submodel buildDummySubmodelWithNoSmElement(String id) {
		return new DefaultSubmodel.Builder().id(id).build();
	}

	protected List<SubmodelElement> buildDummySubmodelElements() {
		Property prop = new DefaultProperty.Builder().idShort("propId").value("propValue").build();
		File file = new DefaultFile.Builder().idShort("fileId").contentType("contentTypeValue").value("fileValue").build();

		return Arrays.asList(prop, file);
	}

	protected List<SubmodelElement> buildDummySubmodelElementsToPatch() {
		Property prop = new DefaultProperty.Builder().idShort("propId").value("propNewValue").build();
		File file = new DefaultFile.Builder().idShort("fileId").contentType("contentTypeNewValue").value("fileNewValue").build();

		return Arrays.asList(prop, file);
	}

	private void assertStoredFileContentEquals(SubmodelService submodelService, String fileIdShort, String content) throws IOException {
		java.io.File retrievedValue = submodelService.getFileByPath(fileIdShort);

		String actual = new String(FileUtils.openInputStream(retrievedValue).readAllBytes());

		assertEquals(content, actual);
	}

	private List<SubmodelElement> createHierarchicalSubmodelElement() {
		List<SubmodelElement> submodelElementsCollection = new ArrayList<>();

		SubmodelElementCollection submodelElementCollection = createDummySubmodelElementCollection("test");

		SubmodelElementList submodelElementList = createDummySubmodelElementList("testList");

		Property testProperty = createDummyProperty("testProperty");

		Entity entity = createDummyEntityWithStatement(testProperty, "entityIdShort");

		submodelElementList.setValue(Arrays.asList(entity));

		submodelElementCollection.setValue(Arrays.asList(submodelElementList));

		submodelElementsCollection.add(submodelElementCollection);

		return submodelElementsCollection;
	}

	private String generateIdShortPath() {
		return DummySubmodelFactory.SUBMODEL_OPERATIONAL_DATA_ELEMENT_COLLECTION_ID_SHORT + "." + DummySubmodelFactory.SUBMODEL_OPERATIONAL_DATA_ELEMENT_LIST_ID_SHORT + "[0]";
	}

	private String generateNonExistentIdShortPath() {
		return DummySubmodelFactory.SUBMODEL_OPERATIONAL_DATA_ELEMENT_COLLECTION_ID_SHORT + "." + DummySubmodelFactory.SUBMODEL_OPERATIONAL_DATA_ELEMENT_LIST_ID_SHORT + "[1]";
	}

	private String generateNestedIdShortPath() {
		String idShortPath = DummySubmodelFactory.SUBMODEL_ELEMENT_COLLECTION_TOP + "." + DummySubmodelFactory.SUBMODEL_ELEMENT_FIRST_LIST + "[0][0]." + DummySubmodelFactory.SUBMODEL_ELEMENT_FIRST_ID_SHORT;
		return idShortPath;
	}

	private DefaultSubmodelElementList createDummySubmodelElementList(String idShort) {
		return new DefaultSubmodelElementList.Builder().idShort(idShort).orderRelevant(true).build();
	}

	private SubmodelElementCollection createDummySubmodelElementCollection(String idShort) {
		return new DefaultSubmodelElementCollection.Builder().idShort(idShort).build();
	}

	private DefaultEntity createDummyEntityWithStatement(SubmodelElement submodelElement, String idShort) {
		return new DefaultEntity.Builder().idShort(idShort).category("cat1").statements(submodelElement).build();
	}

	private DefaultProperty createDummyProperty(String idShort) {
		return new DefaultProperty.Builder().idShort(idShort).category("cat1").value("123").valueType(DataTypeDefXsd.INTEGER).build();
	}

	private InputStream getInputStreamOfDummyFile(String fileContent) throws FileNotFoundException, IOException {
		return new ByteArrayInputStream(fileContent.getBytes());
	}

	private String getExtension(String filename) {
		return FilenameUtils.getExtension(filename);
	}

	private void deleteFileIfExisted(SubmodelService service, String idShort) {
		try {
			service.getFileByPath(idShort);
			service.deleteFileValue(idShort);
		} catch (FileDoesNotExistException e) {
			return;
		}

	}
}
