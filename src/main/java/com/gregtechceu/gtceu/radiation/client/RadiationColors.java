package com.gregtechceu.gtceu.radiation.client;

import com.gregtechceu.gtceu.radiation.RadiationLevel;

import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;

/** The colors of {@link RadiationLevel}, always opaque. */
public final class RadiationColors {

    private RadiationColors() {}

    /** Changes smoothly from one level to the next. */
    public static int getColor(double radiation) {
        RadiationLevel level = RadiationLevel.of(radiation);
        if (level == RadiationLevel.SAFE) return getColor(level);
        RadiationLevel previous = RadiationLevel.values()[level.ordinal() - 1];
        double progress = Math.log(radiation / previous.limit) / Math.log(level.limit / previous.limit);
        return FastColor.ARGB32.lerp((float) Mth.clamp(progress, 0, 1), getColor(previous), getColor(level));
    }

    public static int getColor(RadiationLevel level) {
        Integer color = level.color.getColor();
        return 0xFF000000 | (color == null ? 0xFFFFFF : color);
    }
}
