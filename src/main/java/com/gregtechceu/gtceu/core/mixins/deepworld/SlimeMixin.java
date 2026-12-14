package com.gregtechceu.gtceu.core.mixins.deepworld;

import com.gregtechceu.gtceu.common.data.worldgen.GTDeepWorld;

import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Slime.class)
public class SlimeMixin {

    /** The heights for slimes in swamps and slime chunks are constants for a sea level of 63. */
    @ModifyExpressionValue(method = "checkSlimeSpawnRules",
                           at = @At(value = "INVOKE", target = "Lnet/minecraft/core/BlockPos;getY()I"))
    private static int gtceu$vanillaHeight(int y, @Local(argsOnly = true) LevelAccessor accessor) {
        return accessor instanceof Level level && GTDeepWorld.isDeep(level) ? y - GTDeepWorld.HEIGHT_OFFSET : y;
    }
}
