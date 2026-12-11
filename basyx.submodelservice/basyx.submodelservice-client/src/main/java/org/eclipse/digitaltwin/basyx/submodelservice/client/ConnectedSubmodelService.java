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


package org.eclipse.digitaltwin.basyx.submodelservice.client;

import java.io.File;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.List;

import org.apache.commons.lang3.NotImplementedException;
import org.eclipse.digitaltwin.aas4j.v3.model.OperationRequest;
import org.eclipse.digitaltwin.aas4j.v3.model.OperationResult;
import org.eclipse.digitaltwin.aas4j.v3.model.OperationVariable;
import org.eclipse.digitaltwin.aas4j.v3.model.Submodel;
import org.eclipse.digitaltwin.aas4j.v3.model.SubmodelElement;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultOperationRequest;
import org.eclipse.digitaltwin.basyx.client.internal.ApiException;
import org.eclipse.digitaltwin.basyx.core.exceptions.*;
import org.eclipse.digitaltwin.basyx.core.pagination.CursorResult;
import org.eclipse.digitaltwin.basyx.core.pagination.PaginationInfo;
import org.eclipse.digitaltwin.basyx.http.Base64UrlEncoder;
import org.eclipse.digitaltwin.basyx.submodelservice.SubmodelService;
import org.eclipse.digitaltwin.basyx.submodelservice.client.internal.SubmodelServiceApi;
import org.eclipse.digitaltwin.basyx.submodelservice.client.internal.SubmodelServiceApiFactory;
import org.eclipse.digitaltwin.basyx.submodelservice.value.AnnotatedRelationshipElementValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.EntityValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.PropertyValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.SubmodelElementCollectionValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.SubmodelElementListValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.SubmodelElementValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.ValueOnly;
import org.eclipse.digitaltwin.basyx.submodelservice.value.factory.SubmodelElementValueMapperFactory;
import org.eclipse.digitaltwin.basyx.submodelservice.value.mapper.ValueMapper;
import org.springframework.http.HttpStatus;

/**
 * Provides access to a Submodel Service on a remote server - regardless if it
 * is hosted on a Submodel Repository or standalone
 * 
 * @author schnicke, mateusmolina
 */
public class ConnectedSubmodelService implements SubmodelService {

	private SubmodelServiceApi serviceApi;

	private final SubmodelElementValueMapperFactory submodelElementValueMapperFactory;

	/**
	 * 
	 * @param submodelServiceUrl
	 *            the Url of the submodel service. Please note that for standalone
	 *            submodels the "/submodel" part has to be included
	 */
	public ConnectedSubmodelService(String submodelServiceUrl) {
		this.serviceApi = SubmodelServiceApiFactory.create(submodelServiceUrl);
		this.submodelElementValueMapperFactory = new SubmodelElementValueMapperFactory();
	}
	
	public ConnectedSubmodelService(SubmodelServiceApi submodelServiceApi) {
		this.serviceApi = submodelServiceApi;
		this.submodelElementValueMapperFactory = new SubmodelElementValueMapperFactory();
	}

	@Override
	public Submodel getSubmodel() {
		return serviceApi.getSubmodel("", "");
	}

	@Override
	public SubmodelElement getSubmodelElement(String idShortPath) throws ElementDoesNotExistException {
		try {
			return serviceApi.getSubmodelElementByPath(idShortPath, "", "");
		} catch (ApiException e) {
			throw mapExceptionSubmodelElementAccess(idShortPath, e);
		}
	}

	@Override
	public SubmodelElementValue getSubmodelElementValue(String idShortPath) throws ElementDoesNotExistException {
		try {
			return serviceApi.getSubmodelElementByPathValueOnly(idShortPath, "", "");
		} catch (ApiException e) {
			throw mapExceptionSubmodelElementAccess(idShortPath, e);
		}
	}

	@Override
	public void setSubmodelElementValue(String idShortPath, SubmodelElementValue value) throws ElementDoesNotExistException {
		if (containsPropertyValueWithoutJsonType(value)) {
			// ValueOnly needs the JSON type of each Property's valueType, which only the element knows
			ValueMapper<SubmodelElementValue> valueMapper = submodelElementValueMapperFactory.create(getSubmodelElement(idShortPath));
			valueMapper.setValue(value);
			value = valueMapper.getValue();
		}

		try {
			serviceApi.patchSubmodelElementByPathValueOnly(idShortPath, value, 0, "", "");
		} catch (ApiException e) {
			throw mapExceptionSubmodelElementAccess(idShortPath, e);
		}
	}

	private static boolean containsPropertyValueWithoutJsonType(SubmodelElementValue value) {
		if (value instanceof PropertyValue propertyValue)
			return propertyValue.getJsonType() == null;
		if (value instanceof SubmodelElementCollectionValue collectionValue)
			return collectionValue.getValue().values().stream().anyMatch(ConnectedSubmodelService::containsPropertyValueWithoutJsonType);
		if (value instanceof SubmodelElementListValue listValue)
			return listValue.getSubmodelElementValues().stream().anyMatch(ConnectedSubmodelService::containsPropertyValueWithoutJsonType);
		if (value instanceof EntityValue entityValue)
			return containsPropertyValueWithoutJsonType(entityValue.getStatements());
		if (value instanceof AnnotatedRelationshipElementValue annotatedValue)
			return containsPropertyValueWithoutJsonType(annotatedValue.getAnnotation());

		return false;
	}

	private static boolean containsPropertyValueWithoutJsonType(List<ValueOnly> valueOnlies) {
		return valueOnlies != null && valueOnlies.stream().anyMatch(valueOnly -> containsPropertyValueWithoutJsonType(valueOnly.getSubmodelElementValue()));
	}

