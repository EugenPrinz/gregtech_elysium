package com.gregtechceu.gtceu.api.multiblock.blueprint;

import com.gregtechceu.gtceu.api.multiblock.MultiPredicate;
import com.gregtechceu.gtceu.api.multiblock.predicates.BasePredicate;
import com.gregtechceu.gtceu.api.multiblock.util.BlockInfo;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import com.mojang.serialization.Codec;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * What the player has chosen in every {@link StructureChannel}. Channels without a choice are not listed.
 *
 * @param options channel id -> option key
 */
public record ChannelSettings(Map<String, String> options) {

    public static final Codec<ChannelSettings> CODEC = Codec.unboundedMap(Codec.STRING, Codec.STRING)
            .xmap(ChannelSettings::new, ChannelSettings::options);

    public static final ChannelSettings EMPTY = new ChannelSettings(Map.of());

    public ChannelSettings {
        options = Map.copyOf(options);
    }

    public boolean isEmpty() {
        return options.isEmpty();
    }

    /// @return the chosen option, {@code null} if there is none or if it no longer exists
    public @Nullable String get(StructureChannel channel) {
        String key = options.get(channel.getId());
        return channel.getOption(key) == null ? null : key;
    }

    /// @param option the new choice, {@code null} to let the terminal decide
    public ChannelSettings with(StructureChannel channel, @Nullable String option) {
        Map<String, String> copy = new TreeMap<>(options);
        if (option == null) {
            copy.remove(channel.getId());
        } else {
            copy.put(channel.getId(), option);
        }
        return new ChannelSettings(copy);
    }

    /// @return the block the player has chosen for a position, or {@code null} if no channel has a say there
    public @Nullable BlockInfo choose(BlockState expected, MultiPredicate predicate) {
        if (isEmpty()) return null;
        for (StructureChannel channel : StructureChannel.getAll()) {
            String option = get(channel);
            if (option == null || !channel.appliesTo(expected.getBlock())) continue;
            BlockInfo info = choose(channel, option, expected.getBlock(), predicate);
            return info == null ? null :
                    BlockInfo.fromBlockState(StructureBlueprint.copyFacing(expected, info.getBlockState()));
        }
        return null;
    }

    static @Nullable BlockInfo choose(StructureChannel channel, String option, Block expected,
                                      MultiPredicate predicate) {
        Set<Block> allowed = new LinkedHashSet<>();
        for (BasePredicate base : predicate.expand()) {
            for (BlockInfo candidate : base.getCandidates()) {
                allowed.add(candidate.getBlockState().getBlock());
            }
        }
        Block block = channel.choose(option, expected, allowed);
        return block == null ? null : StructureBlueprint.findCandidate(predicate, block);
    }
}
