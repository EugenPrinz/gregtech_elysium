package com.gregtechceu.gtceu.api.multiblock.blueprint;

import com.gregtechceu.gtceu.api.GTCEuAPI;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import lombok.Getter;
import org.jetbrains.annotations.Nullable;

import java.util.*;

/**
 * A choice the player makes once for all multiblocks, for example which heating coils to build with.
 * The choices are stored in the terminal as {@link ChannelSettings}.
 */
public abstract class StructureChannel {

    private static final Map<String, StructureChannel> CHANNELS = new LinkedHashMap<>();

    public static final BlockStructureChannel COILS = register(new BlockStructureChannel("coils", true,
            () -> sortByTier(GTCEuAPI.HEATING_COILS, type -> type.getTier())));
    public static final HatchTierChannel HATCH_TIER = register(new HatchTierChannel("hatch_tier"));
    public static final BlockStructureChannel BATTERIES = register(new BlockStructureChannel("batteries", false,
            () -> sortByTier(GTCEuAPI.PSS_BATTERIES, type -> type.getTier())));
    public static final BlockStructureChannel FILTERS = register(new BlockStructureChannel("filters", true,
            () -> sortByTier(GTCEuAPI.CLEANROOM_FILTERS, type -> type.getCleanroomType().getTier())));

    /**
     * @param key  identifies the option in saved settings
     * @param name what the player sees
     */
    public record Option(String key, Component name, ItemStack icon) {}

    @Getter
    private final String id;

    protected StructureChannel(String id) {
        this.id = id;
    }

    /// Channels are shown in the terminal in the order of registration.
    public static <T extends StructureChannel> T register(T channel) {
        if (CHANNELS.putIfAbsent(channel.getId(), channel) != null) {
            throw new IllegalArgumentException("Structure channel " + channel.getId() + " already exists");
        }
        return channel;
    }

    public static Collection<StructureChannel> getAll() {
        return Collections.unmodifiableCollection(CHANNELS.values());
    }

    public static @Nullable StructureChannel get(String id) {
        return CHANNELS.get(id);
    }

    public Component getName() {
        return Component.translatable("gtceu.channel." + id);
    }

    /// @return all options from the lowest tier to the highest
    public abstract List<Option> getOptions();

    public @Nullable Option getOption(@Nullable String key) {
        if (key == null) return null;
        for (Option option : getOptions()) {
            if (option.key().equals(key)) return option;
        }
        return null;
    }

    /// @return whether this channel decides which block to place instead of the given one
    public abstract boolean appliesTo(Block block);

    /// @return the option the block stands for, {@code null} if it has nothing to do with this channel
    public abstract @Nullable String getOptionOf(Block block);

    /**
     * @param option   key of the chosen option
     * @param expected the block that would be placed otherwise
     * @param allowed  every block the pattern accepts at the position
     * @return the block to place, {@code null} if the option is of no use here
     */
    public abstract @Nullable Block choose(String option, Block expected, Collection<Block> allowed);

    private static <T> List<Block> sortByTier(Map<T, ? extends java.util.function.Supplier<? extends Block>> blocks,
                                              java.util.function.ToIntFunction<T> tier) {
        List<Block> result = new ArrayList<>();
        blocks.entrySet().stream()
                .sorted(Comparator.comparingInt(entry -> tier.applyAsInt(entry.getKey())))
                .forEach(entry -> result.add(entry.getValue().get()));
        return result;
    }
}
