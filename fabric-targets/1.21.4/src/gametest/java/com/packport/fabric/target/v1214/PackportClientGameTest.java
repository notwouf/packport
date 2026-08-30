package com.packport.fabric.target.v1214;

import com.packport.runtime.VirtualResourcePack;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.resources.Resource;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

/** Client-side smoke gate for the native pack-list presentation contract. */
public final class PackportClientGameTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        VirtualResourcePack pack = PackportTargetMod.runtimePack();
        if (pack == null) {
            throw new AssertionError("Packport main entrypoint did not initialize on the client");
        }
        if (!pack.metadata().suppressVanillaIncompatibilityOverlay()) {
            throw new AssertionError("The adapted pack must not expose the vanilla red incompatibility marker");
        }
        String sourceVersion = pack.metadata().sourceMinecraftVersion()
                .orElseThrow(() -> new AssertionError("The native pack list needs a source version"))
                .value();
        if (!sourceVersion.equals("1.8.9")) {
            throw new AssertionError("Unexpected source version: " + sourceVersion);
        }

        Pack nativePack = context.computeOnClient(client ->
                client.getResourcePackRepository().getPack(PackportTargetMod.PACK_ID));
        if (nativePack == null) {
            throw new AssertionError("Packport pack is missing from Minecraft's native pack list");
        }
        if (nativePack.getCompatibility() != net.minecraft.server.packs.repository.PackCompatibility.COMPATIBLE) {
            throw new AssertionError("Adapted Packport pack still has the vanilla incompatible overlay state");
        }
        if (!nativePack.getDescription().getString().contains("source Minecraft version: 1.8.9")) {
            throw new AssertionError("Native pack-list description does not expose the source version");
        }

        boolean selected = context.computeOnClient(client ->
                client.getResourcePackRepository().addPack(PackportTargetMod.PACK_ID));
        if (!selected) {
            throw new AssertionError("Packport pack could not be selected through the native repository");
        }
        CompletableFuture<Void> reload = context.computeOnClient(Minecraft::reloadResourcePacks);
        context.waitFor(client -> reload.isDone(), 200);
        try {
            reload.join();
        } catch (CompletionException exception) {
            throw new AssertionError("Native resource-pack reload failed", exception.getCause());
        }

        ResourceLocation resourceId = ResourceLocation.fromNamespaceAndPath("packport", "runtime/smoke.txt");
        Resource resource = context.computeOnClient(client ->
                client.getResourceManager().getResource(resourceId).orElse(null));
        if (resource == null) {
            throw new AssertionError("Native ResourceManager cannot see the virtual Packport resource");
        }
        try (var stream = resource.open()) {
            String content = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            if (!content.equals("packport-runtime-ok")) {
                throw new AssertionError("Unexpected native resource content: " + content);
            }
        } catch (Exception exception) {
            throw new AssertionError("Native virtual resource could not be read", exception);
        }

        context.takeScreenshot("packport-1-21-4-pack-metadata");
    }
}
