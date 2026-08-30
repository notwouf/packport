package com.packport.fabric.target.v1214.mixin;

import com.packport.fabric.target.v1214.PackportTargetMod;
import net.minecraft.client.resources.ClientPackSource;
import net.minecraft.server.packs.repository.Pack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BiConsumer;
import java.util.function.Function;

/** Adds the immutable Packport pack to Minecraft's normal client pack list. */
@Mixin(ClientPackSource.class)
abstract class ClientPackSourceMixin {
    @Inject(method = "populatePackList", at = @At("TAIL"))
    private void packport$addVirtualPack(
            BiConsumer<String, Function<String, Pack>> packs,
            CallbackInfo callbackInfo
    ) {
        packs.accept(PackportTargetMod.PACK_ID, ignored -> PackportTargetMod.createNativePack());
    }
}
