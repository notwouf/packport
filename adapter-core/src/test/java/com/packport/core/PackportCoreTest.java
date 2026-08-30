package com.packport.core;

import com.fasterxml.jackson.databind.JsonNode;
import com.packport.core.conversion.PackConverter;
import com.packport.core.detection.DefaultSourceVersionDetector;
import com.packport.core.model.MigrationOperation;
import com.packport.core.model.ResourceCategory;
import com.packport.core.model.VersionId;
import com.packport.core.pack.PackSnapshot;
import com.packport.core.pack.PackMetadataReader;
import com.packport.core.planning.DefaultMigrationPlanner;
import com.packport.core.planning.MigrationRequest;
import com.packport.core.schema.SchemaCatalog;
import com.packport.core.serialization.JsonCodec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.nio.file.StandardCopyOption;
import java.util.zip.ZipFile;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PackportCoreTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void detectsLegacyEightNinePackFromMultipleSignals() throws IOException {
        PackSnapshot pack = PackSnapshot.load(fixturePath());

        var result = new DefaultSourceVersionDetector().detect(pack);

        assertEquals(VersionId.of("1.8.9"), result.candidateVersion());
        assertTrue(result.confidence() >= 0.8);
        assertFalse(result.evidence().isEmpty());
    }

    @Test
    void producesDeterministicPlanWithSchemaDrivenTextureMoves() throws IOException {
        var planner = new DefaultMigrationPlanner(
                SchemaCatalog.builtIn(),
                new DefaultSourceVersionDetector());

        var plan = planner.plan(new MigrationRequest(
                fixturePath(),
                VersionId.of("1.21.4"),
                null,
                java.util.Set.of(),
                java.util.Set.of()));

        assertFalse(plan.hasErrors());
        assertEquals(VersionId.of("1.8.9"), plan.sourceVersion());
        assertEquals(VersionId.of("1.21.4"), plan.targetVersion());
        assertEquals(6, plan.summary().totalOperations());
        assertTrue(plan.operations().stream().anyMatch(operation ->
                operation.type().equals("MOVE_RESOURCE")
                        && operation.sourcePath().contains("textures/blocks/stone.png")
                        && operation.targetPath().contains("textures/block/stone.png")));
        assertTrue(plan.operations().stream().anyMatch(operation ->
                operation.type().equals("REWRITE_JSON_AST")
                        && operation.sourcePath().endsWith("diamond_sword.json")));
    }

    @Test
    void exportsStableZipWithoutChangingSourcePack(@TempDir Path outputDirectory) throws Exception {
        var catalog = SchemaCatalog.builtIn();
        var planner = new DefaultMigrationPlanner(catalog, new DefaultSourceVersionDetector());
        var request = new MigrationRequest(
                fixturePath(),
                VersionId.of("1.21.4"),
                null,
                java.util.Set.of(),
                java.util.Set.of());
        var plan = planner.plan(request);
        String sourceHash = PackSnapshot.load(fixturePath()).contentHash();
        Path output = outputDirectory.resolve("converted.zip");

        new PackConverter(catalog).convert(PackSnapshot.load(fixturePath()), plan, output);

        assertTrue(Files.isRegularFile(output));
        assertEquals(sourceHash, PackSnapshot.load(fixturePath()).contentHash());
        try (ZipFile zip = new ZipFile(output.toFile())) {
            assertTrue(zip.getEntry("assets/minecraft/textures/block/stone.png") != null);
            assertTrue(zip.getEntry("assets/minecraft/textures/item/diamond_sword.png") != null);
            assertTrue(zip.getEntry("assets/minecraft/models/item/diamond_sword.json") != null);
            assertTrue(zip.getEntry("assets/minecraft/textures/items/diamond_sword.png") == null);

            JsonNode metadata = JsonCodec.readTree(zip.getInputStream(zip.getEntry("pack.mcmeta")).readAllBytes());
            assertEquals(46, metadata.path("pack").path("pack_format").asInt());
            assertTrue(metadata.path("packport").path("adapted").asBoolean());
            assertEquals("1.8.9", metadata.path("packport").path("source_minecraft_version").asText());
            assertEquals("1.21.4", metadata.path("packport").path("target_minecraft_version").asText());
            assertTrue(metadata.path("pack").path("description").toString().contains("Packport source: 1.8.9"));
            String model = new String(zip.getInputStream(
                    zip.getEntry("assets/minecraft/models/item/diamond_sword.json")).readAllBytes());
            assertTrue(model.contains("item/diamond_sword"));
            assertFalse(model.contains("items/diamond_sword"));
        }
    }

    @Test
    void replacesMalformedMetadataObjectsWithoutDroppingProvenance(@TempDir Path directory) throws Exception {
        Path malformedPack = directory.resolve("malformed-pack");
        Files.createDirectories(malformedPack);
        Files.writeString(malformedPack.resolve("pack.mcmeta"),
                "{\"pack\":\"legacy\",\"packport\":17,\"custom\":true}",
                StandardCharsets.UTF_8);

        byte[] rewritten = PackMetadataReader.withPackFormatAndProvenance(
                PackSnapshot.load(malformedPack),
                46,
                VersionId.of("1.8.9"),
                VersionId.of("1.21.4"));
        JsonNode metadata = JsonCodec.readTree(rewritten);

        assertEquals(46, metadata.path("pack").path("pack_format").asInt());
        assertTrue(metadata.path("packport").path("adapted").asBoolean());
        assertTrue(metadata.path("custom").asBoolean());
    }

    @Test
    void itemFilterKeepsItemModelsAndDependenciesTogether() throws IOException {
        var planner = new DefaultMigrationPlanner(
                SchemaCatalog.builtIn(),
                new DefaultSourceVersionDetector());

        var plan = planner.plan(new MigrationRequest(
                fixturePath(),
                VersionId.of("1.21.4"),
                null,
                Set.of(ResourceCategory.ITEMS),
                Set.of()));

        assertFalse(plan.hasErrors());
        assertTrue(plan.operations().stream().anyMatch(operation ->
                operation.targetPath().endsWith("models/item/diamond_sword.json")));
        assertTrue(plan.operations().stream().anyMatch(operation ->
                operation.targetPath().endsWith("textures/item/diamond_sword.png")));
        assertTrue(plan.operations().stream().noneMatch(operation ->
                operation.targetPath().contains("blockstates/")));
    }

    @Test
    void rejectsUnsafeAndCaseCollidingZipEntries() throws Exception {
        Path unsafe = temporaryDirectory.resolve("unsafe.zip");
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(unsafe))) {
            zip.putNextEntry(new ZipEntry("../outside.txt"));
            zip.write("unsafe".getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }
        assertThrows(IOException.class, () -> PackSnapshot.load(unsafe));

        Path caseCollision = temporaryDirectory.resolve("case-collision.zip");
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(caseCollision))) {
            put(zip, "assets/minecraft/textures/block/Stone.png");
            put(zip, "assets/minecraft/textures/block/stone.png");
        }
        assertThrows(IOException.class, () -> PackSnapshot.load(caseCollision));
    }

    @Test
    void categoryFilterIncludesTransitiveModelTextureDependencies() throws Exception {
        Path filteredPack = temporaryDirectory.resolve("filtered-pack");
        try (var paths = Files.walk(fixturePath())) {
            for (Path source : paths.toList()) {
                Path relative = fixturePath().relativize(source);
                Path destination = filteredPack.resolve(relative);
                if (Files.isDirectory(source)) {
                    Files.createDirectories(destination);
                } else {
                    Files.createDirectories(destination.getParent());
                    Files.copy(source, destination, StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
        Path model = filteredPack.resolve("assets/minecraft/models/item/cross-category.json");
        Files.createDirectories(model.getParent());
        Files.writeString(model, "{\"textures\":{\"layer0\":\"block/stone\"}}", StandardCharsets.UTF_8);

        var planner = new DefaultMigrationPlanner(
                SchemaCatalog.builtIn(),
                new DefaultSourceVersionDetector());
        var plan = planner.plan(new MigrationRequest(
                filteredPack,
                VersionId.of("1.21.4"),
                null,
                Set.of(ResourceCategory.ITEMS),
                Set.of()));

        assertFalse(plan.hasErrors());
        assertTrue(plan.diagnostics().stream().anyMatch(diagnostic ->
                diagnostic.code().equals("FILTER_DEPENDENCY_INCLUDED")
                        && diagnostic.path().contains("textures/blocks/stone.png")));
        assertTrue(plan.operations().stream().anyMatch(operation ->
                operation.targetPath().endsWith("textures/block/stone.png")));
    }

    private static void put(ZipOutputStream zip, String path) throws IOException {
        zip.putNextEntry(new ZipEntry(path));
        zip.write(1);
        zip.closeEntry();
    }

    private static Path fixturePath() throws IOException {
        try {
            return Path.of(PackportCoreTest.class.getResource("/fixtures/legacy-pack").toURI());
        } catch (URISyntaxException exception) {
            throw new IOException("Invalid fixture URI", exception);
        }
    }
}
