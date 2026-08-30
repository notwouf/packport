package com.packport.fabric.target.v262;

import com.packport.runtime.VirtualResource;
import com.packport.runtime.VirtualResourcePack;
import net.fabricmc.fabric.api.gametest.v1.CustomTestMethodInvoker;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;

import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;

/** Server GameTest proving that the 26.2 mod and local runtime contract load. */
public final class PackportRuntimeGameTest implements CustomTestMethodInvoker {
    @GameTest
    public void runtimeContractLoads(GameTestHelper helper) {
        helper.assertBlockPresent(Blocks.AIR, 0, 0, 0);

        VirtualResourcePack pack = PackportTargetMod.runtimePack();
        if (pack == null) {
            throw new AssertionError("Packport 26.2 main entrypoint did not initialize");
        }
        if (!pack.readOnly()) {
            throw new AssertionError("Packport 26.2 target must expose a read-only runtime pack");
        }
        if (!pack.metadata().suppressVanillaIncompatibilityOverlay()) {
            throw new AssertionError("Adapted Packport packs must suppress the vanilla incompatibility marker");
        }
        if (!pack.metadata().sourceMinecraftVersion().orElseThrow().value().equals("1.8.9")) {
            throw new AssertionError("Packport 26.2 target must retain the source Minecraft version");
        }

        VirtualResource resource = pack.lookup(PackportTargetMod.smokeResource()).orElseThrow(
                () -> new AssertionError("Packport 26.2 smoke resource is missing")
        );
        String content = new String(resource.copyBytes(), StandardCharsets.UTF_8);
        if (!content.equals("packport-runtime-26.2-ok")) {
            throw new AssertionError("Unexpected Packport 26.2 smoke resource content: " + content);
        }

        helper.succeed();
    }

    @Override
    public void invokeTestMethod(GameTestHelper helper, Method method)
            throws ReflectiveOperationException {
        helper.setBlock(0, 0, 0, Blocks.AIR);
        method.invoke(this, helper);
    }
}
