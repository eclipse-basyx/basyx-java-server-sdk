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
package org.eclipse.digitaltwin.basyx.aasrepository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.fail;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

import org.eclipse.digitaltwin.aas4j.v3.model.AssetAdministrationShell;
import org.eclipse.digitaltwin.aas4j.v3.model.AssetInformation;
import org.eclipse.digitaltwin.aas4j.v3.model.KeyTypes;
import org.eclipse.digitaltwin.aas4j.v3.model.Reference;
import org.eclipse.digitaltwin.aas4j.v3.model.ReferenceTypes;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultAssetAdministrationShell;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultKey;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultReference;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultSpecificAssetId;
import org.eclipse.digitaltwin.basyx.aasservice.AasService;
import org.eclipse.digitaltwin.basyx.aasservice.AasServiceSuite;
import org.eclipse.digitaltwin.basyx.core.exceptions.*;
import org.eclipse.digitaltwin.basyx.core.pagination.CursorResult;
import org.eclipse.digitaltwin.basyx.core.pagination.PaginationInfo;
import org.junit.jupiter.api.Test;

/**
 * Testsuite for implementations of the AasRepository interface
 * 
 * @author schnicke, kammognie, mateusmolina, despen
 *
 */
public abstract class AasRepositorySuite extends AasServiceSuite {
	private static final String AAS_EMPTY_ID = " ";
	private static final String AAS_NULL_ID = null;

	protected abstract AasRepository getAasRepository();

	protected AasRepository getAasRepository(Collection<AssetAdministrationShell> shells) {
		AasRepository repo = getAasRepository();
		shells.forEach(repo::createAas);

		return repo;
	}
	@Test
	public void getDefaultAasRepositoryName() {
		assertEquals("aas-repo", getAasRepository().getName());
	}

	@Test
	public void allAasRetrieval() throws Exception {
		List<AssetAdministrationShell> expected = DummyAasFactory.createShells();
		AasRepository aasRepo = getAasRepository(expected);
		PaginationInfo pInfo = new PaginationInfo(2, null);
		Collection<AssetAdministrationShell> coll = aasRepo.getAllAas(null,null,pInfo).getResult();
		assertEquals(expected, coll);
	}

	@Test
	public void allAasRetrievalWithIdShort() throws Exception {
		List<AssetAdministrationShell> expected = DummyAasFactory.createShells();
		AasRepository aasRepo = getAasRepository(expected);
		PaginationInfo pInfo = new PaginationInfo(2, null);
		Collection<AssetAdministrationShell> coll = aasRepo.getAllAas(null, "aasAssetInfo", pInfo).getResult();
		assertEquals(1, coll.size());
		assertEquals(coll.toArray()[0], expected.get(1));
	}

	@Test
	public void allAasRetrievalWithGlobalAssetId() throws Exception {
		List<AssetAdministrationShell> expected = DummyAasFactory.createShells();
		AasRepository aasRepo = getAasRepository(expected);
		PaginationInfo pInfo = new PaginationInfo(2, null);
		Collection<AssetAdministrationShell> coll = aasRepo.getAllAas(Collections.singletonList(new DefaultSpecificAssetId.Builder().name("globalAssetId").value("assetIDTestKey").build()), null,pInfo).getResult();
		assertEquals(1, coll.size());
		assertEquals(coll.toArray()[0], expected.get(1));
	}

	@Test
	public void allAasRetrievalWithSpecificAssetId() throws Exception {
		List<AssetAdministrationShell> expected = DummyAasFactory.createShells();
		AasRepository aasRepo = getAasRepository(expected);
		PaginationInfo pInfo = new PaginationInfo(2, null);
		Collection<AssetAdministrationShell> coll = aasRepo.getAllAas(Collections.singletonList(new DefaultSpecificAssetId.Builder().name("testSpecificAssetId").value("testValue").build()), null,pInfo).getResult();
		assertEquals(1, coll.size());
		assertEquals(coll.toArray()[0], expected.get(1));
	}

	@Test
	public void allAasRetrievalWithGlobalAndSpecificAssetId() throws Exception {
		List<AssetAdministrationShell> expected = DummyAasFactory.createShells();
		AasRepository aasRepo = getAasRepository(expected);
		PaginationInfo pInfo = new PaginationInfo(2, null);
		Collection<AssetAdministrationShell> coll = aasRepo.getAllAas(Arrays.asList(new DefaultSpecificAssetId.Builder().name("testSpecificAssetId").value("testValue").build(),new DefaultSpecificAssetId.Builder().name("globalAssetId").value("assetIDTestKey").build()), null,pInfo).getResult();
		assertEquals(1, coll.size());
		assertEquals(coll.toArray()[0], expected.get(1));
	}

