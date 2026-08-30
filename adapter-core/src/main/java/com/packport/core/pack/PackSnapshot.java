package com.packport.core.pack;

import com.packport.core.util.Hashing;

import java.io.IOException;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Collections;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

public final class PackSnapshot {
    private static final long MAX_ENTRY_BYTES = 512L * 1024L * 1024L;
    private static final long MAX_TOTAL_BYTES = 2L * 1024L * 1024L * 1024L;

    private final Path source;
    private final NavigableMap<String, byte[]> entries;
    private final String contentHash;

    private PackSnapshot(Path source, NavigableMap<String, byte[]> entries) {
        this.source = source.toAbsolutePath().normalize();
        this.entries = new TreeMap<>();
        entries.forEach((path, bytes) -> this.entries.put(path, bytes.clone()));
        this.contentHash = Hashing.sha256(this.entries);
    }

    public static PackSnapshot load(Path source) throws IOException {
        Objects.requireNonNull(source, "source");
        if (Files.isSymbolicLink(source)) {
            throw new IOException("Pack source must not be a symbolic link: " + source);
        }
        if (Files.isDirectory(source)) {
            return loadDirectory(source);
        }
        if (Files.isRegularFile(source)) {
            return loadZip(source);
        }
        throw new IOException("Pack path does not exist or is not readable: " + source);
    }

    private static PackSnapshot loadDirectory(Path source) throws IOException {
        NavigableMap<String, byte[]> entries = new TreeMap<>();
        Map<String, String> caseFoldedPaths = new TreeMap<>();
        long[] totalBytes = {0L};
        try (var paths = Files.walk(source)) {
            for (Path path : paths.filter(Files::isRegularFile).toList()) {
                if (Files.isSymbolicLink(path)) {
                    throw new IOException("Pack directory contains a symbolic link: " + path);
                }
                String relative = normalizeEntry(source.relativize(path).toString());
                try (InputStream input = Files.newInputStream(path)) {
                    putUnique(entries, caseFoldedPaths, relative, readBounded(input, relative, totalBytes));
                }
            }
        }
        return new PackSnapshot(source, entries);
    }

    private static PackSnapshot loadZip(Path source) throws IOException {
        NavigableMap<String, byte[]> entries = new TreeMap<>();
        Map<String, String> caseFoldedPaths = new TreeMap<>();
        long[] totalBytes = {0L};
        try (ZipFile zip = new ZipFile(source.toFile())) {
            var zipEntries = zip.entries();
            while (zipEntries.hasMoreElements()) {
                ZipEntry entry = zipEntries.nextElement();
                if (entry.isDirectory()) {
                    continue;
                }
                String path = normalizeEntry(entry.getName());
                try (InputStream input = zip.getInputStream(entry)) {
                    if (entry.getSize() > MAX_ENTRY_BYTES) {
                        throw new IOException("Pack entry exceeds safety limit: " + path);
                    }
                    putUnique(entries, caseFoldedPaths, path, readBounded(input, path, totalBytes));
                }
            }
        }
        return new PackSnapshot(source, entries);
    }

    private static void putUnique(
            Map<String, byte[]> entries,
            Map<String, String> caseFoldedPaths,
            String path,
            byte[] bytes
    ) throws IOException {
        if (entries.putIfAbsent(path, bytes) != null) {
            throw new IOException("Duplicate resource path after normalization: " + path);
        }
        String folded = path.toLowerCase(Locale.ROOT);
        String existing = caseFoldedPaths.putIfAbsent(folded, path);
        if (existing != null && !existing.equals(path)) {
            throw new IOException("Case-insensitive resource path collision: " + existing + " / " + path);
        }
    }

    private static byte[] readBounded(InputStream input, String path, long[] totalBytes) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        long entryBytes = 0;
        int read;
        while ((read = input.read(buffer)) >= 0) {
            if (read == 0) {
                continue;
            }
            entryBytes += read;
            totalBytes[0] += read;
            if (entryBytes > MAX_ENTRY_BYTES) {
                throw new IOException("Pack entry exceeds safety limit: " + path);
            }
            if (totalBytes[0] > MAX_TOTAL_BYTES) {
                throw new IOException("Pack exceeds total uncompressed size safety limit");
            }
            output.write(buffer, 0, read);
        }
        return output.toByteArray();
    }

    public static String normalizeEntry(String raw) throws IOException {
        String path = raw.replace('\\', '/');
        while (path.startsWith("./")) {
            path = path.substring(2);
        }
        if (path.isBlank() || path.startsWith("/") || path.contains("../") || path.equals("..")
                || path.contains("/..") || path.contains("//") || path.indexOf(':') >= 0) {
            throw new IOException("Unsafe resource path: " + raw);
        }
        return path;
    }

    public Path source() {
        return source;
    }

    public String contentHash() {
        return contentHash;
    }

    public Map<String, byte[]> entries() {
        var copy = new TreeMap<String, byte[]>();
        entries.forEach((path, bytes) -> copy.put(path, bytes.clone()));
        return Collections.unmodifiableMap(copy);
    }

    public boolean contains(String path) {
        return entries.containsKey(path);
    }

    public byte[] read(String path) {
        byte[] bytes = entries.get(path);
        if (bytes == null) {
            throw new IllegalArgumentException("Resource is not present in pack: " + path);
        }
        return bytes.clone();
    }
}
