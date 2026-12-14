package com.gregtechceu.gtceu.common.block;

import com.gregtechceu.gtceu.api.block.ActiveBlock;
import com.gregtechceu.gtceu.api.block.property.GTBlockStateProperties;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.ParametersAreNonnullByDefault;

/**
 * The falling part of the steam hammer. In a formed hammer the blocks are active: they stay where they are, but the
 * machine draws them, because the head has to move.
 */
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class SteamHammerHeadBlock extends ActiveBlock {

    public SteamHammerHeadBlock(Properties properties) {
        super(properties);
    }

    @Override
    @SuppressWarnings("deprecation")
    public RenderShape getRenderShape(BlockState state) {
        return state.getValue(GTBlockStateProperties.ACTIVE) ? RenderShape.INVISIBLE : RenderShape.MODEL;
    }
}
