package com.gregtechceu.gtceu.api.multiblock.blueprint;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.mui.MultiblockSchemaInfo;
import com.gregtechceu.gtceu.api.multiblock.Predicates;
import com.gregtechceu.gtceu.api.multiblock.blueprint.StructureBlueprint.CellState;
import com.gregtechceu.gtceu.api.multiblock.pattern.IBlockPattern;
import com.gregtechceu.gtceu.api.multiblock.pattern.MultiblockPatternBuilder;
import com.gregtechceu.gtceu.api.multiblock.pattern.PatternState;
import com.gregtechceu.gtceu.api.multiblock.util.BlockInfo;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.machines.GTMultiMachines;
import com.gregtechceu.gtceu.common.item.behavior.TerminalBehavior;
import com.gregtechceu.gtceu.gametest.util.TestUtils;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.ToIntFunction;

@PrefixGameTestTemplate(false)
@GameTestHolder(GTCEu.MOD_ID)
public class StructureChannelTest {

    private static final BlockPos CENTER = new BlockPos(5, 5, 5);

    private static MultiblockControllerMachine placeBlastFurnace(GameTestHelper helper) {
        helper.setBlock(CENTER, GTMultiMachines.ELECTRIC_BLAST_FURNACE.getBlock());
        return (MultiblockControllerMachine) Objects
                .requireNonNull(MetaMachine.getMachine(helper.getLevel(), helper.absolutePos(CENTER)));
    }

    private static StructureBlueprint blueprint(MultiblockControllerMachine controller, MultiblockSchemaInfo settings,
                                                ToIntFunction<Item> available) {
        return Objects.requireNonNull(StructureBlueprint.of(controller, settings, false, available));
    }

    private static MultiblockSchemaInfo settings(MultiblockControllerMachine controller, ChannelSettings channels) {
        var settings = StructureBlueprint.defaultSettings(controller);
        settings.setChannels(channels);
        return settings;
    }

    private static ChannelSettings coils(Block coil) {
        return ChannelSettings.EMPTY.with(StructureChannel.COILS, StructureChannel.COILS.getOptionOf(coil));
    }

    private static long count(StructureBlueprint blueprint, Block block) {
        return blueprint.getCells().stream().filter(cell -> cell.expected().is(block)).count();
    }

    private static void assertCoils(GameTestHelper helper, StructureBlueprint blueprint, Block coil) {
        helper.assertTrue(count(blueprint, coil) == 16,
                "Expected 16 of " + coil + ", got " + count(blueprint, coil));
    }

    private static ToIntFunction<Item> inventory(Map<Block, Integer> blocks) {
        return item -> blocks.entrySet().stream().filter(entry -> entry.getKey().asItem() == item)
                .mapToInt(Map.Entry::getValue).sum();
    }

    @GameTest(template = "empty_11x11")
    public static void channelChoosesCoilsTest(GameTestHelper helper) {
        var controller = placeBlastFurnace(helper);
        var settings = settings(controller, coils(GTBlocks.COIL_KANTHAL.get()));
        var blueprint = blueprint(controller, settings, item -> 0);
        assertCoils(helper, blueprint, GTBlocks.COIL_KANTHAL.get());

        // the choice for this multiblock is more important than the one for all multiblocks
        settings.getBlockPreferences().put('C', BlockInfo.fromBlock(GTBlocks.COIL_NICHROME.get()));
        assertCoils(helper, blueprint(controller, settings, item -> 0), GTBlocks.COIL_NICHROME.get());
        helper.succeed();
    }

    @GameTest(template = "empty_11x11")
    public static void highestCompleteSetOfCoilsIsUsedTest(GameTestHelper helper) {
        var controller = placeBlastFurnace(helper);
        var settings = settings(controller, ChannelSettings.EMPTY);
        Block cupronickel = GTBlocks.COIL_CUPRONICKEL.get();
        Block kanthal = GTBlocks.COIL_KANTHAL.get();
        Block nichrome = GTBlocks.COIL_NICHROME.get();

        assertCoils(helper, blueprint(controller, settings, inventory(Map.of(kanthal, 16, nichrome, 64))), nichrome);
        assertCoils(helper, blueprint(controller, settings, inventory(Map.of(kanthal, 16, nichrome, 15))), kanthal);
        assertCoils(helper, blueprint(controller, settings, inventory(Map.of(kanthal, 8, nichrome, 8))), cupronickel);
        helper.succeed();
    }

    @GameTest(template = "empty_11x11")
    public static void placedCoilsDecideTest(GameTestHelper helper) {
        var controller = placeBlastFurnace(helper);
        Block kanthal = GTBlocks.COIL_KANTHAL.get();
        Block cupronickel = GTBlocks.COIL_CUPRONICKEL.get();
        BlockPos above = controller.getBlockPos().above();
        for (BlockPos pos : List.of(above.east(), above.west())) {
            helper.getLevel().setBlockAndUpdate(pos, kanthal.defaultBlockState());
        }
        helper.getLevel().setBlockAndUpdate(above, cupronickel.defaultBlockState());

        // even a complete set of better coils must not be mixed with those already placed
        var blueprint = blueprint(controller, settings(controller, ChannelSettings.EMPTY),
                inventory(Map.of(GTBlocks.COIL_NICHROME.get(), 64)));
        assertCoils(helper, blueprint, kanthal);
        var comparison = blueprint.compare(helper.getLevel());
        helper.assertTrue(comparison.getState(above.east()) == CellState.CORRECT, "Kanthal fits");
        helper.assertTrue(comparison.getState(above) == CellState.WRONG, "The odd coil should be reported");

        // the player's choice is more important
        comparison = blueprint(controller, settings(controller, coils(cupronickel)), item -> 0)
                .compare(helper.getLevel());
        helper.assertTrue(comparison.getState(above) == CellState.CORRECT, "Cupronickel was chosen");
        helper.assertTrue(comparison.getState(above.east()) == CellState.WRONG, "Kanthal was not chosen");
        helper.succeed();
    }

