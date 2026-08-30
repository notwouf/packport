package com.packport.core.assets;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.TreeMap;

/**
 * Packs logical PNG sprites in stable identifier order using a deterministic
 * row layout. Edge extrusion in the padding reduces filtering bleed without
 * depending on a rendering engine.
 */
public final class TextureAtlasBuilder {
    private static final int MAX_ATLAS_DIMENSION = 16_384;

    private final int maxWidth;
    private final int padding;

    public TextureAtlasBuilder(int maxWidth, int padding) {
        if (maxWidth <= 0 || maxWidth > MAX_ATLAS_DIMENSION) {
            throw new IllegalArgumentException("Atlas width must be between 1 and " + MAX_ATLAS_DIMENSION);
        }
        if (padding < 0 || padding > 64) {
            throw new IllegalArgumentException("Atlas padding must be between 0 and 64");
        }
        this.maxWidth = maxWidth;
        this.padding = padding;
    }

    public TextureAtlas build(Map<String, byte[]> spritePngs) throws IOException {
        Objects.requireNonNull(spritePngs, "spritePngs");
        if (spritePngs.isEmpty()) {
            throw new IllegalArgumentException("At least one sprite is required");
        }
        List<Sprite> sprites = new ArrayList<>();
        for (Map.Entry<String, byte[]> entry : new TreeMap<>(spritePngs).entrySet()) {
            if (entry.getKey() == null || entry.getKey().isBlank()) {
                throw new IllegalArgumentException("Sprite identifiers must be non-blank");
            }
            sprites.add(new Sprite(entry.getKey(), RasterImageTransform.decodePng(entry.getValue())));
        }
        sprites.sort(Comparator.comparing(Sprite::id));

        int x = padding;
        int y = padding;
        int rowHeight = 0;
        int usedWidth = padding;
        int usedHeight = padding;
        List<Placement> placements = new ArrayList<>();
        for (Sprite sprite : sprites) {
            int requiredWidth = sprite.image().getWidth() + padding * 2;
            int requiredHeight = sprite.image().getHeight() + padding * 2;
            if (requiredWidth > maxWidth) {
                throw new IOException("Sprite exceeds atlas width: " + sprite.id());
            }
            if (x > padding && x + requiredWidth > maxWidth) {
                x = padding;
                y += rowHeight;
                rowHeight = 0;
            }
            placements.add(new Placement(sprite, x + padding, y + padding));
            x += requiredWidth;
            rowHeight = Math.max(rowHeight, requiredHeight);
            usedWidth = Math.max(usedWidth, x);
            usedHeight = Math.max(usedHeight, y + requiredHeight);
        }

        int width = nextPowerOfTwo(Math.max(1, usedWidth));
        int height = nextPowerOfTwo(Math.max(1, usedHeight));
        if (width > maxWidth) {
            width = maxWidth;
        }
        if (width < usedWidth || height < usedHeight || height > MAX_ATLAS_DIMENSION) {
            throw new IOException("Generated atlas exceeds configured dimensions");
        }

        BufferedImage atlas = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        NavigableMap<String, TextureAtlas.Region> regions = new TreeMap<>();
        for (Placement placement : placements) {
            BufferedImage image = placement.sprite().image();
            int targetX = placement.x();
            int targetY = placement.y();
            for (int imageY = 0; imageY < image.getHeight(); imageY++) {
                for (int imageX = 0; imageX < image.getWidth(); imageX++) {
                    atlas.setRGB(targetX + imageX, targetY + imageY, image.getRGB(imageX, imageY));
                }
            }
            extrude(atlas, image, targetX, targetY, padding);
            regions.put(placement.sprite().id(), new TextureAtlas.Region(
                    targetX, targetY, image.getWidth(), image.getHeight()));
        }
        return new TextureAtlas(RasterImageTransform.encodePng(atlas), width, height, regions);
    }

    private static void extrude(BufferedImage atlas, BufferedImage image, int x, int y, int padding) {
        for (int offset = 1; offset <= padding; offset++) {
            for (int imageX = 0; imageX < image.getWidth(); imageX++) {
                atlas.setRGB(x + imageX, y - offset, image.getRGB(imageX, 0));
                atlas.setRGB(x + imageX, y + image.getHeight() - 1 + offset,
                        image.getRGB(imageX, image.getHeight() - 1));
            }
            for (int imageY = 0; imageY < image.getHeight(); imageY++) {
                atlas.setRGB(x - offset, y + imageY, image.getRGB(0, imageY));
                atlas.setRGB(x + image.getWidth() - 1 + offset, y + imageY,
                        image.getRGB(image.getWidth() - 1, imageY));
            }
        }
    }

    private static int nextPowerOfTwo(int value) {
        int result = 1;
        while (result < value && result < MAX_ATLAS_DIMENSION) {
            result <<= 1;
        }
        return result;
    }

    private record Sprite(String id, BufferedImage image) {
    }

    private record Placement(Sprite sprite, int x, int y) {
    }
}
