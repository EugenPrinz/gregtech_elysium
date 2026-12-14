package com.gregtechceu.gtceu.radiation.reactor;

import com.gregtechceu.gtceu.radiation.RadiationContent;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import org.jetbrains.annotations.Nullable;

/** What is left of a molten reactor core. It becomes harmless rock after a long time. */
public class CoriumBlock extends BaseEntityBlock {

    public CoriumBlock(Properties properties) {
        super(properties);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return RadiationContent.CORIUM_ENTITY.create(pos, state);
    }

    @Override
    @SuppressWarnings("deprecation")
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getBlockEntity(pos) instanceof CoriumBlockEntity corium && corium.isHarmless()) {
            level.setBlockAndUpdate(pos, Blocks.BASALT.defaultBlockState());
        }
    }
}
