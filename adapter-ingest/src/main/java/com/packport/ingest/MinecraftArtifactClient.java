package com.packport.ingest;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.packport.core.model.VersionId;
import com.packport.core.pack.PackSnapshot;
import com.packport.core.serialization.JsonCodec;
import com.packport.core.util.Hashing;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeSet;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Resolves official Minecraft launcher metadata and content-addressed assets.
 * The cache is the boundary between network access and schema generation.
 */
public final class MinecraftArtifactClient {
    public static final URI DEFAULT_MANIFEST_URI = URI.create(
            "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json");
    public static final URI DEFAULT_ASSET_OBJECT_BASE_URI = URI.create(
            "https://resources.download.minecraft.net/");

    private static final long MAX_DOWNLOAD_BYTES = 512L * 1024L * 1024L;

    private final Path cacheDirectory;
    private final URI manifestUri;
    private final URI assetObjectBaseUri;
    private final HttpClient httpClient;

    public MinecraftArtifactClient(Path cacheDirectory) {
        this(cacheDirectory, DEFAULT_MANIFEST_URI, DEFAULT_ASSET_OBJECT_BASE_URI, defaultHttpClient());
    }

    public MinecraftArtifactClient(
            Path cacheDirectory,
            URI manifestUri,
            URI assetObjectBaseUri,
            HttpClient httpClient
    ) {
        this.cacheDirectory = Objects.requireNonNull(cacheDirectory, "cacheDirectory")
                .toAbsolutePath().normalize();
        this.manifestUri = Objects.requireNonNull(manifestUri, "manifestUri");
        this.assetObjectBaseUri = Objects.requireNonNull(assetObjectBaseUri, "assetObjectBaseUri");
        this.httpClient = Objects.requireNonNull(httpClient, "httpClient");
    }

    public VersionManifest fetchManifest() throws IOException {
        return fetchManifest(false);
    }

    public VersionManifest refreshManifest() throws IOException {
        return fetchManifest(true);
    }

    public OfficialVersionArtifacts resolveVersion(VersionId version) throws IOException {
        return resolveVersion(version, false);
    }

    public OfficialVersionArtifacts resolveVersion(VersionId version, boolean refreshManifest) throws IOException {
        Objects.requireNonNull(version, "version");
        VersionManifest manifest = fetchManifest(refreshManifest);
        ManifestVersion manifestVersion = manifest.versions().stream()
                .filter(candidate -> version.value().equals(candidate.id()))
                .findFirst()
                .orElseThrow(() -> new IOException("Minecraft version is not present in the official manifest: "
                        + version.value()));

        Path metadataFile = cacheDirectory.resolve("versions").resolve(safeFileComponent(version.value()) + ".json");
        validateSha1(manifestVersion.sha1(), "version metadata hash");
        byte[] metadataBytes = getOrDownload(
                metadataFile,
                URI.create(required(manifestVersion.url(), "version metadata URL")),
                manifestVersion.sha1(),
                -1);
        VersionMetadata metadata = readJson(metadataBytes, VersionMetadata.class, metadataFile);

        DownloadArtifact clientArtifact = metadata.downloads().get("client");
        if (clientArtifact == null) {
            throw new IOException("Version metadata has no client download: " + version.value());
        }
        validateSha1(clientArtifact.sha1(), "client JAR hash");
        if (clientArtifact.size() < 0) {
            throw new IOException("Client JAR has a negative size: " + version.value());
        }
        Path versionCache = cacheDirectory.resolve("versions").resolve(safeFileComponent(version.value()));
        Path clientJar = versionCache.resolve("client.jar");
        ensureDownloaded(
                clientJar,
                URI.create(required(clientArtifact.url(), "client JAR URL")),
                clientArtifact.sha1(),
                clientArtifact.size());

        if (metadata.assetIndex() == null) {
            throw new IOException("Version metadata has no asset index: " + version.value());
        }
        AssetIndexDescriptor assetDescriptor = metadata.assetIndex();
        validateSha1(assetDescriptor.sha1(), "asset index hash");
        if (assetDescriptor.size() < 0) {
            throw new IOException("Asset index has a negative size: " + assetDescriptor.id());
        }
        Path assetIndexFile = cacheDirectory.resolve("asset-indexes")
                .resolve(safeFileComponent(assetDescriptor.id()) + ".json");
        byte[] assetIndexBytes = getOrDownload(
                assetIndexFile,
                URI.create(required(assetDescriptor.url(), "asset index URL")),
                assetDescriptor.sha1(),
                assetDescriptor.size());
        AssetIndex assetIndex = readJson(assetIndexBytes, AssetIndex.class, assetIndexFile);

        return new OfficialVersionArtifacts(
                manifestVersion,
                metadata,
                clientJar,
                assetIndexFile,
                assetIndex,
                Hashing.sha256(cacheDirectory.resolve("manifests").resolve("version_manifest_v2.json")),
                Hashing.sha1(metadataFile),
                Hashing.sha1(clientJar),
                Hashing.sha1(assetIndexFile));
    }

