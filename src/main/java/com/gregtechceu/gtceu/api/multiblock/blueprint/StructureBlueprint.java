package com.gregtechceu.gtceu.api.multiblock.blueprint;

import com.gregtechceu.gtceu.api.block.MetaMachineBlock;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.mui.MultiblockSchemaInfo;
import com.gregtechceu.gtceu.api.multiblock.MultiPredicate;
import com.gregtechceu.gtceu.api.multiblock.PredicateContext;
import com.gregtechceu.gtceu.api.multiblock.pattern.BlockPattern;
import com.gregtechceu.gtceu.api.multiblock.pattern.ExpandablePattern;
import com.gregtechceu.gtceu.api.multiblock.pattern.IBlockPattern;
import com.gregtechceu.gtceu.api.multiblock.predicates.BasePredicate;
import com.gregtechceu.gtceu.api.multiblock.util.AbstractStructureHelper;
import com.gregtechceu.gtceu.api.multiblock.util.BlockInfo;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import it.unimi.dsi.fastutil.ints.Int2IntArrayMap;
import it.unimi.dsi.fastutil.ints.Int2IntMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntIntPair;
import it.unimi.dsi.fastutil.ints.IntList;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2IntLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import lombok.Getter;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.function.ToIntFunction;

import static com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine.DEFAULT_STRUCTURE;

/**
 * Every position of one multiblock in the world, with the block that should be placed there.
 * <p>
 * Blocks that already fit the pattern are kept and count towards its limits, so a hatch the player has placed in
 * another spot is not asked for a second time.
 * <p>
 * A blueprint is a snapshot: create a new one after the structure around the controller has changed.
 */
public final class StructureBlueprint {

    public enum CellState {
        /** The block fits the pattern. */
        CORRECT,
        /** The position is free, and the expected block can be placed. */
        MISSING,
        /** Another block is in the way. */
        WRONG,
        /** The chunk is not loaded, nothing is known about the position. */
        UNLOADED
    }

    /**
     * @param pos       position in the world
     * @param expected  the block to place, air if the position has to stay empty
     * @param predicate what the pattern accepts at this position
     * @param chosen    whether the player has picked exactly this block in the terminal
     * @param strict    whether only the expected block will do, even if the pattern accepts others.
     *                  This is how blocks of another tier are found in a structure that has to be made of one
     */
    public record Cell(BlockPos pos, BlockState expected, MultiPredicate predicate, boolean chosen, boolean strict) {

        /// @return the blocks that can be placed here with the same purpose, for example a hatch of any tier
        public List<BlockInfo> getAlternatives() {
            for (BasePredicate base : predicate.expand()) {
                List<BlockInfo> candidates = base.getCandidates();
                for (BlockInfo candidate : candidates) {
                    if (candidate.getBlockState().is(expected.getBlock())) return candidates;
                }
            }
            return List.of();
        }
    }

    @Getter
    private final BlockPos controllerPos;
    /// position of the pattern's local (0, 0, 0) in the world
    @Getter
    private final BlockPos origin;
    /// sorted from bottom to top
    @Getter
    private final List<Cell> cells;

    private StructureBlueprint(BlockPos controllerPos, BlockPos origin, List<Cell> cells) {
        this.controllerPos = controllerPos;
        this.origin = origin;
        this.cells = Collections.unmodifiableList(cells);
    }

