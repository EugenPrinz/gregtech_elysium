package com.gregtechceu.gtceu.core.mixins.deepworld;

import com.gregtechceu.gtceu.core.IHeightOffset;

import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldGenerationContext;
import net.minecraft.world.level.levelgen.structure.structures.JigsawStructure;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Optional;

@Mixin(JigsawStructure.class)
public class JigsawStructureMixin {

    @Shadow
    @Final
    private Optional<Heightmap.Types> projectStartToHeightmap;

    /** Villages and the like give their start height relative to the terrain, it must not be moved. */
    @ModifyExpressionValue(method = "findGenerationPoint",
                           at = @At(value = "NEW",
                                    target = "net/minecraft/world/level/levelgen/WorldGenerationContext"))
    private WorldGenerationContext gtceu$keepRelativeHeight(WorldGenerationContext context) {
        return projectStartToHeightmap.isPresent() ? IHeightOffset.withoutOffset(context) : context;
    }
}
