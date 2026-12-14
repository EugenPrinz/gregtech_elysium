package com.gregtechceu.gtceu.core.mixins.deepworld.client;

import com.gregtechceu.gtceu.common.data.worldgen.GTDeepWorld;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelHeightAccessor;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ClientLevel.ClientLevelData.class)
public class ClientLevelDataMixin {

    /** Below the horizon the lower half of the sky is black. */
    @ModifyReturnValue(method = "getHorizonHeight", at = @At("RETURN"))
    private double gtceu$deepWorldHorizon(double height, LevelHeightAccessor accessor) {
        return accessor instanceof Level level && GTDeepWorld.isDeep(level) ? GTDeepWorld.SEA_LEVEL : height;
    }
}