    @GameTest(template = "empty_11x11")
    public static void hatchTierChannelTest(GameTestHelper helper) {
        var controller = placeBlastFurnace(helper);
        var channels = ChannelSettings.EMPTY.with(StructureChannel.HATCH_TIER, "hv");
        var blueprint = blueprint(controller, settings(controller, channels), item -> 0);
        for (var hatch : List.of(GTMachines.ENERGY_INPUT_HATCH, GTMachines.MUFFLER_HATCH)) {
            helper.assertTrue(count(blueprint, hatch[GTValues.HV].getBlock()) == 1, "Expected an HV hatch");
        }
        helper.assertTrue(count(blueprint, GTMachines.MAINTENANCE_HATCH.getBlock()) == 1,
                "The maintenance hatch has no tiers and should stay");

        // the player wants HV, so other hatches are not used instead
        ServerPlayer player = TestUtils.makeMockSurvivalServerPlayer(helper);
        player.getInventory().add(new ItemStack(GTMachines.ENERGY_INPUT_HATCH[GTValues.LV].getBlock()));
        var result = StructureBuilder.build(player, ItemStack.EMPTY, blueprint, 64);
        helper.assertTrue(result.placed() == 0, "The LV hatch should not be placed");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void closestHatchTierTest(GameTestHelper helper) {
        Block ulv = GTMachines.ENERGY_INPUT_HATCH[GTValues.ULV].getBlock();
        Block mv = GTMachines.ENERGY_INPUT_HATCH[GTValues.MV].getBlock();
        Block ev = GTMachines.ENERGY_INPUT_HATCH[GTValues.EV].getBlock();
        Block other = GTMachines.ITEM_IMPORT_BUS[GTValues.HV].getBlock();
        var channel = StructureChannel.HATCH_TIER;
        helper.assertTrue(channel.choose("hv", ulv, List.of(ulv, mv, ev, other)) == mv, "Expected the lower tier");
        helper.assertTrue(channel.choose("ev", ulv, List.of(ulv, mv, ev, other)) == ev, "Expected the exact tier");
        helper.assertTrue(channel.choose("lv", ev, List.of(ev, mv)) == mv, "Expected the lowest tier there is");
        helper.assertTrue(channel.choose("hv", ulv, List.of(other)) == null, "A bus is not an energy hatch");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void terminalKeepsChannelsTest(GameTestHelper helper) {
        ItemStack terminal = GTItems.TERMINAL.asStack();
        var channels = coils(GTBlocks.COIL_KANTHAL.get()).with(StructureChannel.HATCH_TIER, "mv");
        TerminalBehavior.saveChannels(terminal, channels);
        helper.assertTrue(TerminalBehavior.loadChannels(ItemStack.of(terminal.save(new CompoundTag())))
                .equals(channels), "The channels should survive saving");
        helper.assertTrue(new ChannelSettings(Map.of("coils", "removed:coil")).get(StructureChannel.COILS) == null,
                "Options that no longer exist should be ignored");

        TerminalBehavior.saveChannels(terminal, ChannelSettings.EMPTY);
        helper.assertTrue(!terminal.hasTag(), "Nothing should be left after a reset");
        helper.succeed();
    }

    @GameTest(template = "empty_11x11")
    public static void tieredPredicateNeedsOneTierTest(GameTestHelper helper) {
        var glass = new BlockStructureChannel("test_glass", true,
                () -> List.of(Blocks.WHITE_STAINED_GLASS, Blocks.RED_STAINED_GLASS));
        IBlockPattern pattern = MultiblockPatternBuilder.start()
                .slice("GSG")
                .where('S', Predicates.controller(Predicates.blocks(Blocks.STONE)))
                .where('G', Predicates.tiered(glass))
                .build();
        BlockPos center = helper.absolutePos(CENTER);
        var level = helper.getLevel();
        level.setBlockAndUpdate(center, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(center.east(), Blocks.RED_STAINED_GLASS.defaultBlockState());
        level.setBlockAndUpdate(center.west(), Blocks.RED_STAINED_GLASS.defaultBlockState());

        PatternState state = new PatternState();
        helper.assertTrue(pattern.checkPatternAt(level, state, center, Direction.NORTH, Direction.UP, false),
                "One tier should form");
        helper.assertTrue(glass.findTier(state) == 1, "Expected the second tier, got " + glass.findTier(state));

        level.setBlockAndUpdate(center.west(), Blocks.WHITE_STAINED_GLASS.defaultBlockState());
        helper.assertTrue(!pattern.checkPatternAt(level, state, center, Direction.NORTH, Direction.UP, false),
                "Mixed tiers should not form");
        helper.succeed();
    }
}
