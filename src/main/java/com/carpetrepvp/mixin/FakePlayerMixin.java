package com.carpetrepvp.mixin;

import carpet.patches.EntityPlayerMPFake;
import com.carpetrepvp.PvPController;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityPlayerMPFake.class)
public abstract class FakePlayerMixin {
    @Inject(method = "tick", at = @At("TAIL"))
    private void onFakePlayerTick(CallbackInfo ci) {
        PvPController.tick((ServerPlayerEntity) (Object) this);
    }
}
