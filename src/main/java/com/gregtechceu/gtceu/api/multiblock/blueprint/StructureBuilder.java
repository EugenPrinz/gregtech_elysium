package com.gregtechceu.gtceu.api.multiblock.blueprint;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.block.MetaMachineBlock;
import com.gregtechceu.gtceu.api.multiblock.blueprint.StructureBlueprint.Cell;
import com.gregtechceu.gtceu.api.multiblock.blueprint.StructureBlueprint.CellState;
import com.gregtechceu.gtceu.api.multiblock.util.AutobuildHelper;
import com.gregtechceu.gtceu.api.multiblock.util.BlockInfo;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2IntLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2IntMap;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.ToIntFunction;

/**
 * Places the missing blocks of a {@link StructureBlueprint} from bottom to top.
 * Never replaces a block that the player would have to break by hand.
 */
public final class StructureBuilder {

    private StructureBuilder() {}

    /**
     * @param placed  how many blocks were placed
     * @param missing blocks that are still needed for the whole structure and could not be taken from anywhere
     * @param blocked positions where another block or an entity is in the way
     */
    public record Result(int placed, Reference2IntMap<Block> missing, List<BlockPos> blocked) {}

    private record Step(Cell cell, BlockState state, boolean fromNetwork) {}

    /**
     * @param player player who places the blocks. Creative players do not spend items
     * @param tool   the terminal, which may be linked to an AE2 network
     * @param budget the most blocks to place, ignored for creative players
     */
    public static Result build(ServerPlayer player, ItemStack tool, StructureBlueprint blueprint, int budget) {
        ServerLevel level = player.serverLevel();
        var comparison = blueprint.compare(level);

        List<BlockPos> blocked = new ArrayList<>();
        for (Cell cell : comparison.getCells(CellState.WRONG)) {
            // grass and water inside of the structure are not worth bothering the player
            if (!cell.expected().isAir() || !level.getBlockState(cell.pos()).canBeReplaced() ||
                    !AutobuildHelper.placeAsPlayer(player, cell.pos(), Blocks.AIR.defaultBlockState(),
                            ItemStack.EMPTY)) {
                blocked.add(cell.pos());
            }
        }

        List<Cell> toPlace = new ArrayList<>();
        for (Cell cell : comparison.getCells(CellState.MISSING)) {
            if (level.isUnobstructed(cell.expected(), cell.pos(), CollisionContext.empty())) {
                toPlace.add(cell);
            } else {
                blocked.add(cell.pos());
            }
        }

        Reference2IntMap<Block> missing = new Reference2IntLinkedOpenHashMap<>();
        List<Step> steps = player.isCreative() ?
                toPlace.stream().map(cell -> new Step(cell, cell.expected(), false)).toList() :
                planSteps(player, tool, toPlace, budget, missing);

        int placed = 0;
        BlockState lastPlaced = null;
        for (Step step : steps) {
            if (place(player, step)) {
                placed++;
                lastPlaced = step.state();
            } else {
                blocked.add(step.cell().pos());
            }
        }
        if (lastPlaced != null) {
            SoundType sound = lastPlaced.getSoundType();
            level.playSound(null, blueprint.getControllerPos(), sound.getPlaceSound(), SoundSource.BLOCKS,
                    (sound.getVolume() + 1.0F) / 2.0F, sound.getPitch() * 0.8F);
        }
        return new Result(placed, missing, blocked);
    }

