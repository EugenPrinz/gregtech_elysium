package com.gregtechceu.gtceu.radiation;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import brachy.modularui.factory.UIFactories;
import org.jetbrains.annotations.Nullable;

/**
 * A block to try out radiation with.
 */
@SuppressWarnings("deprecation")
public class RadiationSourceBlock extends Block implements EntityBlock {

    public RadiationSourceBlock(Properties properties) {
        super(properties);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return RadiationContent.RADIATION_SOURCE_ENTITY.create(pos, state);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                 BlockHitResult hit) {
        if (!level.isClientSide) UIFactories.blockEntity().open(player, pos);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
