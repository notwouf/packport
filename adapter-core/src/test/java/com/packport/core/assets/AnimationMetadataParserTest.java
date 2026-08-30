package com.packport.core.assets;

import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AnimationMetadataParserTest {
    private static final String PATH = "assets/minecraft/textures/item/animated.png.mcmeta";

    @Test
    void parsesFramesAndRetainsUnknownRootAnimationAndFrameFields() {
        String json = """
                {
                  "vendor_root": {"source": "packport"},
                  "animation": {
                    "frametime": 2,
                    "interpolate": true,
                    "width": 16,
                    "height": 8,
                    "vendor_animation": {"loop": "ping-pong"},
                    "frames": [0, {"index": 1, "time": 4, "blend": "alpha"}]
                  }
                }
                """;

        AnimationParseResult result = new AnimationMetadataParser()
                .parse(json.getBytes(java.nio.charset.StandardCharsets.UTF_8), PATH);

        assertFalse(result.hasErrors());
        AnimationMetadata metadata = result.metadata().orElseThrow();
        assertTrue(metadata.animationSectionPresent());
        assertEquals(2, metadata.defaultFrameTime());
        assertTrue(metadata.interpolate());
        assertEquals(16, metadata.width().orElseThrow());
        assertEquals(8, metadata.height().orElseThrow());
        assertEquals(2, metadata.frames().size());
        assertEquals(0, metadata.frames().get(0).index());
        assertEquals(2, metadata.frameTime(metadata.frames().get(0)));
        assertEquals(4, metadata.frames().get(1).frameTime().orElseThrow());
        assertEquals("alpha", metadata.frames().get(1).extraFields().get("blend").asText());
        assertEquals("ping-pong", metadata.extraFields().get("vendor_animation").path("loop").asText());
        assertEquals("packport", metadata.rootExtraFields().get("vendor_root").path("source").asText());
    }

    @Test
    void keepsUnknownFieldsImmutableAndSupportsMetadataWithoutAnimationSection() {
        String json = "{\"custom\":{\"enabled\":true}}";
        AnimationMetadata metadata = new AnimationMetadataParser()
                .parse(json.getBytes(java.nio.charset.StandardCharsets.UTF_8), PATH)
                .metadata()
                .orElseThrow();

        assertFalse(metadata.animationSectionPresent());
        assertEquals(1, metadata.defaultFrameTime());
        var exposed = metadata.rootExtraFields().get("custom");
        ((ObjectNode) exposed).put("changed", true);
        assertFalse(metadata.rootExtraFields().get("custom").has("changed"));
    }

    @Test
    void reportsInvalidAnimationFieldsAndDoesNotReturnPartialMetadata() {
        String json = """
                {"animation":{"frametime":0,"interpolate":"yes","frames":[{"time":0},"bad"]}}
                """;

        AnimationParseResult result = new AnimationMetadataParser()
                .parse(json.getBytes(java.nio.charset.StandardCharsets.UTF_8), PATH);
        Set<String> codes = result.diagnostics().stream()
                .map(AssetDiagnostic::code)
                .collect(Collectors.toSet());

        assertTrue(result.metadata().isEmpty());
        assertTrue(result.hasErrors());
        assertTrue(codes.contains("ANIMATION_FRAMETIME_INVALID"));
        assertTrue(codes.contains("ANIMATION_INTERPOLATE_INVALID"));
        assertTrue(codes.contains("ANIMATION_FRAME_INDEX_INVALID"));
        assertTrue(codes.contains("ANIMATION_FRAME_TIME_INVALID"));
        assertTrue(codes.contains("ANIMATION_FRAME_INVALID"));
    }

    @Test
    void reportsMalformedJsonAsStableDiagnostic() {
        AnimationParseResult result = new AnimationMetadataParser().parse("{\"animation\":"
                .getBytes(java.nio.charset.StandardCharsets.UTF_8), PATH);

        assertTrue(result.metadata().isEmpty());
        assertEquals(1, result.diagnostics().size());
        assertEquals("ANIMATION_JSON_INVALID", result.diagnostics().get(0).code());
        assertEquals(PATH, result.diagnostics().get(0).path());
    }

    @Test
    void rejectsTrailingJsonDocuments() {
        AnimationParseResult result = new AnimationMetadataParser().parse(
                "{\"animation\":{}} {}".getBytes(java.nio.charset.StandardCharsets.UTF_8), PATH);

        assertTrue(result.metadata().isEmpty());
        assertEquals("ANIMATION_JSON_INVALID", result.diagnostics().get(0).code());
    }
}
