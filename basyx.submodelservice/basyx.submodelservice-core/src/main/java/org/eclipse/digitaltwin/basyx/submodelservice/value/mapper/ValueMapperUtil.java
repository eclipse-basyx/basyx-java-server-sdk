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

package org.eclipse.digitaltwin.basyx.submodelservice.value.mapper;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import org.eclipse.digitaltwin.aas4j.v3.model.AnnotatedRelationshipElement;
import org.eclipse.digitaltwin.aas4j.v3.model.BasicEventElement;
import org.eclipse.digitaltwin.aas4j.v3.model.Blob;
import org.eclipse.digitaltwin.aas4j.v3.model.Entity;
import org.eclipse.digitaltwin.aas4j.v3.model.File;
import org.eclipse.digitaltwin.aas4j.v3.model.MultiLanguageProperty;
import org.eclipse.digitaltwin.aas4j.v3.model.Property;
import org.eclipse.digitaltwin.aas4j.v3.model.Range;
import org.eclipse.digitaltwin.aas4j.v3.model.ReferenceElement;
import org.eclipse.digitaltwin.aas4j.v3.model.RelationshipElement;
import org.eclipse.digitaltwin.aas4j.v3.model.SubmodelElement;
import org.eclipse.digitaltwin.aas4j.v3.model.SubmodelElementCollection;
import org.eclipse.digitaltwin.aas4j.v3.model.SubmodelElementList;
import org.eclipse.digitaltwin.basyx.core.exceptions.ElementDoesNotExistException;
import org.eclipse.digitaltwin.basyx.deserialization.factory.SubmodelElementCollectionValueDeserializationFactory;
import org.eclipse.digitaltwin.basyx.submodelservice.value.AnnotatedRelationshipElementValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.BasicEventValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.EntityValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.FileBlobValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.MultiLanguagePropertyValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.PropertyValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.RangeValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.ReferenceElementValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.RelationshipElementValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.SubmodelElementCollectionValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.SubmodelElementListValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.SubmodelElementValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.ValueOnly;
import org.eclipse.digitaltwin.basyx.submodelservice.value.exception.SubmodelElementValueNotFoundException;
import org.eclipse.digitaltwin.basyx.submodelservice.value.factory.SubmodelElementValueMapperFactory;

/**
 * Helper class for ValueMapper
 * 
 * @author danish
 *
 */
public class ValueMapperUtil {
	
	private static final Map<Class<? extends SubmodelElement>, Class<? extends SubmodelElementValue>> SUBMODEL_ELEMENT_VALUE_MAP = Map.ofEntries(
            Map.entry(Property.class, PropertyValue.class),
            Map.entry(Range.class, RangeValue.class),
            Map.entry(MultiLanguageProperty.class, MultiLanguagePropertyValue.class),
            Map.entry(File.class, FileBlobValue.class),
			Map.entry(BasicEventElement.class, BasicEventValue.class),
            Map.entry(Blob.class, FileBlobValue.class),
            Map.entry(Entity.class, EntityValue.class),
            Map.entry(ReferenceElement.class, ReferenceElementValue.class),
            Map.entry(AnnotatedRelationshipElement.class, AnnotatedRelationshipElementValue.class),
            Map.entry(RelationshipElement.class, RelationshipElementValue.class),
            Map.entry(SubmodelElementCollection.class, SubmodelElementCollectionValue.class),
            Map.entry(SubmodelElementList.class, SubmodelElementListValue.class)
    );

	private ValueMapperUtil() {
		throw new IllegalStateException("Utility class");
	}

	/**
	 * Transforms the {@link SubmodelElement} into a new instance of
	 * {@link ValueOnly}
	 * 
	 * @param submodelElement
	 * @return ValueOnly
	 */
	public static ValueOnly toValueOnly(SubmodelElement submodelElement) {
		String idShort = submodelElement.getIdShort();
		SubmodelElementValue submodelElementValue = new SubmodelElementValueMapperFactory().create(submodelElement)
				.getValue();

		// Statements and annotations must retain the name when an empty reference is sent back.
		if (submodelElement instanceof ReferenceElement && submodelElementValue == null)
			submodelElementValue = new SubmodelElementCollectionValue(Map.of());

		return new ValueOnly(idShort, submodelElementValue);
	}

