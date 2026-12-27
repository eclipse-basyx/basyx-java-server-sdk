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

package org.eclipse.digitaltwin.basyx.submodelservice.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.Map;

import org.eclipse.digitaltwin.aas4j.v3.model.DataTypeDefXsd;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultProperty;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultSubmodelElementCollection;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultSubmodelElementList;
import org.eclipse.digitaltwin.basyx.deserialization.ValueOnlyJsonDeserializer;
import org.eclipse.digitaltwin.basyx.deserialization.factory.SubmodelElementCollectionValueDeserializationFactory;
import org.eclipse.digitaltwin.basyx.submodelservice.client.internal.SubmodelSpecificJsonMapperFactory;
import org.eclipse.digitaltwin.basyx.submodelservice.value.EntityValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.RangeValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.ReferenceElementValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.SpecificAssetIdValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.SubmodelElementCollectionValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.SubmodelElementListValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.SubmodelElementValue;
import org.eclipse.digitaltwin.basyx.submodelservice.value.ValueOnly;
import org.eclipse.digitaltwin.basyx.submodelservice.value.mapper.SubmodelElementListValueMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.module.SimpleModule;

class TestSubmodelSpecificJsonMapper {

	@Test
	void roundTripListEntriesWithRangeFields() {
		var mapper = new SubmodelSpecificJsonMapperFactory().create();
		String json = """
				{"Items":[{"min":5.5,"max":6.25}], "Ranges":[{"min":5,"max":6}]}
				""";
		var collection = (SubmodelElementCollectionValue) mapper.readValue(json, SubmodelElementValue.class);
		var ranges = (SubmodelElementListValue) collection.getValue().get("Ranges");

		assertInstanceOf(RangeValue.class, ranges.getSubmodelElementValues().get(0));
		assertEquals(mapper.readTree(json), mapper.readTree(mapper.writeValueAsString(collection)));
	}

	@Test
	void shorterPatchKeepsTheOriginalFieldsOfCopiedItems() {
		var mapper = new SubmodelSpecificJsonMapperFactory().create();
		String json = """
				[{"min":5.5,"max":6.25},{"min":9.5,"max":10.25}]
				""";
		var items = (SubmodelElementListValue) mapper.readValue(json, SubmodelElementValue.class);
		var patch = new SubmodelElementListValue(items.getSubmodelElementValues().subList(0, 1));
		var min = new DefaultProperty.Builder().idShort("min").valueType(DataTypeDefXsd.DOUBLE).value("0").build();
		var max = new DefaultProperty.Builder().idShort("max").valueType(DataTypeDefXsd.DOUBLE).value("1").build();
		var entry = new DefaultSubmodelElementCollection.Builder().value(List.of(min, max)).build();
		var elements = new DefaultSubmodelElementList.Builder().value(List.of(entry, new DefaultSubmodelElementCollection())).build();

		assertEquals(mapper.readTree(json).get(0), mapper.readTree(mapper.writeValueAsString(patch)).get(0));
		new SubmodelElementListValueMapper(elements).setValue(patch);
		assertEquals("5.5", min.getValue());
		assertEquals("6.25", max.getValue());
	}

	@Test
	void nestedEntitiesShareTheirDecodedStatementsWithTheCollectionView() {
		var mapper = new SubmodelSpecificJsonMapperFactory().create();
		String json = "[1]";
		for (int i = 0; i < 5; i++)
			json = """
					[{"entityType":"CoManagedEntity","statements":[{"Items":%s}]}]
					""".formatted(json);

		var list = (SubmodelElementListValue) mapper.readValue(json, SubmodelElementValue.class);
		for (int i = 0; i < 5; i++) {
			var entity = (EntityValue) list.getSubmodelElementValues().get(0);
			var fields = (SubmodelElementCollectionValue) list.useCollectionValue(0);
			var statements = (SubmodelElementListValue) fields.getValue().get("statements");
			var statement = (SubmodelElementCollectionValue) statements.getSubmodelElementValues().get(0);
			list = (SubmodelElementListValue) entity.getStatements().get(0).getSubmodelElementValue();
			assertSame(list, statement.getValue().get("Items"));
		}
	}

	private static class ChildReader extends ValueOnlyJsonDeserializer {
		int calls;

		@Override
		public ValueOnly deserialize(JsonParser parser, DeserializationContext context) {
			calls++;
			return super.deserialize(parser, context);
		}
	}

