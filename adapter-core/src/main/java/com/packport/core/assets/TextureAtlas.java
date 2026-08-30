package com.packport.core.assets;

import java.util.Collections;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.TreeMap;

/** Deterministic PNG atlas output and the logical-to-pixel region map. */
public record TextureAtlas(
        byte[] png,
        int width,
        int height,
        NavigableMap<String, Region> regions
) {
    public TextureAtlas {
        Objects.requireNonNull(png, "png");
        if (width <= 0 || height <= 0) {
            throw new IllegalArgumentException("Atlas dimensions must be positive");
        }
        png = png.clone();
        TreeMap<String, Region> copy = new TreeMap<>();
        if (regions != null) {
            regions.forEach((key, value) -> copy.put(
                    Objects.requireNonNull(key, "sprite id"), Objects.requireNonNull(value, "region")));
        }
        regions = Collections.unmodifiableNavigableMap(copy);
    }

    @Override
    public byte[] png() {
        return png.clone();
    }

    public record Region(int x, int y, int width, int height) {
        public Region {
            if (x < 0 || y < 0 || width <= 0 || height <= 0) {
                throw new IllegalArgumentException("Atlas region must be positive and non-negative");
            }
        }
    }
}
