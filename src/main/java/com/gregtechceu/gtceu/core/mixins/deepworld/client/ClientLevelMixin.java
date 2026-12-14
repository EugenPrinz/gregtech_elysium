package com.gregtechceu.gtceu.core.mixins.deepworld.client;

import com.gregtechceu.gtceu.client.DeepWorldSky;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ClientLevel.class)
public class ClientLevelMixin {

    @ModifyReturnValue(method = "getSkyColor", at = @At("RETURN"))
    private Vec3 gtceu$darkenUnderground(Vec3 color, Vec3 cameraPosition) {
        return DeepWorldSky.colorAt((ClientLevel) (Object) this, cameraPosition.y, color);
    }
}