    public Path downloadAssetObject(AssetIndex assetIndex, String logicalPath) throws IOException {
        Objects.requireNonNull(assetIndex, "assetIndex");
        Objects.requireNonNull(logicalPath, "logicalPath");
        AssetObject object = assetIndex.objects().get(logicalPath);
        if (object == null) {
            throw new IOException("Asset index has no object for: " + logicalPath);
        }
        validateSha1(object.hash(), "asset object hash");
        if (object.size() < 0) {
            throw new IOException("Asset object has a negative size for: " + logicalPath);
        }
        if (object.hash().length() < 2) {
            throw new IOException("Asset object has an invalid hash for: " + logicalPath);
        }
        String prefix = object.hash().substring(0, 2);
        Path destination = cacheDirectory.resolve("objects").resolve(prefix).resolve(object.hash())
                .toAbsolutePath().normalize();
        if (!destination.startsWith(cacheDirectory)) {
            throw new IOException("Asset object cache path escapes the cache directory: " + logicalPath);
        }
        URI objectUri = assetObjectBaseUri.resolve(prefix + "/" + object.hash());
        ensureDownloaded(destination, objectUri, object.hash(), object.size());
        return destination;
    }

    public Path downloadVerifiedArtifact(
            Path destination,
            URI uri,
            String expectedSha1,
            long expectedSize
    ) throws IOException {
        ensureDownloaded(destination, uri, expectedSha1, expectedSize);
        return destination;
    }

    /**
     * Materializes a deterministic pack directory from the client JAR and all
     * objects named by its asset index. The directory is cache-owned and may be
     * passed directly to {@link SchemaIngestor}.
     */
    public Path materializeVersionPack(OfficialVersionArtifacts artifacts) throws IOException {
        Objects.requireNonNull(artifacts, "artifacts");
        String version = safeFileComponent(artifacts.manifestVersion().id());
        String assetIndexId = safeFileComponent(artifacts.metadata().assetIndex().id());
        validateSha1(artifacts.clientJarSha1(), "client JAR hash");
        String clientSha1 = safeFileComponent(artifacts.clientJarSha1());
        Path materialized = cacheDirectory.resolve("materialized")
                .resolve(version + "-" + assetIndexId + "-" + clientSha1)
                .toAbsolutePath().normalize();
        if (!materialized.startsWith(cacheDirectory)) {
            throw new IOException("Materialized pack path escapes the cache directory");
        }
        Files.createDirectories(materialized);

        TreeSet<String> clientPaths = new TreeSet<>();
        try (ZipFile client = new ZipFile(artifacts.clientJar().toFile())) {
            List<? extends ZipEntry> entries = client.stream()
                    .filter(entry -> !entry.isDirectory())
                    .filter(entry -> entry.getName().equals("pack.mcmeta") || entry.getName().startsWith("assets/"))
                    .sorted(Comparator.comparing(ZipEntry::getName))
                    .toList();
            for (ZipEntry entry : entries) {
                String packPath = PackSnapshot.normalizeEntry(entry.getName());
                if (!clientPaths.add(packPath)) {
                    throw new IOException("Duplicate client JAR resource path: " + packPath);
                }
                Path destination = materializedPath(materialized, packPath);
                try (InputStream input = client.getInputStream(entry)) {
                    copyToVerifiedDestination(input, destination, null, -1);
                }
            }
        }

        List<Map.Entry<String, AssetObject>> objects = new ArrayList<>(artifacts.assetIndex().objects().entrySet());
        objects.sort(Map.Entry.comparingByKey());
        for (Map.Entry<String, AssetObject> entry : objects) {
            String packPath = assetPackPath(entry.getKey());
            AssetObject object = entry.getValue();
            Path objectPath = downloadAssetObject(artifacts.assetIndex(), entry.getKey());
            Path destination = materializedPath(materialized, packPath);
            if (Files.isRegularFile(destination)) {
                if (!isValid(destination, object.hash(), object.size())) {
                    throw new IOException("Client JAR and asset index disagree for: " + packPath);
                }
                continue;
            }
            try (InputStream input = Files.newInputStream(objectPath)) {
                copyToVerifiedDestination(input, destination, object.hash(), object.size());
            }
        }
        return materialized;
    }