    /// Decides what to place and where to take it from. Takes items only from the AE2 network.
    private static List<Step> planSteps(ServerPlayer player, ItemStack tool, List<Cell> cells, int budget,
                                        Reference2IntMap<Block> missing) {
        Object2IntMap<Item> available = countItems(player.getInventory());
        List<Step> steps = new ArrayList<>();
        List<Cell> notFound = new ArrayList<>();
        for (Cell cell : cells) {
            BlockState state = chooseBlock(cell, available);
            if (state == null) {
                notFound.add(cell);
            } else if (steps.size() < budget) {
                available.mergeInt(state.getBlock().asItem(), -1, Integer::sum);
                steps.add(new Step(cell, state, false));
            }
        }

        int left = budget - steps.size();
        if (left > 0 && !notFound.isEmpty() && GTCEu.Mods.isAE2Loaded() &&
                AutobuildHelper.AEWrapper.isLinked(tool)) {
            Map<Item, Integer> request = new Object2IntOpenHashMap<>();
            for (Cell cell : notFound) {
                Item item = cell.expected().getBlock().asItem();
                if (item == Items.AIR) continue;
                if (left-- <= 0) break;
                request.merge(item, 1, Integer::sum);
            }
            Map<Item, Integer> received = AutobuildHelper.AEWrapper.tryGrid(request, player.level(), tool, player);
            for (var iterator = notFound.iterator(); iterator.hasNext();) {
                Cell cell = iterator.next();
                Item item = cell.expected().getBlock().asItem();
                int count = received.getOrDefault(item, 0);
                if (count <= 0) continue;
                received.put(item, count - 1);
                steps.add(new Step(cell, cell.expected(), true));
                iterator.remove();
            }
            steps.sort(Comparator.comparingInt(step -> step.cell().pos().getY()));
        }

        for (Cell cell : notFound) {
            missing.merge(cell.expected().getBlock(), 1, Integer::sum);
        }
        return steps;
    }

    /// @return the expected block, or another one of the same kind for machine parts: any input bus will do.
    private static @Nullable BlockState chooseBlock(Cell cell, Object2IntMap<Item> available) {
        BlockState expected = cell.expected();
        if (available.getInt(expected.getBlock().asItem()) > 0) return expected;
        if (cell.chosen() || !(expected.getBlock() instanceof MetaMachineBlock)) return null;

        for (BlockInfo alternative : cell.getAlternatives()) {
            BlockState state = alternative.getBlockState();
            if (available.getInt(state.getBlock().asItem()) > 0) return StructureBlueprint.copyFacing(expected, state);
        }
        return null;
    }

    private static boolean place(ServerPlayer player, Step step) {
        Item item = step.state().getBlock().asItem();
        BlockPos pos = step.cell().pos();
        ItemStack placedStack = new ItemStack(item);

        if (player.isCreative()) return AutobuildHelper.placeAsPlayer(player, pos, step.state(), placedStack);

        if (step.fromNetwork()) {
            // the item has already been taken out, so it must not get lost
            if (AutobuildHelper.placeAsPlayer(player, pos, step.state(), placedStack)) return true;
            player.getInventory().placeItemBackInInventory(new ItemStack(item));
            return false;
        }

        ItemStack source = findItem(player.getInventory(), item);
        if (source.isEmpty()) return false;
        if (!AutobuildHelper.placeAsPlayer(player, pos, step.state(), placedStack)) return false;
        source.shrink(1);
        return true;
    }

    /// @return how many blocks of a kind the player can spend. Creative players do not build from their inventory
    public static ToIntFunction<Item> getAvailable(Player player) {
        return player.isCreative() ? item -> 0 : countItems(player.getInventory());
    }

    /// Items with NBT are left alone: a configured or filled machine is not a building material.
    private static boolean isMaterial(ItemStack stack) {
        return !stack.isEmpty() && !stack.hasTag();
    }

    private static Object2IntMap<Item> countItems(Inventory inventory) {
        Object2IntMap<Item> result = new Object2IntOpenHashMap<>();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (isMaterial(stack)) result.mergeInt(stack.getItem(), stack.getCount(), Integer::sum);
        }
        return result;
    }

    private static ItemStack findItem(Inventory inventory, Item item) {
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (isMaterial(stack) && stack.is(item)) return stack;
        }
        return ItemStack.EMPTY;
    }
}
