package com.packport.runtime;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.HexFormat;
import java.util.Objects;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * An immutable, memory-backed virtual resource.
 *
 * <p>The byte array is copied at construction and whenever it is returned to a
 * caller. A loader bridge can therefore expose the resource without providing
 * a mutation path back into the virtual pack.</p>
 */
public final class VirtualResource {
    private final ResourceId id;
    private final byte[] content;
    private final String sha256;

    private VirtualResource(ResourceId id, byte[] content) {
        this.id = Objects.requireNonNull(id, "id");
        this.content = Objects.requireNonNull(content, "content").clone();
        this.sha256 = sha256(this.content);
    }

    public static VirtualResource of(ResourceId id, byte[] content) {
        return new VirtualResource(id, content);
    }

    public ResourceId id() {
        return id;
    }

    public long length() {
        return content.length;
    }

    public String sha256() {
        return sha256;
    }

    /** Returns a new stream on every call. */
    public InputStream openStream() {
        return new ByteArrayInputStream(content);
    }

    /** Returns a defensive copy of the resource bytes. */
    public byte[] copyBytes() {
        return content.clone();
    }

    private static String sha256(byte[] bytes) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(bytes));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("JRE does not provide SHA-256", exception);
        }
    }
}