	@Test
	void checkEntityTypeBeforeReadingNestedStatements() {
		var reader = new ChildReader();
		var module = new SimpleModule().addDeserializer(ValueOnly.class, reader);
		var mapper = new SubmodelSpecificJsonMapperFactory().create().rebuild().addModule(module).build();
		String json = "[1]";
		for (int i = 0; i < 7; i++)
			json = """
					[{"statements":[{"Items":%s}],"entityType":"VendorType"}]
					""".formatted(json);

		var list = mapper.readValue(json, SubmodelElementValue.class);
		assertEquals(mapper.readTree(json), mapper.readTree(mapper.writeValueAsString(list)));
		assertEquals(0, reader.calls);
		mapper.readValue(json.replace("VendorType", "CoManagedEntity"), SubmodelElementValue.class);
		assertEquals(7, reader.calls);
	}

	@Test
	void decodeNestedAnnotationsOncePerLevel() {
		var reader = new ChildReader();
		var module = new SimpleModule().addDeserializer(ValueOnly.class, reader);
		var mapper = new SubmodelSpecificJsonMapperFactory().create().rebuild().addModule(module).build();
		String reference = """
				{"type":"ExternalReference","keys":[{"type":"GlobalReference","value":"urn:test"}]}
				""";
		String json = "[1]";
		for (int i = 0; i < 7; i++)
			json = """
					[{"annotation":[{"Items":%s}],"first":%s,"second":%s}]
					""".formatted(json, reference, reference);

		var list = mapper.readValue(json, SubmodelElementValue.class);
		assertEquals(7, reader.calls);
		assertEquals(mapper.readTree(json), mapper.readTree(mapper.writeValueAsString(list)));
	}

	@Test
	void aRejectedChildDoesNotRestartItsParentDecoders() {
		var reader = new ChildReader() {
			@Override
			public ValueOnly deserialize(JsonParser parser, DeserializationContext context) {
				var value = super.deserialize(parser, context);
				if (value.getIdShort().equals("Reject"))
					context.reportInputMismatch(ValueOnly.class, "Rejected child");
				return value;
			}
		};
		var module = new SimpleModule().addDeserializer(ValueOnly.class, reader);
		var mapper = new SubmodelSpecificJsonMapperFactory().create().rebuild().addModule(module).build();
		String json = """
				{"first":"a","second":"b"}
				""";
		for (int i = 0; i < 6; i++)
			json = """
					[{"entityType":"CoManagedEntity","statements":[{"Items":%s}]}]
					""".formatted(json);

		var decoded = mapper.readValue(json, SubmodelElementValue.class);
		assertEquals(mapper.readTree(json), mapper.readTree(mapper.writeValueAsString(decoded)));
		assertEquals(6, reader.calls);

		reader.calls = 0;
		String payload = json.replace("\"Items\":{", "\"Reject\":{");
		assertThrows(JacksonException.class, () -> mapper.readValue(payload, SubmodelElementValue.class));
		assertEquals(6, reader.calls);
	}

	@Test
	void preserveCollectionFieldsAlongsideEntityFields() {
		var mapper = new SubmodelSpecificJsonMapperFactory().create();
		String json = """
				[{"entityType":"CoManagedEntity","statements":[],"Units":[4,5]}]
				""";
		var list = (SubmodelElementListValue) mapper.readValue(json, SubmodelElementValue.class);
		var item = assertInstanceOf(SubmodelElementCollectionValue.class, list.getSubmodelElementValues().get(0));
		var units = (SubmodelElementListValue) item.getValue().get("Units");
		units.getSubmodelElementValues().set(0, mapper.readValue("6", SubmodelElementValue.class));

		assertEquals(mapper.readTree(json.replace("[4,5]", "[6,5]")), mapper.readTree(mapper.writeValueAsString(list)));
	}

	@Test
	void preserveEveryFieldOfAListNamedSpecificAssetIds() {
		var mapper = new SubmodelSpecificJsonMapperFactory().create();
		String json = """
				[{"entityType":"CoManagedEntity","statements":[],"specificAssetIds":[{"Value":4,"Tag":3}]}]
				""";
		var list = mapper.readValue(json, SubmodelElementValue.class);
		assertEquals(mapper.readTree(json), mapper.readTree(mapper.writeValueAsString(list)));
	}

