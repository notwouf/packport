package com.packport.fabric.target.v1214;

import com.packport.runtime.ResourceId;
import com.packport.runtime.VirtualResource;
import com.packport.runtime.VirtualResourcePack;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.metadata.MetadataSectionType;
import net.minecraft.server.packs.metadata.pack.PackMetadataSection;
import net.minecraft.server.packs.resources.IoSupplier;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.Set;

/**
 * Minecraft 1.21.4 PackResources view over the loader-neutral Packport pack.
 *
 * <p>The object is deliberately read-only. Every lookup creates a fresh
 * stream from the immutable common-runtime snapshot.</p>
 */
final class PackportVirtualPackResources implements PackResources {
    private final VirtualResourcePack pack;
    private final PackLocationInfo location;
    private final PackMetadataSection metadata;

    PackportVirtualPackResources(VirtualResourcePack pack, PackLocationInfo location) {
        this.pack = pack;
        this.location = location;
        Component description = Component.literal(
                "Packport adapted pack — source Minecraft version: "
                        + pack.metadata().sourceMinecraftVersion().map(version -> version.value()).orElse("unknown")
        );
        int currentPackFormat = net.minecraft.SharedConstants.getCurrentVersion()
                .getPackVersion(PackType.CLIENT_RESOURCES);
        this.metadata = new PackMetadataSection(description, currentPackFormat, Optional.empty());
    }

    @Override
    public IoSupplier<InputStream> getRootResource(String... path) {
        if (path.length == 1 && PackResources.PACK_META.equals(path[0])) {
            byte[] json = ("{\"pack\":{\"pack_format\":"
                    + metadata.packFormat()
                    + ",\"description\":\""
                    + escapeJson(metadata.description().getString())
                    + "\"}}\n").getBytes(StandardCharsets.UTF_8);
            return () -> new ByteArrayInputStream(json);
        }
        return null;
    }

    @Override
    public IoSupplier<InputStream> getResource(PackType packType, ResourceLocation id) {
        if (packType != PackType.CLIENT_RESOURCES) {
            return null;
        }
        try {
            ResourceId commonId = ResourceId.of(id.getNamespace(), id.getPath());
            return pack.lookup(commonId).<IoSupplier<InputStream>>map(resource -> resource::openStream).orElse(null);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    @Override
    public void listResources(PackType packType, String namespace, String prefix, ResourceOutput output) {
        if (packType != PackType.CLIENT_RESOURCES || !pack.namespaces().contains(namespace)) {
            return;
        }
        for (ResourceId id : pack.list(namespace, prefix)) {
            VirtualResource resource = pack.lookup(id).orElse(null);
            if (resource != null) {
                output.accept(ResourceLocation.fromNamespaceAndPath(id.namespace(), id.path()),
                        resource::openStream);
            }
        }
    }

    @Override
    public Set<String> getNamespaces(PackType packType) {
        return packType == PackType.CLIENT_RESOURCES ? pack.namespaces() : Set.of();
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T getMetadataSection(MetadataSectionType<T> type) {
        if (type == PackMetadataSection.TYPE) {
            return (T) metadata;
        }
        return null;
    }

    @Override
    public PackLocationInfo location() {
        return location;
    }

    @Override
    public void close() {
        pack.close();
    }

    private static String escapeJson(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
