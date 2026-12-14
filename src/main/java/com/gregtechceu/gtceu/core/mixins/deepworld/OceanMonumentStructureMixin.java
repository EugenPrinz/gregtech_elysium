package com.gregtechceu.gtceu.core.mixins.deepworld;

import com.gregtechceu.gtceu.common.data.worldgen.GTDeepWorld;
import com.gregtechceu.gtceu.common.worldgen.DeepChunkGenerator;

import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.structures.OceanMonumentStructure;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** The height of an ocean monument is a constant in its code. Moves the finished building instead. */
@Mixin(OceanMonumentStructure.class)
public class OceanMonumentStructureMixin {

    @ModifyExpressionValue(method = "generatePieces",
                           at = @At(value = "INVOKE",
                                    target = "Lnet/minecraft/world/level/levelgen/structure/structures/OceanMonumentStructure;createTopPiece(Lnet/minecraft/world/level/ChunkPos;Lnet/minecraft/world/level/levelgen/WorldgenRandom;)Lnet/minecraft/world/level/levelgen/structure/StructurePiece;"))
    private static StructurePiece gtceu$moveNewMonument(StructurePiece building,
                                                        @Local(argsOnly = true) Structure.GenerationContext context) {
        if (context.chunkGenerator() instanceof DeepChunkGenerator) gtceu$move(building, GTDeepWorld.HEIGHT_OFFSET);
        return building;
    }

    /** A loaded monument is built anew at the constant height, only the bounding box is saved. */
    @ModifyReturnValue(method = "regeneratePiecesAfterLoad", at = @At("RETURN"))
    private static PiecesContainer gtceu$moveLoadedMonument(PiecesContainer regenerated,
                                                            @Local(argsOnly = true) PiecesContainer loaded) {
        if (!loaded.isEmpty() && regenerated != loaded) {
            StructurePiece building = regenerated.pieces().get(0);
            gtceu$move(building, loaded.pieces().get(0).getBoundingBox().minY() - building.getBoundingBox().minY());
        }
        return regenerated;
    }

    @Unique
    private static void gtceu$move(StructurePiece building, int y) {
        building.move(0, y, 0);
        ((MonumentBuildingAccessor) building).gtceu$getChildPieces().forEach(piece -> piece.move(0, y, 0));
    }
}
