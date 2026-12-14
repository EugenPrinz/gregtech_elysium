package com.gregtechceu.gtceu.api.block;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

import org.jetbrains.annotations.NotNull;

/**
 * Ore grade: how much metal a single ore block holds. Experimental, see docs/design/ore-grade.md.
 * <p>
 * The grade is not stored anywhere: it is a smooth noise of the block position and the world seed, so a vein has
 * richer and poorer pockets. A grade multiplies the base raw ore drop of a GT ore block.
 */
public enum OreGrade {

    POOR(1),
    NORMAL(2),
    RICH(3);

    /** Size of a rich or poor pocket, in blocks. */
    private static final double SCALE = 1.0 / 12.0;
    /** Noise above this is rich, below the negated value is poor. */
    private static final double THRESHOLD = 0.3;
    /** Decorrelates the grade noise from terrain noise that uses the same seed. */
    private static final long SALT = 0x6f72_6567_7261_6465L;

    private static long cachedSeed;
    private static SimplexNoise cachedNoise;

    public final int yield;

    OreGrade(int yield) {
        this.yield = yield;
    }

    public Component getDisplayName() {
        return Component.translatable("gtceu.ore_grade." + name().toLowerCase());
    }

    public static @NotNull OreGrade of(long seed, BlockPos pos) {
        double value = noise(seed).getValue(pos.getX() * SCALE, pos.getY() * SCALE, pos.getZ() * SCALE);
        if (value > THRESHOLD) return RICH;
        if (value < -THRESHOLD) return POOR;
        return NORMAL;
    }

    private static synchronized SimplexNoise noise(long seed) {
        if (cachedNoise == null || cachedSeed != seed) {
            cachedNoise = new SimplexNoise(new XoroshiroRandomSource(seed ^ SALT));
            cachedSeed = seed;
        }
        return cachedNoise;
    }
}
