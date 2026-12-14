package com.gregtechceu.gtceu.core.mixins.client;

import com.gregtechceu.gtceu.radiation.client.RadiationScreenEffect;

import net.minecraft.client.renderer.GameRenderer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public class GameRendererMixin {

    // the same place where vanilla renders its own post effects
    @Inject(method = "render",
            at = @At(value = "INVOKE",
                     target = "Lnet/minecraft/client/renderer/LevelRenderer;doEntityOutline()V",
                     shift = At.Shift.AFTER))
    private void gtceu$renderRadiation(float partialTicks, long nanoTime, boolean renderLevel, CallbackInfo ci) {
        RadiationScreenEffect.render(partialTicks);
    }
}