	@Test
	public void allAasRetrievalWithGlobalAndSpecificAssetIdAndIdShort() throws Exception {
		List<AssetAdministrationShell> expected = DummyAasFactory.createShells();
		AasRepository aasRepo = getAasRepository(expected);
		PaginationInfo pInfo = new PaginationInfo(2, null);
		Collection<AssetAdministrationShell> coll = aasRepo.getAllAas(Arrays.asList(new DefaultSpecificAssetId.Builder().name("testSpecificAssetId").value("testValue").build(),new DefaultSpecificAssetId.Builder().name("globalAssetId").value("assetIDTestKey").build()), "aasAssetInfo",pInfo).getResult();
		assertEquals(1, coll.size());
		assertEquals(coll.toArray()[0], expected.get(1));
	}

	@Test
	public void getAasByIdentifier() throws CollidingIdentifierException, ElementDoesNotExistException {
		AssetAdministrationShell expected = DummyAasFactory.createAasWithSubmodelReference();
		AasRepository aasRepo = getAasRepository(Collections.singleton(expected));
		AssetAdministrationShell retrieved = aasRepo.getAas(expected.getId());
		assertEquals(expected, retrieved);
	}

	@Test
	public void getNonExistingAasByIdentifier() {
		assertThrows(ElementDoesNotExistException.class, () -> {
			AasRepository aasRepo = getAasRepository();
			aasRepo.getAas("nonExisting");
		});
	}

	@Test
	public void createWithCollidingAasIdentifiers() {
		assertThrows(CollidingIdentifierException.class, () -> {
			AssetAdministrationShell colliding = DummyAasFactory.createAasWithSubmodelReference();
			AasRepository aasRepo = getAasRepository(Collections.singleton(colliding));
			aasRepo.createAas(colliding);
		});
	}
	
	@Test
	public void createWithEmptyAasIdentifier() {
		assertThrows(MissingIdentifierException.class, () -> {
			AasRepository aasRepo = getAasRepository();
			aasRepo.createAas(new DefaultAssetAdministrationShell.Builder().id(AAS_EMPTY_ID).build());
		});
	}
	
	@Test
	public void createWithNullAasIdentifier() {
		assertThrows(MissingIdentifierException.class, () -> {
			AasRepository aasRepo = getAasRepository();
			aasRepo.createAas(new DefaultAssetAdministrationShell.Builder().id(AAS_NULL_ID).build());
		});
	}

	@Test
	public void deleteAas() {
		AssetAdministrationShell toDelete = DummyAasFactory.createAasWithSubmodelReference();
		AasRepository aasRepo = getAasRepository(Collections.singleton(toDelete));
		aasRepo.deleteAas(toDelete.getId());

		try {
			aasRepo.getAas(toDelete.getId());
			fail();
		} catch (ElementDoesNotExistException expected) {
		}
	}

	@Test
	public void deleteNonExistingAas() {
		assertThrows(ElementDoesNotExistException.class, () -> {
			AasRepository aasRepo = getAasRepository();
			aasRepo.deleteAas("nonExisting");
		});
	}

	@Test
	public void getSubmodelReferencesOfNonExistingAas() {
		assertThrows(ElementDoesNotExistException.class, () -> {
			AasRepository aasRepo = getAasRepository();
			aasRepo.getSubmodelReferences("doesNotMatter", PaginationInfo.NO_LIMIT).getResult();
		});
	}

	@Test
	public void addSubmodelReferenceToNonExistingAas() {
		assertThrows(ElementDoesNotExistException.class, () -> {
			AasRepository aasRepo = getAasRepository();
			Reference reference = DummyAasFactory.createDummyReference(DummyAasFactory.DUMMY_SUBMODEL_ID);
			aasRepo.addSubmodelReference("doesNotMatter", reference);
		});
	}

	@Test
	public void duplicateSubmodelReference() {
		assertThrows(CollidingSubmodelReferenceException.class, () -> {
			AssetAdministrationShell aas = DummyAasFactory.createAasWithSubmodelReference();
			AasRepository aasRepo = getAasRepository(Collections.singleton(aas));
			Reference reference = DummyAasFactory.createDummyReference(DummyAasFactory.DUMMY_SUBMODEL_ID);
			aasRepo.addSubmodelReference(aas.getId(), reference);
		});
	}

	@Test
	public void removeSubmodelReferenceOfNonExistingAas() {
		assertThrows(ElementDoesNotExistException.class, () -> {
			AasRepository aasRepo = getAasRepository();

			aasRepo.removeSubmodelReference("nonExisting", "doesNotMatter");
		});
	}

	@Test
	public void updateAas() {
		AssetAdministrationShell aas = DummyAasFactory.createAasWithSubmodelReference();
		AasRepository aasRepo = getAasRepository(Collections.singleton(aas));

		List<Reference> submodelReferences = Arrays.asList(DummyAasFactory.createDummyReference("dummySubmodelId1"), DummyAasFactory.createDummyReference("dummySubmodelId2"));
		aas.setSubmodels(submodelReferences);

		aasRepo.updateAas(aas.getId(), aas);

		assertEquals(aas, aasRepo.getAas(aas.getId()));
	}

