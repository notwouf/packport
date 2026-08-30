package com.packport.fabric.target.v1214;

import com.packport.runtime.VirtualResource;
import com.packport.runtime.VirtualResourcePack;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;

import java.nio.charset.StandardCharsets;

/** Server GameTest proving the version-pinned mod and runtime contract load. */
public final class PackportRuntimeGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE)
    public void runtimeContractLoads(GameTestHelper helper) {
        helper.assertBlockPresent(Blocks.AIR, 0, 0, 0);

        VirtualResourcePack pack = PackportTargetMod.runtimePack();
        if (pack == null) {
            throw new AssertionError("Packport main entrypoint did not initialize");
        }
        if (!pack.readOnly()) {
            throw new AssertionError("Packport target must expose a read-only virtual pack");
        }
        if (!pack.metadata().suppressVanillaIncompatibilityOverlay()) {
            throw new AssertionError("Adapted Packport target must suppress the vanilla incompatibility marker");
        }
        if (!pack.metadata().sourceMinecraftVersion().orElseThrow().value().equals("1.8.9")) {
            throw new AssertionError("Packport target must retain the source Minecraft version");
        }

        VirtualResource resource = pack.lookup(PackportTargetMod.smokeResource()).orElseThrow(
                () -> new AssertionError("Packport smoke resource is missing")
        );
        String content = new String(resource.copyBytes(), StandardCharsets.UTF_8);
        if (!content.equals("packport-runtime-ok")) {
            throw new AssertionError("Unexpected Packport smoke resource content: " + content);
        }
        if (!pack.list("packport", "runtime").equals(java.util.List.of(PackportTargetMod.smokeResource()))) {
            throw new AssertionError("Packport resource listing is not deterministic");
        }

        helper.succeed();
    }
}