    private VersionManifest fetchManifest(boolean refresh) throws IOException {
        Path manifestFile = cacheDirectory.resolve("manifests").resolve("version_manifest_v2.json");
        byte[] bytes;
        if (!refresh && Files.isRegularFile(manifestFile)) {
            bytes = Files.readAllBytes(manifestFile);
        } else {
            bytes = getOrDownload(manifestFile, manifestUri, null, -1);
        }
        return readJson(bytes, VersionManifest.class, manifestFile);
    }

    private byte[] getOrDownload(Path destination, URI uri, String expectedSha1, long expectedSize)
            throws IOException {
        ensureDownloaded(destination, uri, expectedSha1, expectedSize);
        return Files.readAllBytes(destination);
    }

    private void ensureDownloaded(Path destination, URI uri, String expectedSha1, long expectedSize)
            throws IOException {
        if (expectedSize < -1) {
            throw new IOException("Expected artifact size must be non-negative or -1: " + expectedSize);
        }
        if (expectedSha1 != null && !expectedSha1.isBlank()) {
            validateSha1(expectedSha1, "expected artifact hash");
        }
        if (Files.isRegularFile(destination) && isValid(destination, expectedSha1, expectedSize)) {
            return;
        }

        Path parent = destination.toAbsolutePath().normalize().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Path temporaryDirectory = parent == null ? Path.of(".").toAbsolutePath().normalize() : parent;
        Path temporary = Files.createTempFile(temporaryDirectory, ".packport-download-", ".tmp");
        boolean completed = false;
        try {
            HttpRequest request = HttpRequest.newBuilder(uri)
                    .timeout(Duration.ofMinutes(2))
                    .header("Accept", "application/json, application/java-archive, application/octet-stream")
                    .GET()
                    .build();
            HttpResponse<InputStream> response = httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                response.body().close();
                throw new IOException("HTTP " + response.statusCode() + " while downloading " + uri);
            }
            try (InputStream input = response.body(); var output = Files.newOutputStream(temporary)) {
                byte[] buffer = new byte[8192];
                long total = 0;
                int read;
                while ((read = input.read(buffer)) >= 0) {
                    if (read == 0) {
                        continue;
                    }
                    total += read;
                    if (total > MAX_DOWNLOAD_BYTES) {
                        throw new IOException("Download exceeds safety limit: " + uri);
                    }
                    output.write(buffer, 0, read);
                }
                if (expectedSize >= 0 && total != expectedSize) {
                    throw new IOException("Downloaded size mismatch for " + uri + ": expected "
                            + expectedSize + ", got " + total);
                }
            }
            if (!isValid(temporary, expectedSha1, expectedSize)) {
                throw new IOException("Downloaded checksum mismatch for " + uri);
            }
            try {
                Files.move(temporary, destination, StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (java.nio.file.AtomicMoveNotSupportedException exception) {
                Files.move(temporary, destination, StandardCopyOption.REPLACE_EXISTING);
            }
            completed = true;
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted while downloading " + uri, exception);
        } finally {
            if (!completed) {
                Files.deleteIfExists(temporary);
            }
        }
    }

    private static boolean isValid(Path path, String expectedSha1, long expectedSize) throws IOException {
        if (expectedSize >= 0 && Files.size(path) != expectedSize) {
            return false;
        }
        return expectedSha1 == null || expectedSha1.isBlank()
                || expectedSha1.equalsIgnoreCase(Hashing.sha1(path));
    }

    private static <T> T readJson(byte[] bytes, Class<T> type, Path source) throws IOException {
        try {
            return JsonCodec.read(bytes, type);
        } catch (JsonProcessingException exception) {
            throw new IOException("Invalid JSON in " + source, exception);
        }
    }

    private static String required(String value, String description) throws IOException {
        if (value == null || value.isBlank()) {
            throw new IOException("Missing " + description);
        }
        return value;
    }

    private static String assetPackPath(String logicalPath) throws IOException {
        if (logicalPath == null || logicalPath.isBlank()) {
            throw new IOException("Asset index contains an empty logical path");
        }
        int separator = logicalPath.indexOf('/');
        if (separator <= 0) {
            throw new IOException("Asset index path has no namespace: " + logicalPath);
        }
        safeFileComponent(logicalPath.substring(0, separator));
        return PackSnapshot.normalizeEntry("assets/" + logicalPath);
    }

    private static Path materializedPath(Path root, String packPath) throws IOException {
        Path destination = root.resolve(packPath).normalize();
        if (!destination.startsWith(root)) {
            throw new IOException("Materialized resource path escapes the cache: " + packPath);
        }
        return destination;
    }

    private static void copyToVerifiedDestination(
            InputStream input,
            Path destination,
            String expectedSha1,
            long expectedSize
    ) throws IOException {
        Path parent = destination.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        if (Files.exists(destination) && !Files.isRegularFile(destination)) {
            throw new IOException("Materialized resource path is not a regular file: " + destination);
        }
        Path temporaryDirectory = parent == null ? Path.of(".").toAbsolutePath().normalize() : parent;
        Path temporary = Files.createTempFile(temporaryDirectory, ".packport-materialize-", ".tmp");
        boolean promoted = false;
        try {
            try (InputStream source = input; var output = Files.newOutputStream(temporary)) {
                byte[] buffer = new byte[8192];
                long total = 0;
                int read;
                while ((read = source.read(buffer)) >= 0) {
                    if (read == 0) {
                        continue;
                    }
                    total += read;
                    if (total > MAX_DOWNLOAD_BYTES) {
                        throw new IOException("Materialized resource exceeds safety limit: " + destination);
                    }
                    output.write(buffer, 0, read);
                }
                if (expectedSize >= 0 && total != expectedSize) {
                    throw new IOException("Materialized resource size mismatch for " + destination);
                }
            }
            if (expectedSha1 != null && !expectedSha1.isBlank()
                    && !isValid(temporary, expectedSha1, expectedSize)) {
                throw new IOException("Materialized resource checksum mismatch for " + destination);
            }
            try {
                Files.move(temporary, destination, StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (java.nio.file.AtomicMoveNotSupportedException exception) {
                Files.move(temporary, destination, StandardCopyOption.REPLACE_EXISTING);
            }
            promoted = true;
        } finally {
            if (!promoted) {
                Files.deleteIfExists(temporary);
            }
        }
    }

    private static void validateSha1(String value, String description) throws IOException {
        if (value == null || !value.matches("(?i)[0-9a-f]{40}")) {
            throw new IOException("Invalid " + description + ": expected a 40-character SHA-1 hex value");
        }
    }

    private static String safeFileComponent(String value) throws IOException {
        if (value == null || value.isBlank() || !value.matches("[A-Za-z0-9._-]+")) {
            throw new IOException("Unsafe cache path component: " + value);
        }
        return value;
    }

    private static HttpClient defaultHttpClient() {
        return HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(20))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }
}
