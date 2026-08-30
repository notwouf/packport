package com.packport.core;

import com.fasterxml.jackson.databind.JsonNode;
import com.packport.core.diff.SchemaDiffEngine;
import com.packport.core.model.LogicalResource;
import com.packport.core.model.MigrationClassification;
import com.packport.core.model.ResourceCategory;
import com.packport.core.model.ResourceSourceKind;
import com.packport.core.model.SchemaChange;
import com.packport.core.model.SchemaChangeType;
import com.packport.core.model.SchemaDiffReport;
import com.packport.core.model.SchemaProvenance;
import com.packport.core.model.VersionId;
import com.packport.core.model.VersionKind;
import com.packport.core.model.VersionSchema;
import com.packport.core.serialization.JsonCodec;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SchemaDiffEngineTest {
    private final SchemaDiffEngine engine = new SchemaDiffEngine();

    @Test
    void classifiesUniqueExactContentMoveAsAutomatic() {
        LogicalResource source = resource(
                "minecraft:item/foo",
                "assets/minecraft/textures/items/foo.png",
                "same-content",
                "same-semantics",
                List.of(),
                null);
        LogicalResource target = resource(
                "minecraft:item/foo",
                "assets/minecraft/textures/item/foo.png",
                "same-content",
                "same-semantics",
                List.of(),
                null);

        SchemaChange change = onlyChange(schema("1.8.9", source), schema("1.21.4", target));

        assertEquals(SchemaChangeType.MOVED, change.type());
        assertEquals(MigrationClassification.AUTO, change.classification());
        assertEquals(source.physicalPath(), change.sourcePath());
        assertEquals(target.physicalPath(), change.targetPath());
        assertTrue(change.evidence().contains("exact-content-hash"));
    }

    @Test
    void classifiesUniqueContentOnlyMoveAsAutomatic() {
        LogicalResource source = resource(
                "minecraft:legacy/foo",
                "assets/minecraft/textures/legacy/foo.png",
                "same-content",
                "same-semantics",
                List.of(),
                null);
        LogicalResource target = resource(
                "minecraft:modern/foo",
                "assets/minecraft/textures/modern/foo.png",
                "same-content",
                "same-semantics",
                List.of(),
                null);

        SchemaChange change = onlyChange(schema("1.8.9", source), schema("1.21.4", target));

        assertEquals(SchemaChangeType.MOVED, change.type());
        assertEquals(MigrationClassification.AUTO, change.classification());
        assertTrue(change.evidence().contains("exact-content-hash"));
        assertFalse(change.evidence().contains("logical-identity-changed"));
    }

    @Test
    void classifiesDifferentJsonFormattingAndObjectOrderAsEquivalent() throws IOException {
        LogicalResource source = resource(
                "minecraft:model/foo",
                "assets/minecraft/models/item/foo.json",
                "bytes-before",
                "semantic-before",
                List.of("minecraft:item/foo"),
                json("{\"textures\":{\"layer0\":\"minecraft:item/foo\"},\"parent\":\"minecraft:item/generated\"}"));
        LogicalResource target = resource(
                "minecraft:model/foo",
                "assets/minecraft/models/item/foo.json",
                "bytes-after",
                "semantic-after",
                List.of("minecraft:item/foo"),
                json("{\n  \"parent\": \"minecraft:item/generated\",\n  \"textures\": {\n    \"layer0\": \"minecraft:item/foo\"\n  }\n}"));

        SchemaChange change = onlyChange(schema("1.8.9", source), schema("1.21.4", target));

        assertEquals(SchemaChangeType.CONTENT_CHANGED, change.type());
        assertEquals(MigrationClassification.AUTO, change.classification());
        assertTrue(change.evidence().contains("json-ast-equivalent"));
        assertTrue(change.evidence().contains("semantic-hash-disagrees"));
        assertFalse(change.evidence().stream().anyMatch(value -> value.startsWith("json-pointer:")));
    }

    @Test
    void leavesUnknownJsonAstModificationUnclassified() throws IOException {
        LogicalResource source = resource(
                "minecraft:model/foo",
                "assets/minecraft/models/item/foo.json",
                "bytes-before",
                "semantic-before",
                List.of("minecraft:item/foo"),
                json("{\"display\":{\"gui\":{\"rotation\":[0,0,0]}}}"));
        LogicalResource target = resource(
                "minecraft:model/foo",
                "assets/minecraft/models/item/foo.json",
                "bytes-after",
                "semantic-after",
                List.of("minecraft:item/foo"),
                json("{\"display\":{\"gui\":{\"rotation\":[15,0,0]}}}"));

        SchemaDiffReport report = engine.diff(schema("1.8.9", source), schema("1.21.4", target));
        SchemaChange change = onlyChange(report);

        assertEquals(SchemaChangeType.SEMANTIC_CHANGED, change.type());
        assertNull(change.classification());
        assertTrue(report.hasUnclassifiedChanges());
        assertTrue(change.evidence().contains("json-pointer:/display/gui/rotation/0:replace"));
    }

    @Test
    void reportsAddedAndRemovedDependencyEdgesWithoutAutomaticClassification() {
        LogicalResource base = resource(
                "minecraft:base",
                "assets/minecraft/models/item/base.json",
                "base-content",
                "base-semantics",
                List.of(),
                null);
        LogicalResource dependency = resource(
                "minecraft:extra",
                "assets/minecraft/textures/item/extra.png",
                "extra-content",
                "extra-semantics",
                List.of(),
                null);
        LogicalResource sourceNode = resource(
                "minecraft:model/main",
                "assets/minecraft/models/item/main.json",
                "main-content",
                "main-semantics",
                List.of("minecraft:base"),
                null);
        LogicalResource targetNodeWithAddedDependency = resource(
                "minecraft:model/main",
                "assets/minecraft/models/item/main.json",
                "main-content",
                "main-semantics",
                List.of("minecraft:base", "minecraft:extra"),
                null);

        SchemaDiffReport added = engine.diff(
                schema("1.8.9", base, dependency, sourceNode),
                schema("1.21.4", base, dependency, targetNodeWithAddedDependency));
        SchemaChange addedChange = onlyChange(added);
        assertEquals(SchemaChangeType.SEMANTIC_CHANGED, addedChange.type());
        assertNull(addedChange.classification());
        assertTrue(addedChange.evidence().contains("dependency-added:minecraft:extra"));

        SchemaDiffReport removed = engine.diff(
                schema("1.8.9", base, dependency, targetNodeWithAddedDependency),
                schema("1.21.4", base, dependency, sourceNode));
        SchemaChange removedChange = onlyChange(removed);
        assertEquals(SchemaChangeType.SEMANTIC_CHANGED, removedChange.type());
        assertNull(removedChange.classification());
        assertTrue(removedChange.evidence().contains("dependency-removed:minecraft:extra"));
    }

    @Test
    void reportsAmbiguousMoveAsUnclassifiedInsteadOfChoosingFirstCandidate() {
        LogicalResource source = resource(
                "minecraft:legacy/foo",
                "assets/minecraft/textures/legacy/foo.png",
                "collision",
                "collision",
                List.of(),
                null);
        LogicalResource targetA = resource(
                "minecraft:modern/a",
                "assets/minecraft/textures/modern/a.png",
                "collision",
                "collision",
                List.of(),
                null);
        LogicalResource targetB = resource(
                "minecraft:modern/b",
                "assets/minecraft/textures/modern/b.png",
                "collision",
                "collision",
                List.of(),
                null);

        SchemaDiffReport report = engine.diff(
                schema("1.8.9", source),
                schema("1.21.4", targetB, targetA));

        assertTrue(report.hasUnclassifiedChanges());
        assertEquals(3, report.changes().size());
        assertTrue(report.changes().stream().allMatch(change -> change.classification() == null));
        assertTrue(report.changes().stream().anyMatch(change -> change.evidence().contains("ambiguous-match")));
    }

    @Test
    void doesNotHideUnavailableHashesBehindAnAutomaticMove() {
        LogicalResource source = resource(
                "minecraft:item/foo",
                "assets/minecraft/textures/items/foo.png",
                "",
                "",
                List.of(),
                null);
        LogicalResource target = resource(
                "minecraft:item/foo",
                "assets/minecraft/textures/item/foo.png",
                "known-content",
                "known-semantics",
                List.of(),
                null);

        SchemaChange change = onlyChange(schema("1.8.9", source), schema("1.21.4", target));

        assertEquals(SchemaChangeType.SEMANTIC_CHANGED, change.type());
        assertNull(change.classification());
        assertTrue(change.evidence().contains("content-hash-unavailable"));
        assertTrue(change.evidence().contains("semantic-hash-unavailable"));
    }

    @Test
    void reportOrderIsIndependentFromResourceInputOrder() throws IOException {
        LogicalResource movedSource = resource(
                "minecraft:item/foo",
                "assets/minecraft/textures/items/foo.png",
                "same-content",
                "same-semantics",
                List.of(),
                null);
        LogicalResource movedTarget = resource(
                "minecraft:item/foo",
                "assets/minecraft/textures/item/foo.png",
                "same-content",
                "same-semantics",
                List.of(),
                null);
        LogicalResource jsonSource = resource(
                "minecraft:model/foo",
                "assets/minecraft/models/item/foo.json",
                "bytes-before",
                "same-semantics",
                List.of(),
                json("{\"a\":1,\"b\":2}"));
        LogicalResource jsonTarget = resource(
                "minecraft:model/foo",
                "assets/minecraft/models/item/foo.json",
                "bytes-after",
                "same-semantics",
                List.of(),
                json("{\"b\":2,\"a\":1}"));

        SchemaDiffReport first = engine.diff(
                schema("1.8.9", movedSource, jsonSource),
                schema("1.21.4", movedTarget, jsonTarget));
        SchemaDiffReport second = engine.diff(
                schema("1.8.9", jsonSource, movedSource),
                schema("1.21.4", jsonTarget, movedTarget));

        assertEquals(first, second);
        assertEquals(JsonCodec.writeString(first), JsonCodec.writeString(second));
    }

    private static SchemaChange onlyChange(VersionSchema source, VersionSchema target) {
        return onlyChange(new SchemaDiffEngine().diff(source, target));
    }

    private static SchemaChange onlyChange(SchemaDiffReport report) {
        assertEquals(1, report.changes().size(), () -> "Unexpected changes: " + report.changes());
        return report.changes().get(0);
    }

    private static LogicalResource resource(
            String semanticId,
            String physicalPath,
            String contentHash,
            String semanticHash,
            List<String> dependencies,
            JsonNode canonicalJson
    ) {
        return new LogicalResource(
                "minecraft",
                semanticId,
                ResourceCategory.MODELS,
                physicalPath,
                ResourceSourceKind.VANILLA,
                dependencies,
                contentHash,
                semanticHash,
                canonicalJson == null ? "application/octet-stream" : "application/json",
                canonicalJson);
    }

    private static JsonNode json(String value) throws IOException {
        return JsonCodec.readTree(value.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private static VersionSchema schema(String version, LogicalResource... resources) {
        return new VersionSchema(
                1,
                VersionId.of(version),
                VersionKind.RELEASE,
                1,
                new SchemaProvenance("m2-diff-test", Map.of()),
                Map.of(),
                List.of(resources));
    }
}
