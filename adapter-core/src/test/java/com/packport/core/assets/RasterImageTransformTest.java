package com.packport.core.assets;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.Locale;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RasterImageTransformTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void transformsPixelsAndDiscoversRotatedCrop() throws Exception {
        BufferedImage source = new BufferedImage(4, 3, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < source.getHeight(); y++) {
            for (int x = 0; x < source.getWidth(); x++) {
                source.setRGB(x, y, 0xFF000000 | (x << 8) | y);
            }
        }
        BufferedImage crop = RasterImageTransform.crop(source, 1, 1, 2, 2);
        BufferedImage rotated = RasterImageTransform.rotateQuarterTurns(crop, 1);

        List<RasterImageTransform.SubimageMatch> matches =
                RasterImageTransform.findExactMatches(source, rotated);

        assertTrue(matches.stream().anyMatch(match ->
                match.region().equals(new RasterImageTransform.Region(1, 1, 2, 2))));
        assertEquals(0xFF000101, crop.getRGB(0, 0));
        assertEquals(0xFF000101, RasterImageTransform.flip(crop, false, true).getRGB(0, 1));
    }

    @Test
    void encodesAndDecodesDeterministically() throws Exception {
        BufferedImage image = new BufferedImage(2, 1, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(0, 0, 0xFFFF0000);
        image.setRGB(1, 0, 0x00000000);

        byte[] first = RasterImageTransform.encodePng(image);
        byte[] second = RasterImageTransform.encodePng(RasterImageTransform.decodePng(first));

        assertEquals(com.packport.core.util.Hashing.sha256(first),
                com.packport.core.util.Hashing.sha256(second));
        assertEquals(0xFFFF0000, RasterImageTransform.decodePng(first).getRGB(0, 0));
    }

    @Test
    void atlasPlacementAndContentCacheAreStable() throws Exception {
        BufferedImage red = new BufferedImage(2, 2, BufferedImage.TYPE_INT_ARGB);
        BufferedImage blue = new BufferedImage(1, 3, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < red.getHeight(); y++) {
            for (int x = 0; x < red.getWidth(); x++) {
                red.setRGB(x, y, 0xFFFF0000);
            }
        }
        for (int y = 0; y < blue.getHeight(); y++) {
            blue.setRGB(0, y, 0xFF0000FF);
        }
        Map<String, byte[]> sprites = Map.of(
                "minecraft:block/red", RasterImageTransform.encodePng(red),
                "minecraft:block/blue", RasterImageTransform.encodePng(blue));

        TextureAtlas atlas = new TextureAtlasBuilder(16, 1).build(sprites);
        TextureAtlas atlasAgain = new TextureAtlasBuilder(16, 1).build(sprites);

        assertEquals(atlas.regions(), atlasAgain.regions());
        assertEquals(com.packport.core.util.Hashing.sha256(atlas.png()),
                com.packport.core.util.Hashing.sha256(atlasAgain.png()));
        assertEquals(2, atlas.regions().size());

        ContentAddressedAssetCache cache = new ContentAddressedAssetCache(temporaryDirectory.resolve("cache"));
        Path stored = cache.put(atlas.png());
        String hash = stored.getFileName().toString();
        assertTrue(cache.get(hash).isPresent());
        assertTrue(cache.get(hash.toUpperCase(Locale.ROOT)).isPresent());
        assertFalse(cache.get(hash).orElseThrow().length == 0);
    }
}