    /**
     * @param controller the controller in the world
     * @param settings   size, blocks and channels from the terminal, see also {@link #defaultSettings}
     * @param flipped    whether the structure is mirrored
     * @param available  how many items of a kind the player has, to choose blocks they can actually build with
     * @return the blueprint, or {@code null} if the pattern is of an unknown type
     */
    public static @Nullable StructureBlueprint of(MultiblockControllerMachine controller, MultiblockSchemaInfo settings,
                                                  boolean flipped, ToIntFunction<Item> available) {
        IBlockPattern pattern = controller.getStructurePatterns().get(DEFAULT_STRUCTURE);
        AbstractStructureHelper helper = createHelper(pattern, settings);
        if (helper == null) return null;

        Direction front = controller.getFrontFacing();
        Direction up = controller.getUpwardsFacing();
        Level level = Objects.requireNonNull(controller.getLevel());

        Map<BlockPos, BlockInfo> blocks = new HashMap<>();
        helper.populate(settings, blocks, pattern, null, front, up, flipped);

        // predicates may remember what they have matched, so never touch the ones shared by all machines
        Map<MultiPredicate, MultiPredicate> copies = new IdentityHashMap<>();
        Map<BlockPos, MultiPredicate> predicates = new HashMap<>();
        BlockPos localController = BlockPos.ZERO;
        for (BlockPos key : blocks.keySet()) {
            MultiPredicate shared = helper.getPopulatedPredicate(pattern, key, front, up, flipped);
            if (shared.isController()) localController = key.immutable();
            predicates.put(key, copies.computeIfAbsent(shared, MultiPredicate::deepCopy));
        }
        BlockPos controllerPos = controller.getBlockPos().immutable();
        BlockPos origin = controllerPos.subtract(localController);

        var chosen = getChosenBlocks(settings, predicates);
        var fixed = new Object2ObjectOpenHashMap<>(chosen);
        fixed.putAll(getPlacedBlocks(level, origin, predicates));
        if (!fixed.isEmpty()) {
            Map<BlockPos, BlockInfo> adjusted = new HashMap<>();
            helper.populate(settings, adjusted, pattern, fixed, front, up, flipped);
            // positions can be left out if the placed blocks use up all limits, keep the first guess for those
            blocks.putAll(adjusted);
        }

        Collection<BlockInfo> preferred = settings.getBlockPreferences().values();
        List<Cell> cells = new ArrayList<>(blocks.size());
        for (var entry : blocks.entrySet()) {
            BlockPos local = entry.getKey();
            MultiPredicate predicate = predicates.get(local);
            if (predicate == null) continue;
            BlockState expected = entry.getValue().getBlockState();
            boolean isChosen = chosen.containsKey(local) ||
                    preferred.stream().anyMatch(info -> info.getBlockState().is(expected.getBlock()));
            cells.add(new Cell(origin.offset(local), expected, predicate, isChosen, false));
        }
        applyChannels(level, cells, settings, chosen.keySet().stream().map(origin::offset).toList(), available);
        cells.sort(Comparator.comparing(Cell::pos, Comparator.<BlockPos>comparingInt(BlockPos::getY)
                .thenComparingInt(BlockPos::getZ)
                .thenComparingInt(BlockPos::getX)));
        return new StructureBlueprint(controllerPos, origin, cells);
    }

    /// @return settings for the smallest structure
    public static MultiblockSchemaInfo defaultSettings(MultiblockControllerMachine controller) {
        MultiblockSchemaInfo settings = new MultiblockSchemaInfo(controller.getDefinition());
        settings.setIgnorePreviewCount(true);
        return settings;
    }

    /// Replaces blocks according to the channels.
    private static void applyChannels(Level level, List<Cell> cells, MultiblockSchemaInfo settings,
                                      Collection<BlockPos> chosenPositions, ToIntFunction<Item> available) {
        ChannelSettings channels = settings.getChannels();
        Set<BlockPos> untouchable = new HashSet<>(chosenPositions);
        for (StructureChannel channel : StructureChannel.getAll()) {
            List<Integer> indexes = new ArrayList<>();
            for (int i = 0; i < cells.size(); i++) {
                Cell cell = cells.get(i);
                if (!untouchable.contains(cell.pos()) && channel.appliesTo(cell.expected().getBlock())) indexes.add(i);
            }
            if (indexes.isEmpty()) continue;
            List<Cell> group = indexes.stream().map(cells::get).toList();

            boolean uniform = channel instanceof BlockStructureChannel blocks && blocks.isUniform();
            // the choice for this multiblock comes first, then the one for all multiblocks
            String option = null;
            if (uniform) {
                option = group.stream().filter(Cell::chosen).findFirst()
                        .map(cell -> channel.getOptionOf(cell.expected().getBlock())).orElse(null);
            }
            if (option == null) option = channels.get(channel);
            boolean isChosen = option != null;
            boolean strict = uniform;
            if (option == null && channel instanceof BlockStructureChannel blockChannel) {
                if (uniform) option = findPlacedOption(level, blockChannel, group);
                if (option == null) {
                    option = findAvailableOption(level, blockChannel, group, available);
                    // nothing is built yet, so any other blocks would do just as well
                    strict = false;
                }
            }
            if (option == null) continue;

            for (int index : indexes) {
                Cell cell = cells.get(index);
                if (cell.chosen() && !uniform) continue;
                BlockInfo info = ChannelSettings.choose(channel, option, cell.expected().getBlock(), cell.predicate());
                if (info == null) continue;
                BlockState state = copyFacing(cell.expected(), info.getBlockState());
                cells.set(index, new Cell(cell.pos(), state, cell.predicate(), isChosen, strict));
            }
        }
    }

