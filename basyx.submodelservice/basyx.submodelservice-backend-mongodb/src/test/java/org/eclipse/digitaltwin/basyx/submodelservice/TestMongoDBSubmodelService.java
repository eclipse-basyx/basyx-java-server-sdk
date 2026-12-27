/*******************************************************************************
 * Copyright (C) 2025 the Eclipse BaSyx Authors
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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.AdditionalAnswers.delegatesTo;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import org.eclipse.digitaltwin.aas4j.v3.dataformat.json.JsonDeserializer;
import org.eclipse.digitaltwin.aas4j.v3.model.AasSubmodelElements;
import org.eclipse.digitaltwin.aas4j.v3.model.DataTypeDefXsd;
import org.eclipse.digitaltwin.aas4j.v3.model.Property;
import org.eclipse.digitaltwin.aas4j.v3.model.Submodel;
import org.eclipse.digitaltwin.aas4j.v3.model.SubmodelElement;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultProperty;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultSubmodelElementCollection;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultSubmodelElementList;
import org.eclipse.digitaltwin.basyx.common.mongocore.MongoDBUtilities;
import org.eclipse.digitaltwin.basyx.core.exceptions.ConcurrentUpdateException;
import org.eclipse.digitaltwin.basyx.core.exceptions.ElementDoesNotExistException;
import org.eclipse.digitaltwin.basyx.core.filerepository.FileRepository;
import org.eclipse.digitaltwin.basyx.submodelservice.backend.MongoDbSubmodelOperations;
import org.eclipse.digitaltwin.basyx.submodelservice.value.MultiLanguagePropertyValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.PropertyValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.SubmodelElementCollectionValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.SubmodelElementListValue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.mongodb.core.MongoOperations;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.UpdateDefinition;

import com.mongodb.client.result.UpdateResult;

/**
 * Test for mongoDb submodel service backend
 * 
 * @author zhangzai, mateusmolina
 *
 */
@SpringBootTest
public class TestMongoDBSubmodelService extends SubmodelServiceSuite {

	static final String TEST_COLLECTION = "submodelServiceTestCollection";

	@Autowired
	private FileRepository fileRepository;

	@Autowired
	private SubmodelServiceFactory submodelServiceFactory;

	@Autowired
	private MongoTemplate mongoTemplate;

	@BeforeEach
	public void clear() {
		MongoDBUtilities.clearCollection(mongoTemplate, TEST_COLLECTION);
	}

	@Override
	protected SubmodelService getSubmodelService(Submodel submodel) {
		return submodelServiceFactory.create(submodel);
	}

	private Submodel createSubmodelWithLists() throws Exception {
		Submodel submodel = DummySubmodelFactory.createTechnicalDataSubmodel();
		String json = new ClassPathResource("CollectionWithLists.json").getContentAsString(StandardCharsets.UTF_8);
		submodel.getSubmodelElements().add(new JsonDeserializer().read(json, SubmodelElement.class));
		return submodel;
	}

	@Test
	public void patchDirectListPreservesOmittedEntries() throws Exception {
		SubmodelService service = getSubmodelService(createSubmodelWithLists());
		service.setSubmodelElementValue("Coll.Rows[1]", new SubmodelElementListValue(List.of(new PropertyValue("6"))));
		// The ValueOnly decoder also uses this type for [].
		service.setSubmodelElementValue("Coll.Rows[1]", new MultiLanguagePropertyValue(List.of()));

		assertEquals("6", ((Property) service.getSubmodelElement("Coll.Rows[1][0]")).getValue());
		assertEquals("5", ((Property) service.getSubmodelElement("Coll.Rows[1][1]")).getValue());
	}

