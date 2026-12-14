package com.gregtechceu.gtceu.api.multiblock.blueprint;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.block.MetaMachineBlock;
import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;
import com.gregtechceu.gtceu.utils.memoization.GTMemoizer;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.function.Supplier;

/**
 * Voltage tier of energy, item, fluid and muffler hatches. Only replaces a hatch with the same hatch of another tier,
 * so it never turns an input into an output or a 4A hatch into a 16A one.
 */
public class HatchTierChannel extends StructureChannel {

    private static final List<PartAbility> ABILITIES = List.of(
            PartAbility.INPUT_ENERGY, PartAbility.OUTPUT_ENERGY,
            PartAbility.SUBSTATION_INPUT_ENERGY, PartAbility.SUBSTATION_OUTPUT_ENERGY,
            PartAbility.IMPORT_ITEMS, PartAbility.EXPORT_ITEMS,
            PartAbility.IMPORT_FLUIDS, PartAbility.EXPORT_FLUIDS,
            PartAbility.IMPORT_FLUIDS_1X, PartAbility.EXPORT_FLUIDS_1X,
            PartAbility.IMPORT_FLUIDS_4X, PartAbility.EXPORT_FLUIDS_4X,
            PartAbility.IMPORT_FLUIDS_9X, PartAbility.EXPORT_FLUIDS_9X,
            PartAbility.MUFFLER);

    /// every hatch that exists in more than one tier -> its name without the tier
    private final Supplier<Map<Block, String>> families = GTMemoizer.memoize(HatchTierChannel::findFamilies);
    private final Supplier<List<Option>> options = GTMemoizer.memoize(this::createOptions);

    public HatchTierChannel(String id) {
        super(id);
    }

    private static Map<Block, String> findFamilies() {
        Map<Block, String> result = new LinkedHashMap<>();
        for (PartAbility ability : ABILITIES) {
            for (Block block : ability.getAllBlocks()) {
                String family = getFamily(block);
                if (family != null) result.put(block, family);
            }
        }
        return result;
    }

    /// @return {@code input_bus} for {@code gtceu:lv_input_bus}, {@code null} if the name has no tier
    private static @Nullable String getFamily(Block block) {
        if (!(block instanceof MetaMachineBlock)) return null;
        if (getTier(block) < 0) return null;
        var id = BuiltInRegistries.BLOCK.getKey(block);
        String prefix = getKey(getTier(block)) + "_";
        if (!id.getPath().startsWith(prefix)) return null;
        return id.getNamespace() + ":" + id.getPath().substring(prefix.length());
    }

    private static int getTier(Block block) {
        return ((MetaMachineBlock) block).getDefinition().getTier();
    }

    private static String getKey(int tier) {
        return GTValues.VNL[tier];
    }

    private List<Option> createOptions() {
        Map<Integer, Block> icons = new TreeMap<>();
        for (Block block : families.get().keySet()) {
            icons.putIfAbsent(getTier(block), block);
        }
        List<Option> result = new ArrayList<>();
        icons.forEach((tier, block) -> result.add(new Option(getKey(tier), Component.literal(GTValues.VN[tier]),
                new ItemStack(block))));
        return Collections.unmodifiableList(result);
    }

    @Override
    public List<Option> getOptions() {
        return options.get();
    }

    @Override
    public boolean appliesTo(Block block) {
        return families.get().containsKey(block);
    }

    @Override
    public @Nullable String getOptionOf(Block block) {
        return appliesTo(block) ? getKey(getTier(block)) : null;
    }

    /// Takes the closest lower tier if there is no such hatch, and the lowest one if there is nothing below.
    @Override
    public @Nullable Block choose(String option, Block expected, Collection<Block> allowed) {
        String family = families.get().get(expected);
        if (family == null || getOption(option) == null) return null;
        int wanted = 0;
        while (!getKey(wanted).equals(option)) wanted++;

        Block best = null;
        for (Block block : allowed) {
            if (!family.equals(families.get().get(block))) continue;
            if (best == null || isBetter(getTier(block), getTier(best), wanted)) best = block;
        }
        return best;
    }

    private static boolean isBetter(int tier, int best, int wanted) {
        if (tier > wanted) return tier < best;
        return best > wanted || tier > best;
    }
}