	/**
	 * Filters a {@link SubmodelElementValue} from {@link ValueOnly} that matches
	 * the corresponding {@link SubmodelElement}
	 * 
	 * @param submodelElement        
	 * @param valueOnlies            list of ValueOnly
	 * @return SubmodelElementValue  the matching submodel element value
	 * 
	 * @throws SubmodelElementValueNotFoundException
	 */
	public static SubmodelElementValue getSubmodelElementValue(SubmodelElement submodelElement,
			List<ValueOnly> valueOnlies) {
		Optional<ValueOnly> optionalValueOnly = valueOnlies.stream().parallel()
				.filter(filterMatchingValueOnly(submodelElement)).findAny();

		if (!optionalValueOnly.isPresent())
			throw new SubmodelElementValueNotFoundException(submodelElement.getIdShort());

		return optionalValueOnly.get().getSubmodelElementValue();
	}
	
	/**
	 * Creates a {@link ValueOnly} collection from the corresponding collection of {@link SubmodelElement}
	 * 
	 * @param submodelElements       collection of submodel elements
	 * @return valueOnlies           the created collection of value only
	 * 
	 */
	public static List<ValueOnly> createValueOnlyCollection(Collection<SubmodelElement> submodelElements) {
		return submodelElements.stream().map(ValueMapperUtil::toValueOnly).collect(Collectors.toList());
	}
		
	/**
	 * Updates the value of {@link SubmodelElement} with its corresponding {@link ValueOnly}
	 * 
	 * @param submodelElements       collection of submodel elements
	 * @param valueOnlies            list of value onlies
	 * 
	 */
	public static void setValueOfSubmodelElementWithValueOnly(Collection<? extends SubmodelElement> submodelElements, List<ValueOnly> valueOnlies) {
		if (valueOnlies == null)
			throw new IllegalArgumentException("Expected named ValueOnly entries");

		Map<String, SubmodelElementValue> updates = new LinkedHashMap<>();
		for (ValueOnly entry : valueOnlies) {
			if (entry == null)
				throw new IllegalArgumentException("Expected a named ValueOnly entry");
			if (updates.containsKey(entry.getIdShort()))
				throw new IllegalArgumentException("Duplicate idShort: " + entry.getIdShort());

			updates.put(entry.getIdShort(), entry.getSubmodelElementValue());
		}
		setValueOfSubmodelElementWithValueOnly(submodelElements, updates);
	}

	public static void setValueOfSubmodelElementWithValueOnly(Collection<? extends SubmodelElement> submodelElements, Map<String, SubmodelElementValue> valueOnlies) {
		Map<String, ? extends SubmodelElement> byIdShort = submodelElements.stream().collect(Collectors.toMap(SubmodelElement::getIdShort, Function.identity()));
		for (String idShort : valueOnlies.keySet())
			if (!byIdShort.containsKey(idShort))
				throw new ElementDoesNotExistException(idShort);

		valueOnlies.forEach((idShort, value) -> setNestedValue(byIdShort.get(idShort), value));
	}
	
	/**
	 * Updates supplied list positions starting at index zero. Omitted entries keep their values.
	 * 
	 * @param submodelElements          list of submodel elements
	 * @param submodelElementValues     list of submodel element values
	 * 
	 */
	public static void setValueOfSubmodelElementWithSubmodelElementValue(List<SubmodelElement> submodelElements, List<SubmodelElementValue> submodelElementValues) {
		if (submodelElementValues.size() > submodelElements.size())
			throw new ElementDoesNotExistException("[" + submodelElements.size() + "]");

		for (int i = 0; i < submodelElementValues.size(); i++)
			setNestedValue(submodelElements.get(i), submodelElementValues.get(i));
	}
	
	// The decoder keeps 5.0 and 1e2 as collection fields to preserve their original JSON.
	// Only a stored Range should convert the bounds to the integer representation of RangeValue.
	private static RangeValue toRangeValue(SubmodelElementCollectionValue fields) {
		var bounds = fields.getValue();
		if (bounds.size() != 2 || !(bounds.get("min") instanceof PropertyValue min) || !(bounds.get("max") instanceof PropertyValue max))
			throw new IllegalArgumentException("Expected min and max for Range");

		try {
			return new RangeValue(new BigDecimal(min.getValue()).intValueExact(), new BigDecimal(max.getValue()).intValueExact());
		} catch (NumberFormatException | ArithmeticException e) {
			throw new IllegalArgumentException("Range bounds must fit the integer representation of RangeValue", e);
		}
	}

