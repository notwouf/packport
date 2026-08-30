package com.packport.fabric.target.v262;

import com.packport.runtime.VirtualResourcePack;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.resources.Resource;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

/** Client GameTest proving the client can load the target's runtime contract. */
@SuppressWarnings("UnstableApiUsage")
public final class PackportRuntimeClientGameTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        VirtualResourcePack pack = PackportTargetMod.runtimePack();
        if (pack == null) {
            throw new AssertionError("Packport 26.2 main entrypoint did not initialize on the client");
        }
        if (pack.lookup(PackportTargetMod.smokeResource()).isEmpty()) {
            throw new AssertionError("Packport 26.2 client smoke resource is missing");
        }
        if (!pack.metadata().suppressVanillaIncompatibilityOverlay()) {
            throw new AssertionError("The adapted client pack must not expose the vanilla red marker");
        }
        if (!pack.metadata().sourceMinecraftVersion().orElseThrow().value().equals("1.8.9")) {
            throw new AssertionError("The client pack list must receive the original source version");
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

        Identifier resourceId = Identifier.fromNamespaceAndPath("packport", "runtime/smoke.txt");
        Resource resource = context.computeOnClient(client ->
                client.getResourceManager().getResource(resourceId).orElse(null));
        if (resource == null) {
            throw new AssertionError("Native ResourceManager cannot see the virtual Packport resource");
        }
        try (var stream = resource.open()) {
            String content = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            if (!content.equals("packport-runtime-26.2-ok")) {
                throw new AssertionError("Unexpected native resource content: " + content);
            }
        } catch (Exception exception) {
            throw new AssertionError("Native virtual resource could not be read", exception);
        }

        try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
            // The 26.2 client GameTest API exposes the integrated server and
            // world save through TestSingleplayerContext rather than the
            // older getClientLevel() helper. Waiting on the client context is
            // sufficient for this smoke test and keeps the assertion focused
            // on Packport classloading.
            context.waitTicks(2);
            context.takeScreenshot("packport-26-2-runtime-contract");
        }
    }
}