    /// @return the option most of the placed blocks belong to
    private static @Nullable String findPlacedOption(Level level, BlockStructureChannel channel, List<Cell> group) {
        Object2IntMap<String> counts = new Object2IntLinkedOpenHashMap<>();
        for (Cell cell : group) {
            if (!level.isLoaded(cell.pos())) continue;
            String option = channel.getOptionOf(level.getBlockState(cell.pos()).getBlock());
            if (option != null) counts.mergeInt(option, 1, Integer::sum);
        }
        String best = null;
        for (String option : counts.keySet()) {
            if (best == null || counts.getInt(option) > counts.getInt(best)) best = option;
        }
        return best;
    }

    /// @return the highest option the player has enough blocks of to fill the whole structure
    private static @Nullable String findAvailableOption(Level level, BlockStructureChannel channel, List<Cell> group,
                                                        ToIntFunction<Item> available) {
        long needed = group.stream()
                .filter(cell -> level.isLoaded(cell.pos()))
                .filter(cell -> !channel.appliesTo(level.getBlockState(cell.pos()).getBlock())).count();
        if (needed == 0) return null;
        List<Block> blocks = channel.getBlocks();
        for (int i = blocks.size() - 1; i >= 0; i--) {
            if (available.applyAsInt(blocks.get(i).asItem()) >= needed) return channel.getOptionOf(blocks.get(i));
        }
        return null;
    }

    /// Machines keep the direction they were facing, if they can.
    static BlockState copyFacing(BlockState from, BlockState to) {
        if (!(from.getBlock() instanceof MetaMachineBlock fromBlock) ||
                !(to.getBlock() instanceof MetaMachineBlock toBlock)) {
            return to;
        }
        var fromProperty = fromBlock.getRotationState().property;
        var toProperty = toBlock.getRotationState().property;
        if (!from.hasProperty(fromProperty) || !to.hasProperty(toProperty)) return to;
        var facing = from.getValue(fromProperty);
        return toBlock.getRotationState().test(facing) ? to.setValue(toProperty, facing) : to;
    }

    private static @Nullable AbstractStructureHelper createHelper(@Nullable IBlockPattern pattern,
                                                                  MultiblockSchemaInfo settings) {
        if (pattern instanceof BlockPattern blockPattern) {
            Int2IntMap slices = new Int2IntArrayMap();
            for (int i = 0; i < blockPattern.getSlices().length; i++) {
                var slice = blockPattern.getSlices()[i];
                int repeats = settings.getUserSliceRepeats().getOrDefault(i, slice.getMinRepeats());
                slices.put(i, Mth.clamp(repeats, slice.getMinRepeats(), slice.getMaxRepeats()));
            }
            return AbstractStructureHelper.blockPattern(slices);
        } else if (pattern instanceof ExpandablePattern expandablePattern) {
            IntList dimensions = new IntArrayList();
            var constraints = expandablePattern.getBoundsConstraints();
            if (constraints != null) {
                IntList userDimensions = settings.getUserDimensions();
                List<IntIntPair> bounds = constraints.apply();
                for (int i = 0; i < bounds.size(); i++) {
                    int min = bounds.get(i).leftInt();
                    int size = i < userDimensions.size() ? userDimensions.getInt(i) : min;
                    dimensions.add(Mth.clamp(size, min, bounds.get(i).rightInt()));
                }
            }
            return AbstractStructureHelper.expandable(dimensions);
        }
        return null;
    }

