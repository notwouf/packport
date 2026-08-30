package com.packport.fabric.target.v262;

import com.packport.runtime.ResourceId;
import com.packport.runtime.VirtualResource;
import com.packport.runtime.VirtualResourcePack;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.metadata.MetadataSectionType;
import net.minecraft.server.packs.metadata.pack.PackFormat;
import net.minecraft.server.packs.metadata.pack.PackMetadataSection;
import net.minecraft.server.packs.resources.IoSupplier;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Set;

/** Minecraft 26.2 PackResources view over the loader-neutral Packport pack. */
final class PackportVirtualPackResources implements PackResources {
    private final VirtualResourcePack pack;
    private final PackLocationInfo location;
    private final PackFormat currentPackFormat;
    private final PackMetadataSection metadata;

    PackportVirtualPackResources(VirtualResourcePack pack, PackLocationInfo location) {
        this.pack = pack;
        this.location = location;
        this.currentPackFormat = net.minecraft.SharedConstants.getCurrentVersion()
                .packVersion(PackType.CLIENT_RESOURCES);
        Component description = Component.literal(
                "Packport adapted pack — source Minecraft version: "
                        + pack.metadata().sourceMinecraftVersion().map(version -> version.value()).orElse("unknown")
        );
        this.metadata = new PackMetadataSection(description, currentPackFormat.minorRange());
    }

    @Override
    public IoSupplier<InputStream> getRootResource(String... path) {
        if (path.length == 1 && PackResources.PACK_META.equals(path[0])) {
            byte[] json = ("{\"pack\":{\"pack_format\":{\"major\":"
                    + currentPackFormat.major()
                    + ",\"minor\":"
                    + currentPackFormat.minor()
                    + "},\"description\":\""
                    + escapeJson(metadata.description().getString())
                    + "\"}}\n").getBytes(StandardCharsets.UTF_8);
            return () -> new ByteArrayInputStream(json);
        }
        return null;
    }

    @Override
    public IoSupplier<InputStream> getResource(PackType packType, Identifier id) {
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
                output.accept(Identifier.fromNamespaceAndPath(id.namespace(), id.path()),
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
        if (type == PackMetadataSection.CLIENT_TYPE || type == PackMetadataSection.FALLBACK_TYPE) {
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
