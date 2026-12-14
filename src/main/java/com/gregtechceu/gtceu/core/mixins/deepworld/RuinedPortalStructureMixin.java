package com.gregtechceu.gtceu.core.mixins.deepworld;

import com.gregtechceu.gtceu.common.data.worldgen.GTDeepWorld;
import com.gregtechceu.gtceu.common.worldgen.DeepChunkGenerator;

import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.structures.RuinedPortalStructure;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(RuinedPortalStructure.class)
public class RuinedPortalStructureMixin {

    /** Keeps buried portals above the strata of the deep world. */
    @ModifyExpressionValue(method = "findSuitableY",
                           at = @At(value = "INVOKE",
                                    target = "Lnet/minecraft/world/level/LevelHeightAccessor;getMinBuildHeight()I"))
    private static int gtceu$stayInVanillaTerrain(int minY, @Local(argsOnly = true) ChunkGenerator generator) {
        return generator instanceof DeepChunkGenerator ? generator.getMinY() : minY;
    }

    @ModifyExpressionValue(method = "findSuitableY", at = @At(value = "CONSTANT", args = "intValue=70"))
    private static int gtceu$offsetMountainHeight(int y, @Local(argsOnly = true) ChunkGenerator generator) {
        return generator instanceof DeepChunkGenerator ? y + GTDeepWorld.HEIGHT_OFFSET : y;
    }
}
