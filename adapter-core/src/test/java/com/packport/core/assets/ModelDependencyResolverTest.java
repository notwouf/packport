package com.packport.core.assets;

import com.fasterxml.jackson.databind.JsonNode;
import com.packport.core.model.DiagnosticSeverity;
import com.packport.core.pack.PackSnapshot;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModelDependencyResolverTest {
    private static final String NAMESPACE = "minecraft";

    @TempDir
    Path temporaryDirectory;

    @Test
    void resolvesParentInheritanceAndChildTextureVariables() {
        ModelId parent = ModelId.of(NAMESPACE, "item/base");
        ModelId child = ModelId.of(NAMESPACE, "item/child");
        TextureId childTexture = TextureId.of(NAMESPACE, "item/child");

        InMemoryAssetRepository repository = InMemoryAssetRepository.builder()
                .model(parent, """
                        {"textures":{"particle":"#layer0"}}
                        """)
                .model(child, """
                        {"parent":"item/base","textures":{"layer0":"item/child"}}
                        """)
                .texture(childTexture)
                .texture(TextureId.of(NAMESPACE, "particle"))
                .build();

        ModelResolutionResult result = new ModelDependencyResolver(repository).resolve(child);

        assertFalse(result.hasErrors());
        ResolvedModel resolved = result.model().orElseThrow();
        assertEquals(List.of(child, parent), resolved.inheritanceChain());
        assertEquals(List.of(parent), resolved.modelDependencies());
        assertEquals(childTexture, resolved.texture("layer0").orElseThrow());
        assertEquals(childTexture, resolved.texture("particle").orElseThrow());
        assertEquals(List.of(childTexture), resolved.textureDependencies());
        assertEquals("item/base", resolved.sourceJson().path("parent").asText());
    }

    @Test
    void reportsMissingParentTextureAndTextureVariable() {
        ModelId root = ModelId.of(NAMESPACE, "item/missing-dependencies");
        InMemoryAssetRepository repository = InMemoryAssetRepository.builder()
                .model(root, """
                        {"parent":"item/does_not_exist","textures":{"layer0":"item/does_not_exist","particle":"#unknown"}}
                        """)
                .build();

        ModelResolutionResult result = new ModelDependencyResolver(repository).resolve(root);
        Set<String> codes = result.diagnostics().stream()
                .map(AssetDiagnostic::code)
                .collect(Collectors.toSet());

        assertTrue(result.model().isPresent(), "A valid root model should remain available for diagnostics");
        assertTrue(result.hasErrors());
        assertTrue(codes.contains("PARENT_MISSING"));
        assertTrue(codes.contains("TEXTURE_MISSING"));
        assertTrue(codes.contains("TEXTURE_REFERENCE_MISSING"));
        assertTrue(result.diagnostics().stream().allMatch(diagnostic ->
                diagnostic.severity() == DiagnosticSeverity.ERROR));
    }

    @Test
    void reportsParentAndTextureReferenceCyclesDeterministically() {
        ModelId first = ModelId.of(NAMESPACE, "item/first");
        ModelId second = ModelId.of(NAMESPACE, "item/second");
        InMemoryAssetRepository repository = InMemoryAssetRepository.builder()
                .model(first, """
                        {"parent":"item/second","textures":{"a":"#b"}}
                        """)
                .model(second, """
                        {"parent":"item/first","textures":{"b":"#a"}}
                        """)
                .build();

        ModelDependencyResolver resolver = new ModelDependencyResolver(repository);
        ModelResolutionResult firstResult = resolver.resolve(first);
        ModelResolutionResult secondResult = resolver.resolve(first);

        Set<String> codes = firstResult.diagnostics().stream()
                .map(AssetDiagnostic::code)
                .collect(Collectors.toSet());
        assertTrue(codes.contains("MODEL_PARENT_CYCLE"));
        assertTrue(codes.contains("TEXTURE_REFERENCE_CYCLE"));
        assertEquals(firstResult, secondResult);
        assertTrue(firstResult.model().orElseThrow().hasUnresolvedTextures());
    }

    @Test
    void reportsInvalidModelJsonWithoutThrowing() {
        ModelId invalid = ModelId.of(NAMESPACE, "item/invalid");
        InMemoryAssetRepository repository = InMemoryAssetRepository.builder()
                .model(invalid, "{\"parent\":")
                .build();

        ModelResolutionResult result = new ModelDependencyResolver(repository).resolve(invalid);

        assertTrue(result.model().isEmpty());
        assertTrue(result.hasErrors());
        assertEquals("MODEL_JSON_INVALID", result.diagnostics().get(0).code());
        assertNotNull(result.diagnostics().get(0).message());
    }

    @Test
    void resolvesNamespacedAndPackRelativeTextureReferences() {
        ModelId model = ModelId.of(NAMESPACE, "item/paths");
        TextureId namespaced = TextureId.of("custom", "item/stone");
        TextureId packRelative = TextureId.of(NAMESPACE, "item/stick");
        InMemoryAssetRepository repository = InMemoryAssetRepository.builder()
                .model(model, """
                        {"textures":{"a":"custom:item/stone.png","b":"textures/item/stick.png"}}
                        """)
                .texture(namespaced)
                .texture(packRelative)
                .build();

        ModelResolutionResult result = new ModelDependencyResolver(repository).resolve(model);

        assertFalse(result.hasErrors());
        assertEquals(namespaced, result.model().orElseThrow().texture("a").orElseThrow());
        assertEquals(packRelative, result.model().orElseThrow().texture("b").orElseThrow());
    }

    @Test
    void resolvesElementFaceReferencesAndDiagnosesMissingFaceVariables() {
        ModelId model = ModelId.of(NAMESPACE, "block/faces");
        TextureId side = TextureId.of(NAMESPACE, "block/side");
        InMemoryAssetRepository repository = InMemoryAssetRepository.builder()
                .model(model, """
                        {
                          "textures":{"side":"block/side"},
                          "elements":[{"faces":{
                            "north":{"texture":"#side"},
                            "south":{"texture":"#missing"}
                          }}]
                        }
                        """)
                .texture(side)
                .build();

        ModelResolutionResult result = new ModelDependencyResolver(repository).resolve(model);

        assertTrue(result.hasErrors());
        ResolvedModel resolved = result.model().orElseThrow();
        assertEquals(2, resolved.textureReferences().size());
        TextureReference north = resolved.textureReferences().stream()
                .filter(reference -> reference.jsonPath().contains(".north."))
                .findFirst()
                .orElseThrow();
        assertEquals(side, north.resolvedTexture().orElseThrow());
        assertTrue(result.diagnostics().stream().anyMatch(diagnostic ->
                diagnostic.code().equals("TEXTURE_REFERENCE_MISSING")
                        && diagnostic.path().contains(".south.")));
    }

    @Test
    void packRepositoryResolvesLegacyPluralTextureDirectories() throws Exception {
        Path packDirectory = temporaryDirectory.resolve("legacy-pack");
        Path model = packDirectory.resolve("assets/minecraft/models/item/sword.json");
        Path texture = packDirectory.resolve("assets/minecraft/textures/items/sword.png");
        Files.createDirectories(model.getParent());
        Files.createDirectories(texture.getParent());
        Files.writeString(model, "{\"textures\":{\"layer0\":\"item/sword\"}}");
        Files.writeString(texture, "legacy-texture");

        ModelResolutionResult result = new ModelDependencyResolver(
                new PackAssetRepository(PackSnapshot.load(packDirectory)))
                .resolve(ModelId.of(NAMESPACE, "item/sword"));

        assertFalse(result.hasErrors());
        assertEquals(TextureId.of(NAMESPACE, "item/sword"),
                result.model().orElseThrow().texture("layer0").orElseThrow());
    }
}
