package com.gregtechceu.gtceu.core.mixins.deepworld;

import com.gregtechceu.gtceu.common.data.worldgen.GTDeepWorld;

import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.structure.structures.OceanMonumentPieces;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(OceanMonumentPieces.MonumentBuilding.class)
public class MonumentBuildingMixin {

    /** The monument clears water up to this height, which would be a tower of water above a lower sea. */
    @ModifyExpressionValue(method = "postProcess", at = @At(value = "CONSTANT", args = "intValue=64"))
    private int gtceu$offsetWaterHeight(int y, @Local(argsOnly = true) WorldGenLevel level) {
        return GTDeepWorld.isDeep(level.getLevel()) ? y + GTDeepWorld.HEIGHT_OFFSET : y;
    }
}