	@Test
	public void patchLargeListWithoutSendingTheOldValueInTheWriteFilter() {
		// Each version fits in a MongoDB document, but sending both in one update exceeds 16 MiB.
		String text = "a".repeat(9 * 1024 * 1024);
		var property = new DefaultProperty.Builder().valueType(DataTypeDefXsd.STRING).value(text).build();
		var items = new DefaultSubmodelElementList.Builder().idShort("Items").typeValueListElement(AasSubmodelElements.PROPERTY)
				.valueTypeListElement(DataTypeDefXsd.STRING).value(List.of(property)).build();
		Submodel submodel = DummySubmodelFactory.createTechnicalDataSubmodel();
		submodel.getSubmodelElements().add(new DefaultSubmodelElementCollection.Builder().idShort("Coll").value(List.of(items)).build());
		SubmodelService service = getSubmodelService(submodel);

		var list = new SubmodelElementListValue(List.of(new PropertyValue("b" + text)));
		service.setSubmodelElementValue("Coll", new SubmodelElementCollectionValue(Map.of("Items", list)));
		assertEquals('b', ((Property) service.getSubmodelElement("Coll.Items[0]")).getValue().charAt(0));
	}

	@Test
	public void repeatedPatchConflictsFailWithoutOverwritingStoredValues() throws Exception {
		Submodel submodel = createSubmodelWithLists();
		SubmodelService service = getSubmodelService(submodel);
		MongoOperations competing = mock(MongoOperations.class, delegatesTo(mongoTemplate));
		doReturn(UpdateResult.acknowledged(0, 0L, null)).when(competing).updateFirst(any(Query.class), any(UpdateDefinition.class), eq(TEST_COLLECTION));

		MongoDbSubmodelOperations operations = new MongoDbSubmodelOperations(competing);
		SubmodelElementListValue list = new SubmodelElementListValue(List.of(new PropertyValue("3")));
		assertThrows(ConcurrentUpdateException.class, () -> operations.setSubmodelElementValue(submodel.getId(), "Coll", new SubmodelElementCollectionValue(Map.of("CLst", list))));
		verify(competing, times(3)).updateFirst(any(Query.class), any(UpdateDefinition.class), eq(TEST_COLLECTION));
		assertEquals("1", ((Property) service.getSubmodelElement("Coll.CLst[0]")).getValue());
	}

	@Test
	public void overlappingCollectionPatchesPreserveBothListUpdates() throws Exception {
		Submodel submodel = createSubmodelWithLists();
		SubmodelService service = getSubmodelService(submodel);

		// Commit a second PATCH after the first read but before its write, without relying on thread timing.
		MongoOperations first = mock(MongoOperations.class, delegatesTo(mongoTemplate));
		SubmodelElementListValue row = new SubmodelElementListValue(List.of(new PropertyValue("6")));
		SubmodelElementListValue rows = new SubmodelElementListValue(List.of(new SubmodelElementListValue(List.of()), row));
		doAnswer(call -> {
			service.setSubmodelElementValue("Coll", new SubmodelElementCollectionValue(Map.of("Rows", rows)));
			return mongoTemplate.updateFirst(call.getArgument(0, Query.class), call.getArgument(1, UpdateDefinition.class), TEST_COLLECTION);
		}).doAnswer(delegatesTo(mongoTemplate)).when(first).updateFirst(any(Query.class), any(UpdateDefinition.class), eq(TEST_COLLECTION));

		SubmodelElementListValue list = new SubmodelElementListValue(List.of(new PropertyValue("3")));
		new MongoDbSubmodelOperations(first).setSubmodelElementValue(submodel.getId(), "Coll", new SubmodelElementCollectionValue(Map.of("CLst", list)));

		assertEquals("3", ((Property) service.getSubmodelElement("Coll.CLst[0]")).getValue());
		assertEquals("6", ((Property) service.getSubmodelElement("Coll.Rows[1][0]")).getValue());
	}

	@Override
	@Test
	public void invokeOperation() {
		assertThrows(ElementDoesNotExistException.class, () ->
			super.invokeOperation());
	}

	@Override
	protected boolean fileExistsInStorage(String fileValue) {
		return fileRepository.exists(fileValue);
	}
}
