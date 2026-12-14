package com.gregtechceu.gtceu.core.mixins.deepworld;

import com.gregtechceu.gtceu.common.data.worldgen.GTDeepWorld;

import net.minecraft.world.level.Level;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Level.class)
public class LevelSeaLevelMixin {

    /** Mobs use this constant, the world generator has its own setting. */
    @ModifyReturnValue(method = "getSeaLevel", at = @At("RETURN"))
    private int gtceu$deepWorldSeaLevel(int seaLevel) {
        return GTDeepWorld.isDeep((Level) (Object) this) ? GTDeepWorld.SEA_LEVEL : seaLevel;
    }
}
