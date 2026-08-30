package com.packport.core.assets;

import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModelGeometryResolverTest {
    @Test
    void flattensInheritedElementsAndNormalizesTypedFields() {
        ModelId parent = ModelId.of("minecraft", "block/base");
        ModelId child = ModelId.of("minecraft", "block/child");
        TextureId texture = TextureId.of("minecraft", "block/stone");
        InMemoryAssetRepository repository = InMemoryAssetRepository.builder()
                .model(parent, """
                        {
                          "textures":{"side":"block/stone"},
                          "elements":[{"from":[0,0,0],"to":[16,16,16],"faces":{
                            "north":{"texture":"#side","uv":[0,1,16,15],"rotation":90,"tintindex":2}
                          }}],
                          "display":{"gui":{"rotation":[0,10,0]}}
                        }
                        """)
                .model(child, """
                        {
                          "parent":"block/base",
                          "display":{"gui":{"translation":[1,2,3]}}
                        }
                        """)
                .texture(texture)
                .build();

        ModelGeometryResolutionResult result = new ModelGeometryResolver(repository).resolve(child);

        assertFalse(result.hasErrors());
        CanonicalModel model = result.model().orElseThrow();
        assertEquals(1, model.elements().size());
        CanonicalModel.Face face = model.elements().get(0).faces()
                .get(CanonicalModel.FaceDirection.NORTH);
        assertEquals(texture, face.texture().orElseThrow());
        assertEquals(90, face.rotation());
        assertEquals(2, face.tintIndex().orElseThrow());
        assertEquals(new CanonicalModel.Vector3(0, 10, 0), model.display().get("gui").rotation());
        assertEquals(new CanonicalModel.Vector3(1, 2, 3), model.display().get("gui").translation());
    }

    @Test
    void resolvesRotationsOverridesAndReportsInvalidGeometryWithoutThrowing() {
        ModelId modelId = ModelId.of("minecraft", "item/test");
        InMemoryAssetRepository repository = InMemoryAssetRepository.builder()
                .model(modelId, """
                        {
                          "textures":{"layer0":"item/test"},
                          "elements":[
                            {"from":[0,0,0],"to":[16,16,16],"rotation":{"origin":[8,8,8],"axis":"y","angle":22.5,"rescale":true},"faces":{
                              "up":{"texture":"#layer0"}
                            }},
                            {"from":[0,0],"to":[16,16,16],"faces":{}}
                          ],
                          "overrides":[{"predicate":{"custom_model_data":1},"model":"item/variant"}]
                        }
                        """)
                .texture(TextureId.of("minecraft", "item/test"))
                .build();

        ModelGeometryResolutionResult result = new ModelGeometryResolver(repository).resolve(modelId);
        Set<String> codes = result.diagnostics().stream()
                .map(AssetDiagnostic::code)
                .collect(Collectors.toSet());

        assertTrue(result.hasErrors());
        assertTrue(codes.contains("MODEL_VECTOR_INVALID"));
        CanonicalModel model = result.model().orElseThrow();
        assertEquals(1, model.elements().size());
        assertEquals(CanonicalModel.Axis.Y, model.elements().get(0).rotation().orElseThrow().axis());
        assertEquals(22.5, model.elements().get(0).rotation().orElseThrow().angle());
        assertEquals(ModelId.of("minecraft", "item/variant"), model.overrides().get(0).model());
    }
}
