package com.gregtechceu.gtceu.core.mixins.deepworld;

import com.gregtechceu.gtceu.core.IHeightOffset;

import net.minecraft.world.level.levelgen.VerticalAnchor;
import net.minecraft.world.level.levelgen.WorldGenerationContext;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(VerticalAnchor.Absolute.class)
public class AbsoluteAnchorMixin {

    @ModifyReturnValue(method = "resolveY", at = @At("RETURN"))
    private int gtceu$offset(int y, @Nullable WorldGenerationContext context) {
        return context == null ? y : y + ((IHeightOffset) context).gtceu$getHeightOffset();
    }
}
