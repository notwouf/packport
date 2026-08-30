package com.packport.core.assets;

import com.packport.core.util.Hashing;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/** Small content-addressed store for generated raster/model artifacts. */
public final class ContentAddressedAssetCache {
    private final Path root;

    public ContentAddressedAssetCache(Path root) throws IOException {
        this.root = Objects.requireNonNull(root, "root").toAbsolutePath().normalize();
        Files.createDirectories(this.root);
    }

    public Path put(byte[] content) throws IOException {
        Objects.requireNonNull(content, "content");
        String hash = Hashing.sha256(content);
        Path destination = pathFor(hash);
        if (Files.isRegularFile(destination)) {
            if (Hashing.sha256(destination).equals(hash)) {
                return destination;
            }
            throw new IOException("Content-addressed cache collision: " + hash);
        }
        Files.createDirectories(destination.getParent());
        Path temporary = Files.createTempFile(destination.getParent(), ".packport-cache-", ".tmp");
        boolean promoted = false;
        try {
            Files.write(temporary, content);
            if (!Hashing.sha256(temporary).equals(hash)) {
                throw new IOException("Generated cache content changed before promotion");
            }
            try {
                Files.move(temporary, destination, StandardCopyOption.ATOMIC_MOVE);
            } catch (java.nio.file.AtomicMoveNotSupportedException exception) {
                Files.move(temporary, destination);
            }
            promoted = true;
            return destination;
        } finally {
            if (!promoted) {
                Files.deleteIfExists(temporary);
            }
        }
    }

    public Optional<byte[]> get(String hash) throws IOException {
        Path path = pathFor(hash);
        if (!Files.isRegularFile(path)) {
            return Optional.empty();
        }
        if (!Hashing.sha256(path).equalsIgnoreCase(hash)) {
            throw new IOException("Corrupt content-addressed cache entry: " + hash);
        }
        return Optional.of(Files.readAllBytes(path));
    }

    public Path pathFor(String hash) throws IOException {
        if (hash == null || !hash.matches("(?i)[0-9a-f]{64}")) {
            throw new IOException("Invalid SHA-256 cache key: " + hash);
        }
        String normalizedHash = hash.toLowerCase(Locale.ROOT);
        Path path = root.resolve(normalizedHash.substring(0, 2)).resolve(normalizedHash)
                .toAbsolutePath().normalize();
        if (!path.startsWith(root)) {
            throw new IOException("Cache path escapes configured root");
        }
        return path;
    }
}