	@ParameterizedTest
	@ValueSource(booleans = { true, false })
	void localAndSerializedWritesUseTheSameEditedStatements(boolean editAsCollection) {
		var mapper = new SubmodelSpecificJsonMapperFactory().create();
		String json = """
				[{"entityType":"CoManagedEntity","statements":[{"Label":1}]}]
				""";
		var list = (SubmodelElementListValue) mapper.readValue(json, SubmodelElementValue.class);
		var edited = mapper.readValue("2", SubmodelElementValue.class);
		var entity = (EntityValue) list.getSubmodelElementValues().get(0);
		if (editAsCollection) {
			var entry = (SubmodelElementCollectionValue) list.useCollectionValue(0);
			var statements = (SubmodelElementListValue) entry.getValue().get("statements");
			statements.getSubmodelElementValues().set(0, new SubmodelElementCollectionValue(Map.of("Label", edited)));
		} else {
			entity.getStatements().set(0, new ValueOnly("Label", edited));
		}

		var label = new DefaultProperty.Builder().idShort("Label").valueType(DataTypeDefXsd.INT).value("0").build();
		var statement = new DefaultSubmodelElementCollection.Builder().value(List.of(label)).build();
		var statements = new DefaultSubmodelElementList.Builder().idShort("statements").value(List.of(statement)).build();
		var type = new DefaultProperty.Builder().idShort("entityType").valueType(DataTypeDefXsd.STRING).build();
		var target = new DefaultSubmodelElementCollection.Builder().value(List.of(type, statements)).build();
		var elements = new DefaultSubmodelElementList.Builder().value(List.of(target)).build();
		assertEquals(mapper.readTree(json.replace("1", "2")), mapper.readTree(mapper.writeValueAsString(list)));
		var selected = list.getSubmodelElementValues().get(0);
		new SubmodelElementListValueMapper(elements).setValue(list);
		assertEquals("2", label.getValue());
		assertSame(selected, list.getSubmodelElementValues().get(0));
	}

	@Test
	void preserveExtraFieldsInReferenceShapedCollectionEntries() {
		var mapper = new SubmodelSpecificJsonMapperFactory().create();
		String json = """
				[{"type":"ExternalReference","keys":[{"type":"GlobalReference","value":"urn:key","Tag":3}]}]
				""";
		var list = mapper.readValue(json, SubmodelElementValue.class);
		assertEquals(mapper.readTree(json), mapper.readTree(mapper.writeValueAsString(list)));
	}

	@Test
	void useEditedSpecificAssetIdsWhenMappingToACollection() {
		var mapper = new SubmodelSpecificJsonMapperFactory().create();
		String json = """
				[{"entityType":"CoManagedEntity","statements":[],"specificAssetIds":[{"serial":"before"}]}]
				""";
		var list = (SubmodelElementListValue) mapper.readValue(json, SubmodelElementValue.class);
		var item = assertInstanceOf(EntityValue.class, list.getSubmodelElementValues().get(0));
		item.getSpecificAssetIds().set(0, new SpecificAssetIdValue("serial", "after", null));

		var stored = SubmodelElementCollectionValueDeserializationFactory.asCollection(item);
		assertEquals(mapper.readTree(json.replace("before", "after")), mapper.readTree(mapper.writeValueAsString(list)));
		assertEquals(mapper.readTree(mapper.writeValueAsString(list)).get(0), mapper.readTree(mapper.writeValueAsString(stored)));
	}

	@Test
	void serializeEditedReferenceListEntry() {
		var mapper = new SubmodelSpecificJsonMapperFactory().create();
		String json = """
				[{"type":"ExternalReference","keys":[{"type":"GlobalReference","value":"urn:old"}]}]
				""";
		var list = (SubmodelElementListValue) mapper.readValue(json, SubmodelElementValue.class);
		var item = (ReferenceElementValue) list.getSubmodelElementValues().get(0);
		item.getReferenceValue().getKeys().get(0).setValue("urn:new");

		var stored = SubmodelElementCollectionValueDeserializationFactory.asCollection(item);
		assertEquals(mapper.readTree(json.replace("urn:old", "urn:new")), mapper.readTree(mapper.writeValueAsString(list)));
		assertEquals(mapper.readTree(mapper.writeValueAsString(list)).get(0), mapper.readTree(mapper.writeValueAsString(stored)));
	}
}
