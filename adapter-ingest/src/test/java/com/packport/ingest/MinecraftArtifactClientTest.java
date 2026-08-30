package com.packport.ingest;

import com.packport.core.model.VersionId;
import com.packport.core.util.Hashing;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.Authenticator;
import java.net.CookieHandler;
import java.net.ProxySelector;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandler;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSession;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MinecraftArtifactClientTest {
    private static final URI MANIFEST_URI = URI.create("https://packport.test/manifest.json");
    private static final URI ASSET_OBJECT_BASE_URI = URI.create("https://packport.test/objects/");

    @TempDir
    Path temporaryDirectory;

    @Test
    void resolvesOfficialMetadataDownloadsVerifiedArtifactsAndIngestsClientJar() throws Exception {
        byte[] clientJar = clientJar();
        byte[] assetObject = "object-content".getBytes(StandardCharsets.UTF_8);
        String clientSha1 = Hashing.sha1(clientJar);
        String assetObjectSha1 = Hashing.sha1(assetObject);
        byte[] assetIndex = assetIndex(assetObjectSha1, assetObject.length);
        FakeHttpClient http = new FakeHttpClient();
        byte[] metadata = metadata(clientSha1, clientJar.length, assetIndex,
                uri("/asset-index.json"), uri("/downloads/client.jar"));
        byte[] manifest = manifest(Hashing.sha1(metadata), uri("/version/1.21.4.json"));
        http.put(MANIFEST_URI, manifest);
        http.put(uri("/version/1.21.4.json"), metadata);
        http.put(uri("/asset-index.json"), assetIndex);
        http.put(uri("/downloads/client.jar"), clientJar);
        http.put(uri("/objects/" + assetObjectSha1.substring(0, 2) + "/" + assetObjectSha1), assetObject);
        Path cache = temporaryDirectory.resolve("cache");
        MinecraftArtifactClient client = new MinecraftArtifactClient(
                cache,
                MANIFEST_URI,
                ASSET_OBJECT_BASE_URI,
                http);

        OfficialVersionArtifacts artifacts = client.resolveVersion(VersionId.of("1.21.4"));
        Path objectPath = client.downloadAssetObject(artifacts.assetIndex(), "minecraft/test/object.bin");
        var schema = new OfficialVersionIngestor(client).ingest(VersionId.of("1.21.4"));
        http.clear();
        var cachedSchema = new OfficialVersionIngestor(client).ingest(VersionId.of("1.21.4"));

        assertEquals("1.21.4", schema.minecraftVersion().value());
        assertEquals(46, schema.packFormat());
        assertEquals(2, schema.resources().size());
        assertTrue(schema.resources().stream().anyMatch(resource ->
                resource.physicalPath().equals("assets/minecraft/test/object.bin")));
        assertEquals("official-minecraft:1.21.4", schema.provenance().source());
        assertEquals(clientSha1, schema.provenance().artifactHashes().get("clientJar"));
        assertEquals(assetObjectSha1, Hashing.sha1(objectPath));
        assertTrue(Files.isRegularFile(artifacts.clientJar()));
        assertTrue(Files.isRegularFile(artifacts.assetIndexFile()));
        assertEquals(schema, cachedSchema);
    }

    @Test
    void reusesVerifiedCacheWithoutNetwork() throws Exception {
        byte[] clientJar = clientJar();
        byte[] assetIndex = assetIndex(Hashing.sha1("cached".getBytes(StandardCharsets.UTF_8)), 6);
        Path cache = temporaryDirectory.resolve("cache");

        FakeHttpClient http = new FakeHttpClient();
        byte[] metadata = metadata(Hashing.sha1(clientJar), clientJar.length, assetIndex,
                uri("/asset-index.json"), uri("/downloads/client.jar"));
        byte[] manifest = manifest(Hashing.sha1(metadata), uri("/version/1.21.4.json"));
        http.put(MANIFEST_URI, manifest);
        http.put(uri("/version/1.21.4.json"), metadata);
        http.put(uri("/asset-index.json"), assetIndex);
        http.put(uri("/downloads/client.jar"), clientJar);
        MinecraftArtifactClient client = new MinecraftArtifactClient(
                cache,
                MANIFEST_URI,
                ASSET_OBJECT_BASE_URI,
                http);
        client.resolveVersion(VersionId.of("1.21.4"));

        OfficialVersionArtifacts cached = client.resolveVersion(VersionId.of("1.21.4"));

        assertTrue(Files.isRegularFile(cached.clientJar()));
        assertTrue(Files.isRegularFile(cached.assetIndexFile()));
    }

    @Test
    void rejectsChecksumMismatchAndDoesNotLeaveInvalidArtifact() throws Exception {
        byte[] expected = "expected".getBytes(StandardCharsets.UTF_8);
        byte[] invalid = "invalid".getBytes(StandardCharsets.UTF_8);
        String expectedSha1 = Hashing.sha1(expected);
        Path cache = temporaryDirectory.resolve("cache");

        FakeHttpClient http = new FakeHttpClient();
        http.put(uri("/artifact"), invalid);
        MinecraftArtifactClient client = new MinecraftArtifactClient(
                cache,
                uri("/artifact"),
                ASSET_OBJECT_BASE_URI,
                http);
        Path destination = cache.resolve("artifact.bin");

        assertThrows(IOException.class, () -> client.downloadVerifiedArtifact(
                destination, uri("/artifact"), expectedSha1, invalid.length));
        assertFalse(Files.exists(destination));
    }

    @Test
    void rejectsUnsafeAssetObjectHashesAndNegativeSizes() throws Exception {
        MinecraftArtifactClient client = new MinecraftArtifactClient(
                temporaryDirectory.resolve("cache"),
                MANIFEST_URI,
                ASSET_OBJECT_BASE_URI,
                new FakeHttpClient());

        AssetIndex unsafeHash = new AssetIndex(Map.of(
                "minecraft/unsafe.bin", new AssetObject("../outside", 1)),
                false);
        AssetIndex negativeSize = new AssetIndex(Map.of(
                "minecraft/negative.bin", new AssetObject("0123456789012345678901234567890123456789", -1)),
                false);

        assertThrows(IOException.class, () -> client.downloadAssetObject(unsafeHash, "minecraft/unsafe.bin"));
        assertThrows(IOException.class, () -> client.downloadAssetObject(negativeSize, "minecraft/negative.bin"));
    }

    private static byte[] clientJar() throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (JarOutputStream jar = new JarOutputStream(bytes)) {
            put(jar, "pack.mcmeta", "{\"pack\":{\"pack_format\":46,\"description\":\"test\"}}".getBytes(StandardCharsets.UTF_8));
            put(jar, "assets/minecraft/textures/block/test.png", "png-payload".getBytes(StandardCharsets.UTF_8));
            put(jar, "com/example/NotAResource.class", new byte[]{0, 1, 2, 3});
        }
        return bytes.toByteArray();
    }

    private static byte[] manifest(String metadataSha1, URI metadataUri) {
        return ("{\"latest\":{\"release\":\"1.21.4\",\"snapshot\":\"1.21.4\"},"
                + "\"versions\":[{\"id\":\"1.21.4\",\"type\":\"release\","
                + "\"url\":\"" + metadataUri + "\",\"sha1\":\"" + metadataSha1 + "\"}]}")
                .getBytes(StandardCharsets.UTF_8);
    }

    private static byte[] metadata(
            String clientSha1,
            long clientSize,
            byte[] assetIndex,
            URI assetIndexUri,
            URI clientUri
    ) {
        String assetSha1 = Hashing.sha1(assetIndex);
        return ("{\"id\":\"1.21.4\",\"type\":\"release\",\"releaseTime\":\"2024-12-03T00:00:00+00:00\","
                + "\"assetIndex\":{\"id\":\"1.21.4\",\"sha1\":\"" + assetSha1 + "\",\"size\":"
                + assetIndex.length + ",\"totalSize\":1,\"url\":\"" + assetIndexUri + "\"},"
                + "\"downloads\":{\"client\":{\"sha1\":\"" + clientSha1 + "\",\"size\":"
                + clientSize + ",\"url\":\"" + clientUri + "\"}}}")
                .getBytes(StandardCharsets.UTF_8);
    }

    private static byte[] assetIndex(String objectSha1, long size) {
        return ("{\"objects\":{\"minecraft/test/object.bin\":{\"hash\":\"" + objectSha1
                + "\",\"size\":" + size + "}}}").getBytes(StandardCharsets.UTF_8);
    }

    private static URI uri(String path) {
        return URI.create("https://packport.test" + path);
    }

    private static void put(JarOutputStream jar, String name, byte[] value) throws IOException {
        jar.putNextEntry(new JarEntry(name));
        jar.write(value);
        jar.closeEntry();
    }

    private static final class FakeHttpClient extends HttpClient {
        private final Map<URI, byte[]> responses = new HashMap<>();

        private void put(URI uri, byte[] response) {
            responses.put(uri, response);
        }

        private void clear() {
            responses.clear();
        }

        @Override
        public Optional<CookieHandler> cookieHandler() {
            return Optional.empty();
        }

        @Override
        public Optional<Duration> connectTimeout() {
            return Optional.of(Duration.ofSeconds(1));
        }

        @Override
        public Redirect followRedirects() {
            return Redirect.NEVER;
        }

        @Override
        public Optional<ProxySelector> proxy() {
            return Optional.empty();
        }

        @Override
        public SSLContext sslContext() {
            try {
                return SSLContext.getDefault();
            } catch (NoSuchAlgorithmException exception) {
                throw new IllegalStateException(exception);
            }
        }

        @Override
        public SSLParameters sslParameters() {
            return new SSLParameters();
        }

        @Override
        public Optional<Authenticator> authenticator() {
            return Optional.empty();
        }

        @Override
        public Version version() {
            return Version.HTTP_1_1;
        }

        @Override
        public Optional<Executor> executor() {
            return Optional.empty();
        }

        @Override
        @SuppressWarnings("unchecked")
        public <T> HttpResponse<T> send(HttpRequest request, BodyHandler<T> responseBodyHandler)
                throws IOException {
            byte[] response = responses.get(request.uri());
            int status = response == null ? 404 : 200;
            InputStream body = new java.io.ByteArrayInputStream(response == null ? new byte[0] : response);
            return new FakeHttpResponse<>(status, request, (T) body);
        }

        @Override
        public <T> CompletableFuture<HttpResponse<T>> sendAsync(
                HttpRequest request,
                BodyHandler<T> responseBodyHandler
        ) {
            return CompletableFuture.failedFuture(new UnsupportedOperationException("async not used in test"));
        }

        @Override
        public <T> CompletableFuture<HttpResponse<T>> sendAsync(
                HttpRequest request,
                BodyHandler<T> responseBodyHandler,
                HttpResponse.PushPromiseHandler<T> pushPromiseHandler
        ) {
            return CompletableFuture.failedFuture(new UnsupportedOperationException("async not used in test"));
        }
    }

    private record FakeHttpResponse<T>(int statusCode, HttpRequest request, T body) implements HttpResponse<T> {
        @Override
        public Optional<HttpResponse<T>> previousResponse() {
            return Optional.empty();
        }

        @Override
        public HttpHeaders headers() {
            return HttpHeaders.of(Map.of(), (name, value) -> true);
        }

        @Override
        public URI uri() {
            return request.uri();
        }

        @Override
        public HttpClient.Version version() {
            return HttpClient.Version.HTTP_1_1;
        }

        @Override
        public Optional<SSLSession> sslSession() {
            return Optional.empty();
        }
    }
}