    /// @return blocks picked for single positions in the terminal, without those that no longer fit the pattern
    private static Object2ObjectMap<BlockPos, BlockInfo> getChosenBlocks(MultiblockSchemaInfo settings,
                                                                         Map<BlockPos, MultiPredicate> predicates) {
        Object2ObjectMap<BlockPos, BlockInfo> result = new Object2ObjectOpenHashMap<>();
        for (var entry : settings.getUserGlobalBlockPreferences().entrySet()) {
            MultiPredicate predicate = predicates.get(entry.getKey());
            if (predicate == null) continue;
            if (findCandidate(predicate, entry.getValue().getBlockState().getBlock()) != null) {
                result.put(entry.getKey(), entry.getValue());
            }
        }
        return result;
    }

    /// @return blocks in the world that already fit the pattern
    private static Map<BlockPos, BlockInfo> getPlacedBlocks(Level level, BlockPos origin,
                                                            Map<BlockPos, MultiPredicate> predicates) {
        Map<BlockPos, BlockInfo> result = new HashMap<>();
        PredicateContext context = new PredicateContext(null);
        context.updateLevel(level);
        resetLogic(predicates.values());
        for (var entry : predicates.entrySet()) {
            MultiPredicate predicate = entry.getValue();
            BlockPos pos = origin.offset(entry.getKey());
            if (predicate.isAir() || predicate.isController() || !level.isLoaded(pos)) continue;
            BlockState state = level.getBlockState(pos);
            if (state.isAir()) continue;
            context.updatePos(pos);
            if (!predicate.getPredicateAtPos(context).hasMatched()) continue;
            BlockInfo candidate = findCandidate(predicate, state.getBlock());
            if (candidate != null) result.put(entry.getKey(), candidate);
        }
        return result;
    }

    static @Nullable BlockInfo findCandidate(MultiPredicate predicate, Block block) {
        for (BasePredicate base : predicate.expand()) {
            for (BlockInfo candidate : base.getCandidates()) {
                if (candidate.getBlockState().is(block)) return candidate;
            }
        }
        return null;
    }

    private static void resetLogic(Collection<MultiPredicate> predicates) {
        Set<MultiPredicate> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        for (MultiPredicate predicate : predicates) {
            if (visited.add(predicate)) predicate.resetLogic();
        }
    }

    /// Compares every position with the world.
    public Comparison compare(Level level) {
        Set<MultiPredicate> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Cell cell : cells) {
            if (visited.add(cell.predicate())) cell.predicate().resetLogic();
        }
        PredicateContext context = new PredicateContext(null);
        context.updateLevel(level);

        Long2ObjectMap<CellState> states = new Long2ObjectOpenHashMap<>(cells.size());
        for (Cell cell : cells) {
            states.put(cell.pos().asLong(), compareCell(level, context, cell));
        }
        return new Comparison(cells, states);
    }

    private static CellState compareCell(Level level, PredicateContext context, Cell cell) {
        if (!level.isLoaded(cell.pos())) return CellState.UNLOADED;
        if (cell.strict()) {
            if (level.getBlockState(cell.pos()).is(cell.expected().getBlock())) return CellState.CORRECT;
        } else {
            context.updatePos(cell.pos());
            if (cell.predicate().getPredicateAtPos(context).hasMatched()) return CellState.CORRECT;
        }
        // there is nothing to place in a position that has to stay empty, so whatever is there has to go
        if (cell.expected().isAir()) return CellState.WRONG;
        return level.getBlockState(cell.pos()).canBeReplaced() ? CellState.MISSING : CellState.WRONG;
    }

    /// The result of {@link StructureBlueprint#compare(Level)}.
    public static final class Comparison {

        private final List<Cell> cells;
        private final Long2ObjectMap<CellState> states;
        private final int[] counts = new int[CellState.values().length];

        private Comparison(List<Cell> cells, Long2ObjectMap<CellState> states) {
            this.cells = cells;
            this.states = states;
            for (CellState state : states.values()) {
                counts[state.ordinal()]++;
            }
        }

        /// @return the state of a position, or {@code null} if it is not a part of the structure
        public @Nullable CellState getState(BlockPos pos) {
            return states.get(pos.asLong());
        }

        public int count(CellState state) {
            return counts[state.ordinal()];
        }

        /// @return all positions in the given state, sorted from bottom to top
        public List<Cell> getCells(CellState state) {
            return cells.stream().filter(cell -> getState(cell.pos()) == state).toList();
        }

        public boolean isComplete() {
            return count(CellState.CORRECT) == states.size();
        }
    }
}