	/**
	 * Maps the submodel elements ({@link SubmodelElement}) with its corresponding new instance of submodel element values ({@link SubmodelElementValue})
	 * 
	 * @param submodelElements                  list of submodel elements
	 * @return submodelElementValues            list of the mapped new instance of submodel element values
	 * 
	 */
	public static List<SubmodelElementValue> createSubmodelElementValues(List<SubmodelElement> submodelElements) {
		return submodelElements.stream().map(ValueMapperUtil::toSubmodelElementValue).collect(Collectors.toList());	
	}

	private static boolean isRelatedToSubmodelElement(SubmodelElement submodelElement, SubmodelElementValue submodelElementValue) {
		// Both annotated types extend their plain relationship counterparts.
		if ((submodelElement instanceof AnnotatedRelationshipElement) != (submodelElementValue instanceof AnnotatedRelationshipElementValue))
			return false;

		return SUBMODEL_ELEMENT_VALUE_MAP.entrySet().stream()
				.anyMatch(pair -> pair.getKey().isInstance(submodelElement) && pair.getValue().isInstance(submodelElementValue));
	}

	// Only the nested decoder checks that typed objects preserve all original collection fields.
	private static void setNestedValue(SubmodelElement submodelElement, SubmodelElementValue submodelElementValue) {
		// A reference without a value is represented by null or an empty object.
		if (submodelElement instanceof ReferenceElement reference && isEmptyReference(submodelElementValue)) {
			reference.setValue(null);
			return;
		}

		if (submodelElement instanceof SubmodelElementCollection)
			submodelElementValue = SubmodelElementCollectionValueDeserializationFactory.asCollection(submodelElementValue);
		else if (submodelElement instanceof Range && submodelElementValue instanceof SubmodelElementCollectionValue fields)
			submodelElementValue = toRangeValue(fields);

		setValue(submodelElement, submodelElementValue);
	}

	private static boolean isEmptyReference(SubmodelElementValue value) {
		return value == null || value instanceof PropertyValue property && property.getValue() == null
				|| value instanceof SubmodelElementCollectionValue fields && fields.getValue().isEmpty();
	}

	/**
	 * Applies a direct or nested ValueOnly update using the stored element to resolve ambiguous JSON shapes.
	 *
	 * @param submodelElement the element to update
	 * @param submodelElementValue the supplied value
	 */
	public static void setValue(SubmodelElement submodelElement, SubmodelElementValue submodelElementValue) {
		// The decoder reads [] and arrays of single-string objects as multilingual values.
		// For a list, each object instead describes a collection member by idShort.
		if (submodelElement instanceof SubmodelElementList && submodelElementValue instanceof MultiLanguagePropertyValue languages) {
			List<SubmodelElementValue> items = languages.getValue().stream()
					.map(entry -> new SubmodelElementCollectionValue(Map.of(entry.getLanguage(), new PropertyValue(entry.getText()))))
					.collect(Collectors.toList());
			submodelElementValue = new SubmodelElementListValue(items);
		}

		if (!isRelatedToSubmodelElement(submodelElement, submodelElementValue))
			throw new IllegalArgumentException("Incompatible value for " + submodelElement.getClass().getSimpleName());

		ValueMapper<SubmodelElementValue> valueMapper = getValueMapper(submodelElement);

		valueMapper.setValue(submodelElementValue);
	}
	
	private static Predicate<? super ValueOnly> filterMatchingValueOnly(SubmodelElement submodelElement) {
		return valueOnly -> submodelElement.getIdShort().equals(valueOnly.getIdShort());
	}
	
	private static SubmodelElementValue toSubmodelElementValue(SubmodelElement submodelElement) {
		ValueMapper<SubmodelElementValue> valueMapper = getValueMapper(submodelElement);
		
		return valueMapper.getValue();
	}
	
	private static ValueMapper<SubmodelElementValue> getValueMapper(SubmodelElement submodelElement) {
		return new SubmodelElementValueMapperFactory().create(submodelElement);
	}

}
