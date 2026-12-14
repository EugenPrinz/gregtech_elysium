package com.gregtechceu.gtceu.core.mixins.deepworld;

import net.minecraft.world.level.levelgen.SurfaceSystem;
import net.minecraft.world.level.levelgen.WorldGenerationContext;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SurfaceSystem.class)
public class SurfaceSystemMixin {

    /**
     * Stops surface rules where the generator's noise settings end. In vanilla that is the bottom of the world.
     * In the deep world type there are hundreds of blocks of finished rock below.
     */
    @ModifyExpressionValue(method = "buildSurface",
                           at = @At(value = "INVOKE",
                                    target = "Lnet/minecraft/world/level/chunk/ChunkAccess;getMinBuildHeight()I"))
    private int gtceu$stopAtGeneratorBottom(int minY, @Local(argsOnly = true) WorldGenerationContext context) {
        return Math.max(minY, context.getMinGenY());
    }
}
