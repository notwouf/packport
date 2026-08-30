package com.packport.cli;

import com.packport.core.model.LogicalResource;
import com.packport.core.model.ResourceCategory;
import com.packport.core.model.ResourceSourceKind;
import com.packport.core.model.SchemaProvenance;
import com.packport.core.model.VersionId;
import com.packport.core.model.VersionKind;
import com.packport.core.model.VersionSchema;
import com.packport.ingest.SchemaFileCodec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PackportCliTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void diffReturnsBlockingExitCodeForUnclassifiedSemanticChange() throws Exception {
        Path source = temporaryDirectory.resolve("source.json");
        Path target = temporaryDirectory.resolve("target.json");
        SchemaFileCodec.write(schema("source", "source-value", "semantic-source"), source);
        SchemaFileCodec.write(schema("target", "target-value", "semantic-target"), target);

        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ByteArrayOutputStream errors = new ByteArrayOutputStream();
        int exitCode = PackportCli.run(
                new String[]{"diff", source.toString(), target.toString()},
                new PrintStream(output),
                new PrintStream(errors));

        assertEquals(3, exitCode);
        assertTrue(output.toString(StandardCharsets.UTF_8).contains("SEMANTIC_CHANGED"));
        assertTrue(errors.toString(StandardCharsets.UTF_8).isEmpty());
    }

    @Test
    void helpDocumentsOfficialIngestion() {
        ByteArrayOutputStream output = new ByteArrayOutputStream();

        int exitCode = PackportCli.run(
                new String[]{"--help"},
                new PrintStream(output),
                new PrintStream(new ByteArrayOutputStream()));

        assertEquals(0, exitCode);
        assertTrue(output.toString(StandardCharsets.UTF_8).contains("ingest-official"));
        assertTrue(output.toString(StandardCharsets.UTF_8).contains("--refresh-manifest"));
    }

    private static VersionSchema schema(String version, String value, String semanticHash) {
        return new VersionSchema(
                1,
                VersionId.of(version),
                VersionKind.RELEASE,
                1,
                new SchemaProvenance("cli-test", Map.of()),
                Map.of(),
                List.of(new LogicalResource(
                        "minecraft",
                        "minecraft:custom/test",
                        ResourceCategory.CUSTOM,
                        "assets/minecraft/custom/test.json",
                        ResourceSourceKind.VANILLA,
                        List.of(value),
                        value,
                        semanticHash,
                        "application/json")));
    }
}