	@Test
	public void updateNonExistingAas() {
		assertThrows(ElementDoesNotExistException.class, () -> {
			AssetAdministrationShell aas = DummyAasFactory.createAasWithSubmodelReference();
			AasRepository aasRepo = getAasRepository();

			aasRepo.updateAas("nonExisting", aas);
		});
	}

	@Test
	public void updateExistingAasWithMismatchedIdentifier() {
		assertThrows(IdentificationMismatchException.class, () -> {
			AssetAdministrationShell aas = DummyAasFactory.createAasWithSubmodelReference();
			AasRepository aasRepo = getAasRepository(Collections.singleton(aas));

			AssetAdministrationShell aasOtherId = new DefaultAssetAdministrationShell.Builder().id("mismatchId").submodels(DummyAasFactory.createDummyReference(DummyAasFactory.DUMMY_SUBMODEL_ID)).build();

			aasRepo.updateAas(aas.getId(), aasOtherId);
		});
	}

	@Test
	public void getAssetInformation() {
		AssetAdministrationShell aas = DummyAasFactory.createAasWithAssetInformation();
		AasRepository aasRepo = getAasRepository(Collections.singleton(aas));

		assertEquals(aas.getAssetInformation(), aasRepo.getAssetInformation(aas.getId()));
	}

	@Test
	public void getAssetInformationOfNonExistingAas() {
		assertThrows(ElementDoesNotExistException.class, () -> {
			AasRepository aasRepo = getAasRepository();
			aasRepo.getAssetInformation("nonExisting");
		});
	}

	@Test
	public void setAssetInformation() {
		AssetAdministrationShell aas = DummyAasFactory.createAasWithAssetInformation();
		AasRepository aasRepo = getAasRepository(Collections.singleton(aas));

		AssetInformation assetInfo = DummyAasFactory.createDummyAssetInformation();
		aasRepo.setAssetInformation(aas.getId(), assetInfo);
		assertEquals(assetInfo, aasRepo.getAssetInformation(aas.getId()));
	}

	@Test
	public void setAssetInformationOfNonExistingAas() {
		assertThrows(ElementDoesNotExistException.class, () -> {
			AasRepository aasRepo = getAasRepository();
			aasRepo.setAssetInformation("nonExisting", DummyAasFactory.createDummyAssetInformation());
		});
	}

	@Test
	public void getPaginatedAssetAdministrationShell() {
		List<AssetAdministrationShell> expected = DummyAasFactory.createShells();
		AasRepository aasRepo = getAasRepository(expected);

		CursorResult<List<AssetAdministrationShell>> result = aasRepo.getAllAas(null,null,new PaginationInfo(1, null));
		List<AssetAdministrationShell> resultList = result.getResult();
		assertEquals(1, resultList.size());
		assertEquals(DummyAasFactory.AASWITHSUBMODELREF_ID, resultList.stream().findFirst().get().getId());
	}

	@Test
	public void getPaginatedAssetAdministrationShellIterating() {
		List<AssetAdministrationShell> expected = DummyAasFactory.createShells();
		AasRepository aasRepo = getAasRepository(expected);
		List<AssetAdministrationShell> retrieved = new ArrayList<>();

		CursorResult<List<AssetAdministrationShell>> result = aasRepo.getAllAas(null,null,new PaginationInfo(1, null));
		retrieved.addAll(result.getResult());

		String cursor = result.getCursor();
		result = aasRepo.getAllAas(null,null, new PaginationInfo(1, cursor));
		retrieved.addAll(result.getResult());

		assertEquals(expected, retrieved);
	}

	@Test
	public void advancesSubmodelReferencePaginationUsingTheReturnedCursor() {
		var first = new DefaultReference.Builder().type(ReferenceTypes.MODEL_REFERENCE)
				.keys(new DefaultKey.Builder().type(KeyTypes.SUBMODEL).value("urn:submodel:first").build()).build();
		var second = new DefaultReference.Builder().type(ReferenceTypes.MODEL_REFERENCE)
				.keys(new DefaultKey.Builder().type(KeyTypes.SUBMODEL).value("urn:submodel:second").build()).build();
		var shell = new DefaultAssetAdministrationShell.Builder().id("paginated-references").submodels(List.of(first, second)).build();
		AasRepository repo = getAasRepository(List.of(shell));

		var firstPage = repo.getSubmodelReferences(shell.getId(), new PaginationInfo(1, null));
		assertEquals(List.of(first), firstPage.getResult());

		var secondPage = repo.getSubmodelReferences(shell.getId(), new PaginationInfo(1, firstPage.getCursor()));
		assertEquals(List.of(second), secondPage.getResult());

		var lastPage = repo.getSubmodelReferences(shell.getId(), new PaginationInfo(1, secondPage.getCursor()));
		assertEquals(List.of(), lastPage.getResult());
		assertNull(lastPage.getCursor());
	}

	@Override
	public AasService getAasService(AssetAdministrationShell shell) {
		return new AasRepositoryAasServiceWrapper(getAasRepository(), shell);
	}
}
