package com.gregtechceu.gtceu.radiation;

import net.minecraft.ChatFormatting;

/**
 * How dangerous radiation is. Every level is 10 times stronger than the one before.
 */
public enum RadiationLevel {

    /** The body recovers faster than it is harmed. */
    SAFE(10, ChatFormatting.GREEN),
    ELEVATED(100, ChatFormatting.YELLOW),
    HIGH(1_000, ChatFormatting.GOLD),
    EXTREME(10_000, ChatFormatting.RED),
    DEADLY(RadiationField.MAX_RADIATION, ChatFormatting.LIGHT_PURPLE);

    /** The strongest radiation that still belongs to this level, in mSv/h. */
    public final double limit;
    public final ChatFormatting color;

    RadiationLevel(double limit, ChatFormatting color) {
        this.limit = limit;
        this.color = color;
    }

    public static RadiationLevel of(double radiation) {
        for (RadiationLevel level : values()) {
            if (radiation <= level.limit) return level;
        }
        return DEADLY;
    }
}
