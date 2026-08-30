package com.packport.core.assets;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/** Deterministic, loader-neutral raster primitives used by standard assets. */
public final class RasterImageTransform {
    private static final int MAX_IMAGE_DIMENSION = 16_384;
    private static final long MAX_IMAGE_PIXELS = 268_435_456L;

    private RasterImageTransform() {
    }

    public static BufferedImage decodePng(byte[] bytes) throws IOException {
        Objects.requireNonNull(bytes, "bytes");
        ImageIO.setUseCache(false);
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(bytes));
        if (image == null || image.getWidth() <= 0 || image.getHeight() <= 0) {
            throw new IOException("Input is not a readable raster image");
        }
        if (image.getWidth() > MAX_IMAGE_DIMENSION || image.getHeight() > MAX_IMAGE_DIMENSION
                || (long) image.getWidth() * image.getHeight() > MAX_IMAGE_PIXELS) {
            throw new IOException("Raster image exceeds safety dimensions");
        }
        return copy(image);
    }

    public static byte[] encodePng(BufferedImage image) throws IOException {
        Objects.requireNonNull(image, "image");
        if (image.getWidth() <= 0 || image.getHeight() <= 0) {
            throw new IllegalArgumentException("Image dimensions must be positive");
        }
        ImageIO.setUseCache(false);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        if (!ImageIO.write(copy(image), "PNG", output)) {
            throw new IOException("No PNG writer is available");
        }
        return output.toByteArray();
    }

    public static BufferedImage crop(BufferedImage source, int x, int y, int width, int height) {
        Objects.requireNonNull(source, "source");
        checkRegion(source, x, y, width, height);
        BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        for (int row = 0; row < height; row++) {
            for (int column = 0; column < width; column++) {
                result.setRGB(column, row, source.getRGB(x + column, y + row));
            }
        }
        return result;
    }

    public static BufferedImage flip(BufferedImage source, boolean horizontal, boolean vertical) {
        Objects.requireNonNull(source, "source");
        BufferedImage result = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < source.getHeight(); y++) {
            for (int x = 0; x < source.getWidth(); x++) {
                int targetX = horizontal ? source.getWidth() - 1 - x : x;
                int targetY = vertical ? source.getHeight() - 1 - y : y;
                result.setRGB(targetX, targetY, source.getRGB(x, y));
            }
        }
        return result;
    }

    /** Rotates clockwise by a number of quarter turns. */
    public static BufferedImage rotateQuarterTurns(BufferedImage source, int quarterTurns) {
        Objects.requireNonNull(source, "source");
        int turns = Math.floorMod(quarterTurns, 4);
        BufferedImage result = copy(source);
        for (int turn = 0; turn < turns; turn++) {
            BufferedImage rotated = new BufferedImage(
                    result.getHeight(), result.getWidth(), BufferedImage.TYPE_INT_ARGB);
            for (int y = 0; y < result.getHeight(); y++) {
                for (int x = 0; x < result.getWidth(); x++) {
                    rotated.setRGB(result.getHeight() - 1 - y, x, result.getRGB(x, y));
                }
            }
            result = rotated;
        }
        return result;
    }

    /** Scales with nearest-neighbour sampling so pixel values are reproducible. */
    public static BufferedImage scaleNearest(BufferedImage source, int width, int height) {
        Objects.requireNonNull(source, "source");
        if (width <= 0 || height <= 0) {
            throw new IllegalArgumentException("Scaled dimensions must be positive");
        }
        BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < height; y++) {
            int sourceY = Math.min(source.getHeight() - 1, y * source.getHeight() / height);
            for (int x = 0; x < width; x++) {
                int sourceX = Math.min(source.getWidth() - 1, x * source.getWidth() / width);
                result.setRGB(x, y, source.getRGB(sourceX, sourceY));
            }
        }
        return result;
    }

    /**
     * Finds exact crops of a source image after the target has been rotated or
     * flipped. Results are ordered by transformation, then top-to-bottom and
     * left-to-right position.
     */
    public static List<SubimageMatch> findExactMatches(BufferedImage source, BufferedImage target) {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(target, "target");
        List<SubimageMatch> matches = new ArrayList<>();
        Set<String> seenVariants = new HashSet<>();
        for (int quarterTurns = 0; quarterTurns < 4; quarterTurns++) {
            for (boolean horizontal : List.of(false, true)) {
                for (boolean vertical : List.of(false, true)) {
                    BufferedImage variant = rotateQuarterTurns(target, quarterTurns);
                    variant = flip(variant, horizontal, vertical);
                    String variantKey = pixelKey(variant);
                    if (!seenVariants.add(variantKey)) {
                        continue;
                    }
                    for (int y = 0; y <= source.getHeight() - variant.getHeight(); y++) {
                        for (int x = 0; x <= source.getWidth() - variant.getWidth(); x++) {
                            if (matchesAt(source, variant, x, y)) {
                                matches.add(new SubimageMatch(
                                        new Region(x, y, variant.getWidth(), variant.getHeight()),
                                        quarterTurns, horizontal, vertical));
                            }
                        }
                    }
                }
            }
        }
        return List.copyOf(matches);
    }

    public static BufferedImage copy(BufferedImage source) {
        Objects.requireNonNull(source, "source");
        BufferedImage result = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < source.getHeight(); y++) {
            for (int x = 0; x < source.getWidth(); x++) {
                result.setRGB(x, y, source.getRGB(x, y));
            }
        }
        return result;
    }

    private static boolean matchesAt(BufferedImage source, BufferedImage target, int x, int y) {
        for (int row = 0; row < target.getHeight(); row++) {
            for (int column = 0; column < target.getWidth(); column++) {
                if (source.getRGB(x + column, y + row) != target.getRGB(column, row)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static String pixelKey(BufferedImage image) {
        StringBuilder result = new StringBuilder();
        result.append(image.getWidth()).append('x').append(image.getHeight()).append(':');
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                result.append(Integer.toHexString(image.getRGB(x, y))).append(',');
            }
        }
        return result.toString();
    }

    private static void checkRegion(BufferedImage source, int x, int y, int width, int height) {
        if (x < 0 || y < 0 || width <= 0 || height <= 0
                || x > source.getWidth() - width || y > source.getHeight() - height) {
            throw new IllegalArgumentException("Crop region is outside the source image");
        }
    }

    public record Region(int x, int y, int width, int height) {
        public Region {
            if (x < 0 || y < 0 || width <= 0 || height <= 0) {
                throw new IllegalArgumentException("Image region must be positive and non-negative");
            }
        }
    }

    public record SubimageMatch(
            Region region,
            int quarterTurns,
            boolean horizontalFlip,
            boolean verticalFlip
    ) {
        public SubimageMatch {
            Objects.requireNonNull(region, "region");
            quarterTurns = Math.floorMod(quarterTurns, 4);
        }
    }
}
