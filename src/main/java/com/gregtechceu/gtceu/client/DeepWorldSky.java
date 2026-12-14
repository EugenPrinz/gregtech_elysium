package com.gregtechceu.gtceu.client;

import com.gregtechceu.gtceu.common.data.worldgen.GTDeepWorld;

import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Colors of the sky and the fog far below the surface of the deep world.
 * <p>
 * Caves there can be longer than the view distance, and vanilla shows the blue sky at their far end.
 */
public class DeepWorldSky {

    private static final Vec3 DARKNESS = Vec3.ZERO;
    private static final Vec3 MAGMA_GLOW = new Vec3(0.24, 0.07, 0.02);

    /** Below this height the sky gets dark, within {@link #FADE} blocks. */
    private static final int DARK_BELOW = GTDeepWorld.SEA_LEVEL - 64;
    private static final int FADE = 64;

    public static Vec3 colorAt(Level level, double y, Vec3 color) {
        if (y >= DARK_BELOW || !GTDeepWorld.isDeep(level)) return color;
        Vec3 underground = DARKNESS.lerp(MAGMA_GLOW,
                Mth.clampedMap(y, GTDeepWorld.MAGMA_TOP, GTDeepWorld.MAGMA_TOP - FADE, 0, 1));
        return color.lerp(underground, Mth.clampedMap(y, DARK_BELOW, DARK_BELOW - FADE, 0, 1));
    }
}
