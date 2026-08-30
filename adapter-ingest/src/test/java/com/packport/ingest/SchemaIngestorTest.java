package com.packport.ingest;

import com.packport.core.diff.SchemaDiffEngine;
import com.packport.core.model.SchemaChangeType;
import com.packport.core.model.VersionId;
import com.packport.core.model.VersionKind;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SchemaIngestorTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void ingestsResourcesWithHashesProvenanceAndCanonicalIds() throws Exception {
        var schema = ingest("1.8.9", 1);

        assertEquals(VersionId.of("1.8.9"), schema.minecraftVersion());
        assertEquals("blocks", schema.textureDirectories().get(com.packport.core.model.ResourceCategory.BLOCKS));
        assertEquals(3, schema.resources().size());
        var stone = schema.resources().stream()
                .filter(resource -> resource.physicalPath().endsWith("textures/blocks/stone.png"))
                .findFirst()
                .orElseThrow();
        assertEquals("minecraft:blocks/stone", stone.semanticId());
        assertFalse(stone.contentHash().isBlank());
        assertEquals(stone.contentHash(), stone.semanticHash());
        assertTrue(schema.provenance().artifactHashes().containsKey("pack"));
    }

    @Test
    void detectsMovesAndLeavesSemanticChangesUnclassified() throws Exception {
        var oldSchema = ingest("1.8.9", 1);
        var newSchema = ingest("1.21.4", 46);

        var report = new SchemaDiffEngine().diff(oldSchema, newSchema);

        assertEquals(2, report.counts().get(SchemaChangeType.MOVED));
        assertEquals(1, report.counts().get(SchemaChangeType.SEMANTIC_CHANGED));
        assertTrue(report.hasUnclassifiedChanges());
        assertTrue(report.changes().stream().anyMatch(change ->
                change.type() == SchemaChangeType.SEMANTIC_CHANGED
                        && change.sourcePath().endsWith("textures/blocks/dirt.png")));
    }

    @Test
    void schemaFileCodecRoundTripsDeterministically() throws Exception {
        var schema = ingest("1.8.9", 1);
        Path output = temporaryDirectory.resolve("1.8.9.schema.json");
        Path secondOutput = temporaryDirectory.resolve("1.8.9-second.schema.json");

        SchemaFileCodec.write(schema, output);
        SchemaFileCodec.write(schema, secondOutput);

        assertEquals(schema, SchemaFileCodec.read(output));
        assertArrayEquals(Files.readAllBytes(output), Files.readAllBytes(secondOutput));
    }

    private static com.packport.core.model.VersionSchema ingest(String version, int packFormat) throws IOException {
        try {
            Path fixture = Path.of(SchemaIngestorTest.class.getResource("/vanilla/" + version).toURI());
            return new SchemaIngestor().ingest(new SchemaIngestRequest(
                    VersionId.of(version),
                    VersionKind.RELEASE,
                    packFormat,
                    fixture,
                    "test-fixture:" + version));
        } catch (URISyntaxException exception) {
            throw new IOException("Invalid fixture URI", exception);
        }
    }
}
