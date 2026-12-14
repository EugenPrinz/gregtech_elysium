package com.gregtechceu.gtceu.radiation;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Finds the surface that someone at a certain height would see below them, or in front of them if they look at a hill.
 */
public final class GroundFinder {

    private static final int MAX_STEPS = 64;

    private GroundFinder() {}

    /**
     * @param eyeY the height to begin at
     * @return the height of the surface of the ground or the water, or NaN if there is none nearby
     */
    public static double findGround(BlockGetter level, int x, double eyeY, int z) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, Mth.floor(eyeY), z);
        double height = getHeight(level, pos);

        if (Double.isNaN(height)) {
            for (int i = 0; i < MAX_STEPS && Double.isNaN(height); i++) {
                height = getHeight(level, pos.move(Direction.DOWN));
            }
            return height;
        }
        // inside a hill, go up until there is nothing on top
        for (int i = 0; i < MAX_STEPS; i++) {
            double next = getHeight(level, pos.move(Direction.UP));
            if (Double.isNaN(next)) return height;
            height = next;
        }
        return Double.NaN;
    }

    /** @return the height of the top of the block, or NaN if it is empty */
    private static double getHeight(BlockGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        double top = Math.max(state.getCollisionShape(level, pos).max(Direction.Axis.Y),
                state.getFluidState().getHeight(level, pos));
        return top > 0 ? pos.getY() + top : Double.NaN;
    }
}