	@Override
	public void createSubmodelElement(SubmodelElement submodelElement) {
		serviceApi.postSubmodelElement(submodelElement);
	}

	@Override
	public void createSubmodelElement(String idShortPath, SubmodelElement submodelElement) throws ElementDoesNotExistException {
		try {
			serviceApi.postSubmodelElementByPath(idShortPath, submodelElement);
		} catch (ApiException e) {
			throw mapExceptionSubmodelElementAccess(idShortPath, e);
		}
	}
	
	@Override
	public void updateSubmodelElement(String idShortPath, SubmodelElement submodelElement) throws ElementDoesNotExistException {
		try {
			serviceApi.putSubmodelElementByPath(idShortPath, submodelElement, "");
		} catch (ApiException e) {
			throw mapExceptionSubmodelElementAccess(idShortPath, e);
		}
	}

	@Override
	public void deleteSubmodelElement(String idShortPath) throws ElementDoesNotExistException {
		try {
			serviceApi.deleteSubmodelElementByPath(idShortPath);
		} catch (ApiException e) {
			throw mapExceptionSubmodelElementAccess(idShortPath, e);
		}
	}

	@Override
	public CursorResult<List<SubmodelElement>> getSubmodelElements(PaginationInfo pInfo) {
		String encodedCursor = pInfo.getCursor() == null ? null : Base64UrlEncoder.encode(pInfo.getCursor());
		return serviceApi.getAllSubmodelElements(pInfo.getLimit(), encodedCursor, null, null);
	}

	/**
	 * Invoke synchronously
	 */
	@Override
	public OperationVariable[] invokeOperation(String idShortPath, OperationVariable[] input) throws ElementDoesNotExistException {
		OperationRequest request = new DefaultOperationRequest.Builder().inputArguments(List.of(input)).build();
		try {
			OperationResult result = serviceApi.invokeOperation(idShortPath, request);

			return result.getOutputArguments().toArray(new OperationVariable[0]);
		} catch (ApiException e) {
			throw mapExceptionOperationExecution(idShortPath, e);
		}
	}

	@Override
	public void patchSubmodelElements(List<SubmodelElement> submodelElementList) {
		submodelElementList.forEach(this::patchSubmodelElement);
	}

	@Override
	public File getFileByPath(String idShortPath) throws ElementDoesNotExistException, ElementNotAFileException, FileDoesNotExistException {
		try {
			return serviceApi.getFileByPath(idShortPath);
		} catch (ApiException e) {
			throw mapExceptionFileAccess(idShortPath, e);
		}
	}

	@Override
	public InputStream getFileByPathAsStream(String idShortPath) throws ElementDoesNotExistException, ElementNotAFileException, FileDoesNotExistException {
		return openFileAndDeleteOnClose(getFileByPath(idShortPath));
	}

	@Override
	public void setFileValue(String idShortPath, String fileName, String contentType, InputStream inputStream) throws ElementDoesNotExistException, ElementNotAFileException {
		try {
			serviceApi.putFileByPath(idShortPath, fileName, contentType, inputStream);
		} catch (ApiException e) {
			throw mapExceptionFileAccess(idShortPath, e);
		}
	}

	@Override
	public void deleteFileValue(String idShortPath) throws ElementDoesNotExistException, ElementNotAFileException, FileDoesNotExistException {
		try {
			serviceApi.deleteFileByPath(idShortPath);
		} catch (ApiException e) {
			throw mapExceptionFileAccess(idShortPath, e);
		}
	}

	/**
	 * NOTE: This method is not implemented in the client
	 *
	 * @throws NotImplementedException Method not Implemented
	 *
	 * @param filePath
	 *            the path of the file
	 * @return NotImplementedException
	 */
	@Override
	public InputStream getFileByFilePath(String filePath) {
		throw new NotImplementedException("This Method is not implemented in the Client");
	}

	private static InputStream openFileAndDeleteOnClose(File file) {
		try {
			return new FilterInputStream(Files.newInputStream(file.toPath())) {
				@Override
				public void close() throws IOException {
					try {
						super.close();
					} finally {
						Files.deleteIfExists(file.toPath());
					}
				}
			};
		} catch (IOException e) {
			throw new FileHandlingException("Could not open file stream.", e);
		}
	}

	private RuntimeException mapExceptionFileAccess(String idShortPath, ApiException e) {
		if (e.getCode() == HttpStatus.NOT_FOUND.value())
			return new FileDoesNotExistException(idShortPath);

		if (e.getCode() == HttpStatus.PRECONDITION_FAILED.value())
			return new ElementNotAFileException(idShortPath);

		return e;
	}

	private RuntimeException mapExceptionSubmodelElementAccess(String idShortPath, ApiException e) {
		if (e.getCode() == HttpStatus.NOT_FOUND.value()) {
			return new ElementDoesNotExistException(idShortPath);
		}
		System.out.println(e.getMessage());
		if (e.getCode() == HttpStatus.BAD_REQUEST.value() && e.getMessage().contains("is not a Data Element")) {
			return new SubmodelElementNotADataElementException(idShortPath);
		}

		return e;
	}

	private RuntimeException mapExceptionOperationExecution(String idShortPath, ApiException e) {
		if (e.getCode() == HttpStatus.FAILED_DEPENDENCY.value())
			return new OperationDelegationException();

		if (e.getCode() == HttpStatus.METHOD_NOT_ALLOWED.value())
			return new NotInvokableException(idShortPath);

		return mapExceptionSubmodelElementAccess(idShortPath, e);
	}

	private void patchSubmodelElement(SubmodelElement submodelElement) {
		SubmodelElementValue seValue = submodelElementValueMapperFactory.create(submodelElement).getValue();
		setSubmodelElementValue(submodelElement.getIdShort(), seValue);
	}

}
