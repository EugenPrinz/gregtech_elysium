package com.gregtechceu.gtceu.core.mixins.deepworld;

import com.gregtechceu.gtceu.common.data.worldgen.GTDeepWorld;
import com.gregtechceu.gtceu.common.worldgen.DeepChunkGenerator;
import com.gregtechceu.gtceu.core.IHeightOffset;

import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.WorldGenerationContext;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WorldGenerationContext.class)
public class WorldGenerationContextMixin implements IHeightOffset {

    @Unique
    private int gtceu$heightOffset;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void gtceu$findHeightOffset(ChunkGenerator generator, LevelHeightAccessor level, CallbackInfo ci) {
        if (generator instanceof DeepChunkGenerator) gtceu$heightOffset = GTDeepWorld.HEIGHT_OFFSET;
    }

    @Override
    public int gtceu$getHeightOffset() {
        return gtceu$heightOffset;
    }

    @Override
    public void gtceu$setHeightOffset(int offset) {
        gtceu$heightOffset = offset;
    }
}
