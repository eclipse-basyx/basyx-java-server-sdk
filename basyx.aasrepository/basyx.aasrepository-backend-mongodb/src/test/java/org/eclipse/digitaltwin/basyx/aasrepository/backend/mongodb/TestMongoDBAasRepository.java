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

package org.eclipse.digitaltwin.basyx.aasrepository.backend.mongodb;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.util.List;

import org.eclipse.digitaltwin.aas4j.v3.model.AssetAdministrationShell;
import org.eclipse.digitaltwin.aas4j.v3.model.AssetInformation;
import org.eclipse.digitaltwin.aas4j.v3.model.AssetKind;
import org.eclipse.digitaltwin.aas4j.v3.model.Resource;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultAssetAdministrationShell;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultAssetInformation;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultResource;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultSpecificAssetId;
import org.eclipse.digitaltwin.basyx.aasrepository.AasRepository;
import org.eclipse.digitaltwin.basyx.aasrepository.AasRepositoryFactory;
import org.eclipse.digitaltwin.basyx.aasrepository.AasRepositorySuite;
import org.eclipse.digitaltwin.basyx.aasservice.AasService;
import org.eclipse.digitaltwin.basyx.aasservice.DummyAssetAdministrationShellFactory;
import org.eclipse.digitaltwin.basyx.common.mongocore.MongoDBUtilities;
import org.eclipse.digitaltwin.basyx.core.filerepository.FileMetadata;
import org.eclipse.digitaltwin.basyx.core.filerepository.FileRepository;
import org.eclipse.digitaltwin.basyx.core.pagination.PaginationInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.MongoTemplate;

/**
 * Integration Test for MongoDBAasRepository
 * 
 * Requires that a mongoDb server is running
 * 
 * @author schnicke, danish, kammognie, mateusmolina, despen
 *
 */
@SpringBootTest
public class TestMongoDBAasRepository extends AasRepositorySuite {

	@Autowired
	private FileRepository fileRepository;

	@Autowired
	private AasRepositoryFactory aasRepositoryFactory;

	@Autowired
	private MongoTemplate mongoTemplate;

	@Override
	protected AasRepository getAasRepository() {
		return aasRepositoryFactory.create();
	}

	@BeforeEach
	public void cleanup() {
		MongoDBUtilities.clearCollection(mongoTemplate, DummyAasRepositoryConfig.TEST_COLLECTION_NAME);
	}


	@Test
	public void matchesSpecificAssetIdNameAndValueInTheSameEntry() {
		var serial = new DefaultSpecificAssetId.Builder().name("serialNumber").value("SN-001").build();
		var plant = new DefaultSpecificAssetId.Builder().name("plantCode").value("PL-001").build();
		var otherSerial = new DefaultSpecificAssetId.Builder().name("serialNumber").value("SN-999").build();
		var otherPlant = new DefaultSpecificAssetId.Builder().name("plantCode").value("SN-001").build();
		var match = new DefaultAssetAdministrationShell.Builder().id("match")
				.assetInformation(new DefaultAssetInformation.Builder().assetKind(AssetKind.INSTANCE).specificAssetIds(List.of(serial, plant)).build()).build();
		var splitMatch = new DefaultAssetAdministrationShell.Builder().id("split")
				.assetInformation(new DefaultAssetInformation.Builder().assetKind(AssetKind.INSTANCE).specificAssetIds(List.of(otherSerial, otherPlant)).build()).build();
		AasRepository repo = getAasRepository(List.of(match, splitMatch));

		var firstPage = repo.getAllAas(List.of(serial), null, new PaginationInfo(1, null));
		assertEquals(List.of(match), firstPage.getResult());
		assertEquals(List.of(), repo.getAllAas(List.of(serial), null, new PaginationInfo(1, firstPage.getCursor())).getResult());
		assertEquals(List.of(match), repo.getAllAas(List.of(serial, plant), null, PaginationInfo.NO_LIMIT).getResult());
	}

	@Override
	protected AasService getAasServiceWithThumbnail() throws IOException {
		AssetAdministrationShell expected = DummyAssetAdministrationShellFactory.createForThumbnail();
		AasService aasServiceWithThumbnail = getAasService(expected);

		FileMetadata defaultThumbnail = new FileMetadata("dummyImgA.jpeg", "", createDummyImageIS_A());

		if (fileRepository.exists(defaultThumbnail.getFileName()))
			fileRepository.delete(defaultThumbnail.getFileName());

		String thumbnailFilePath = fileRepository.save(defaultThumbnail);

		Resource defaultResource = new DefaultResource.Builder().path(thumbnailFilePath).contentType("").build();
		AssetInformation defaultAasAssetInformation = aasServiceWithThumbnail.getAssetInformation();
		defaultAasAssetInformation.setDefaultThumbnail(defaultResource);

		aasServiceWithThumbnail.setAssetInformation(defaultAasAssetInformation);

		return aasServiceWithThumbnail;
	}

}
