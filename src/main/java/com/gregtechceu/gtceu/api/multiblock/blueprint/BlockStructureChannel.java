package com.gregtechceu.gtceu.api.multiblock.blueprint;

import com.gregtechceu.gtceu.api.multiblock.pattern.PatternState;
import com.gregtechceu.gtceu.utils.memoization.GTMemoizer;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import lombok.Getter;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.List;
import java.util.function.Supplier;

/**
 * Lets the player choose one of several blocks, usually the same block in different tiers.
 * <p>
 * Use it together with {@link com.gregtechceu.gtceu.api.multiblock.Predicates#tiered Predicates.tiered} to make
 * a multiblock that has to be built from one tier.
 */
public class BlockStructureChannel extends StructureChannel {

    /// Whether a multiblock only works if all of these blocks are the same.
    @Getter
    private final boolean uniform;
    private final Supplier<List<Block>> blocks;
    private final Supplier<List<Option>> options;

    /**
     * @param blocks the blocks from the lowest tier to the highest. Only called after all blocks have been registered
     */
    public BlockStructureChannel(String id, boolean uniform, Supplier<List<Block>> blocks) {
        super(id);
        this.uniform = uniform;
        this.blocks = GTMemoizer.memoize(blocks);
        this.options = GTMemoizer.memoize(() -> getBlocks().stream()
                .map(block -> new Option(getKey(block), block.getName(), new ItemStack(block)))
                .toList());
    }

    private static String getKey(Block block) {
        return BuiltInRegistries.BLOCK.getKey(block).toString();
    }

    public List<Block> getBlocks() {
        return blocks.get();
    }

    public @Nullable Block getBlock(@Nullable String option) {
        if (option == null) return null;
        for (Block block : getBlocks()) {
            if (getKey(block).equals(option)) return block;
        }
        return null;
    }

    /// @return the position of the block in {@link #getBlocks()}, -1 if it does not belong to this channel
    public int getTier(Block block) {
        return getBlocks().indexOf(block);
    }

    /// @return the tier a formed multiblock is built from, -1 if it has no such blocks
    public int findTier(PatternState state) {
        for (var info : state.getCache().values()) {
            int tier = getTier(info.getBlockState().getBlock());
            if (tier != -1) return tier;
        }
        return -1;
    }

    @Override
    public List<Option> getOptions() {
        return options.get();
    }

    @Override
    public boolean appliesTo(Block block) {
        return getBlocks().contains(block);
    }

    @Override
    public @Nullable String getOptionOf(Block block) {
        return appliesTo(block) ? getKey(block) : null;
    }

    @Override
    public @Nullable Block choose(String option, Block expected, Collection<Block> allowed) {
        Block block = getBlock(option);
        return block != null && allowed.contains(block) ? block : null;
    }
}
