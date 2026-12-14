package com.gregtechceu.gtceu.core.mixins.deepworld;

import com.gregtechceu.gtceu.common.data.worldgen.GTDeepWorld;
import com.gregtechceu.gtceu.common.worldgen.DeepChunkGenerator;

import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.structures.WoodlandMansionStructure;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(WoodlandMansionStructure.class)
public class WoodlandMansionStructureMixin {

    @ModifyExpressionValue(method = "findGenerationPoint", at = @At(value = "CONSTANT", args = "intValue=60"))
    private int gtceu$offsetLowestHeight(int y, @Local(argsOnly = true) Structure.GenerationContext context) {
        return context.chunkGenerator() instanceof DeepChunkGenerator ? y + GTDeepWorld.HEIGHT_OFFSET : y;
    }
}
