package com.gregtechceu.gtceu.core;

import net.minecraft.world.level.levelgen.WorldGenerationContext;

/**
 * Implemented by {@link WorldGenerationContext}. Vanilla data gives heights for a sea level of 63.
 * In the deep world type the sea is at 0, so absolute heights are moved by this offset when they are resolved.
 */
public interface IHeightOffset {

    int gtceu$getHeightOffset();

    void gtceu$setHeightOffset(int offset);

    /** Makes a context resolve absolute heights as they are, for heights that are written for the deep world. */
    static <T extends WorldGenerationContext> T withoutOffset(T context) {
        ((IHeightOffset) context).gtceu$setHeightOffset(0);
        return context;
    }
}
