package com.gregtechceu.gtceu.api.multiblock.blueprint;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.block.MetaMachineBlock;
import com.gregtechceu.gtceu.api.block.property.GTBlockStateProperties;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.mui.MultiblockSchemaInfo;
import com.gregtechceu.gtceu.api.multiblock.blueprint.StructureBlueprint.Cell;
import com.gregtechceu.gtceu.api.multiblock.blueprint.StructureBlueprint.CellState;
import com.gregtechceu.gtceu.api.multiblock.util.BlockInfo;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.machines.GTMultiMachines;
import com.gregtechceu.gtceu.gametest.util.TestUtils;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Objects;

@PrefixGameTestTemplate(false)
@GameTestHolder(GTCEu.MOD_ID)
public class StructureBlueprintTest {

    private static final BlockPos CENTER = new BlockPos(5, 5, 5);
    private static final int NO_LIMIT = Integer.MAX_VALUE;

    private static MultiblockControllerMachine placeController(GameTestHelper helper,
                                                               MultiblockMachineDefinition definition,
                                                               Direction front, Direction up) {
        BlockState state = definition.getBlock().defaultBlockState();
        state = state.setValue(((MetaMachineBlock) definition.getBlock()).getRotationState().property, front);
        if (state.hasProperty(GTBlockStateProperties.UPWARDS_FACING)) {
            state = state.setValue(GTBlockStateProperties.UPWARDS_FACING, up);
        }
        helper.setBlock(CENTER, state);
        return (MultiblockControllerMachine) Objects
                .requireNonNull(MetaMachine.getMachine(helper.getLevel(), helper.absolutePos(CENTER)));
    }

    private static MultiblockControllerMachine placeBlastFurnace(GameTestHelper helper) {
        return placeController(helper, GTMultiMachines.ELECTRIC_BLAST_FURNACE, Direction.NORTH, Direction.UP);
    }

    private static StructureBlueprint blueprint(MultiblockControllerMachine controller) {
        return blueprint(controller, StructureBlueprint.defaultSettings(controller));
    }

    private static StructureBlueprint blueprint(MultiblockControllerMachine controller,
                                                MultiblockSchemaInfo settings) {
        return Objects.requireNonNull(StructureBlueprint.of(controller, settings, false, item -> 0));
    }

    private static ServerPlayer creativePlayer(GameTestHelper helper) {
        ServerPlayer player = TestUtils.makeMockSurvivalServerPlayer(helper);
        player.setGameMode(GameType.CREATIVE);
        return player;
    }

    private static StructureBuilder.Result build(ServerPlayer player, MultiblockControllerMachine controller,
                                                 int budget) {
        return StructureBuilder.build(player, ItemStack.EMPTY, blueprint(controller), budget);
    }

    /// Gives exactly the blocks that the blueprint asks for.
    private static int giveMaterials(ServerPlayer player, StructureBlueprint blueprint, GameTestHelper helper) {
        List<Cell> missing = blueprint.compare(helper.getLevel()).getCells(CellState.MISSING);
        missing.forEach(cell -> player.getInventory().add(new ItemStack(cell.expected().getBlock())));
        return missing.size();
    }

    private static int countItems(ServerPlayer player) {
        return player.getInventory().items.stream().mapToInt(ItemStack::getCount).sum();
    }

    private static Cell findCell(StructureBlueprint blueprint, Block block) {
        return blueprint.getCells().stream().filter(cell -> cell.expected().is(block)).findFirst().orElseThrow();
    }

    private static void assertCount(GameTestHelper helper, StructureBlueprint.Comparison comparison, CellState state,
                                    int expected) {
        helper.assertTrue(comparison.count(state) == expected,
                "Expected %d cells to be %s, got %d".formatted(expected, state, comparison.count(state)));
    }

    @GameTest(template = "empty_11x11")
    public static void blueprintOfLoneControllerTest(GameTestHelper helper) {
        var controller = placeBlastFurnace(helper);
        var blueprint = blueprint(controller);
        var comparison = blueprint.compare(helper.getLevel());
        // 3 * 3 * 4, the controller and two air blocks inside are already right
        assertCount(helper, comparison, CellState.CORRECT, 3);
        assertCount(helper, comparison, CellState.MISSING, 33);
        assertCount(helper, comparison, CellState.WRONG, 0);
        helper.assertTrue(comparison.getState(controller.getBlockPos()) == CellState.CORRECT,
                "The controller should be a part of its own blueprint");
        helper.succeed();
    }

    @GameTest(template = "empty_11x11")
    public static void comparisonFindsMissingAndWrongBlocksTest(GameTestHelper helper) {
        var controller = placeBlastFurnace(helper);
        build(creativePlayer(helper), controller, 0);
        TestUtils.formMultiblock(helper, controller);
        helper.assertTrue(blueprint(controller).compare(helper.getLevel()).isComplete(), "Should be complete");

        BlockPos inside = controller.getBlockPos().relative(Direction.SOUTH).above();
        BlockPos coil = controller.getBlockPos().above();
        BlockPos casing = controller.getBlockPos().east();
        helper.getLevel().setBlockAndUpdate(inside, Blocks.STONE.defaultBlockState());
        helper.getLevel().setBlockAndUpdate(coil, Blocks.STONE.defaultBlockState());
        helper.getLevel().setBlockAndUpdate(casing, Blocks.AIR.defaultBlockState());

        var comparison = blueprint(controller).compare(helper.getLevel());
        helper.assertTrue(comparison.getState(inside) == CellState.WRONG, "Nothing should be allowed inside");
        helper.assertTrue(comparison.getState(coil) == CellState.WRONG, "Stone is not a coil");
        helper.assertTrue(comparison.getState(casing) == CellState.MISSING, "The removed casing should be missing");
        assertCount(helper, comparison, CellState.CORRECT, 33);
        helper.succeed();
    }

    @GameTest(template = "empty_11x11")
    public static void rotatedStructuresFormTest(GameTestHelper helper) {
        ServerPlayer player = creativePlayer(helper);
        for (Direction front : Direction.values()) {
            Direction up = front.getAxis() == Direction.Axis.Y ? Direction.EAST : Direction.UP;
            var controller = placeController(helper, GTMultiMachines.ELECTRIC_BLAST_FURNACE, front, up);
            build(player, controller, 0);
            controller.checkAndFormStructure();
            helper.assertTrue(controller.isFormed(), "Should form when facing " + front);
            blueprint(controller).getCells().forEach(cell -> helper.getLevel().setBlockAndUpdate(cell.pos(),
                    Blocks.AIR.defaultBlockState()));
        }
        helper.succeed();
    }

    /// The assembly line is different on the left and on the right, so a mirrored or turned blueprint will not form.
    @GameTest(template = "empty_11x11")
    public static void asymmetricStructureFormsTest(GameTestHelper helper) {
        ServerPlayer player = creativePlayer(helper);
        for (boolean flipped : new boolean[] { false, true }) {
            var controller = placeController(helper, GTMultiMachines.ASSEMBLY_LINE, Direction.NORTH, Direction.UP);
            var blueprint = Objects.requireNonNull(StructureBlueprint.of(controller,
                    StructureBlueprint.defaultSettings(controller), flipped, item -> 0));
            StructureBuilder.build(player, ItemStack.EMPTY, blueprint, 0);
            controller.checkAndFormStructure();
            helper.assertTrue(controller.isFormed(), "Should form with flipped = " + flipped);
            helper.assertTrue(controller.isFlipped() == flipped, "Expected flipped = " + flipped);
            blueprint.getCells().forEach(cell -> helper.getLevel().setBlockAndUpdate(cell.pos(),
                    Blocks.AIR.defaultBlockState()));
        }
        helper.succeed();
    }

    @GameTest(template = "empty_11x11")
    public static void placedHatchIsNotRequestedAgainTest(GameTestHelper helper) {
        var controller = placeBlastFurnace(helper);
        Block hatch = GTMachines.MAINTENANCE_HATCH.getBlock();
        BlockPos suggested = findCell(blueprint(controller), hatch).pos();
        BlockPos other = blueprint(controller).getCells().stream()
                .filter(cell -> cell.expected().is(GTBlocks.CASING_INVAR_HEATPROOF.get()))
                .map(Cell::pos).filter(pos -> !pos.equals(suggested)).findFirst().orElseThrow();
        helper.getLevel().setBlockAndUpdate(other, hatch.defaultBlockState());

        var blueprint = blueprint(controller);
        long requested = blueprint.compare(helper.getLevel()).getCells(CellState.MISSING).stream()
                .filter(cell -> cell.expected().is(hatch)).count();
        helper.assertTrue(requested == 0, "The second maintenance hatch would break the structure");
        build(creativePlayer(helper), controller, 0);
        TestUtils.formMultiblock(helper, controller);
        helper.succeed();
    }

    @GameTest(template = "empty_11x11")
    public static void survivalBuildSpendsExactItemsTest(GameTestHelper helper) {
        var controller = placeBlastFurnace(helper);
        ServerPlayer player = TestUtils.makeMockSurvivalServerPlayer(helper);
        int needed = giveMaterials(player, blueprint(controller), helper);
        player.getInventory().add(new ItemStack(Blocks.DIRT, 5));

        var first = build(player, controller, 8);
        helper.assertTrue(first.placed() == 8, "Expected 8 blocks, got " + first.placed());
        helper.assertTrue(first.missing().isEmpty(), "Nothing should be missing: " + first.missing());
        helper.assertTrue(countItems(player) == needed + 5 - 8, "Every placed block costs one item");
        int bottom = controller.getBlockPos().getY();
        // 9 blocks at the bottom including the controller
        long above = blueprint(controller).getCells().stream()
                .filter(cell -> cell.pos().getY() > bottom)
                .filter(cell -> !helper.getLevel().getBlockState(cell.pos()).isAir()).count();
        helper.assertTrue(above == 0, "The bottom should be built first");

        int clicks = 1;
        while (build(player, controller, 8).placed() > 0) clicks++;
        helper.assertTrue(clicks == 5, "33 blocks by 8 should take 5 clicks, took " + clicks);
        helper.assertTrue(countItems(player) == 5, "Only dirt should be left, got " + countItems(player));
        TestUtils.formMultiblock(helper, controller);
        helper.succeed();
    }

    @GameTest(template = "empty_11x11")
    public static void survivalBuildReportsMissingBlocksTest(GameTestHelper helper) {
        var controller = placeBlastFurnace(helper);
        ServerPlayer player = TestUtils.makeMockSurvivalServerPlayer(helper);
        player.getInventory().add(new ItemStack(GTBlocks.COIL_CUPRONICKEL.get(), 10));

        var result = build(player, controller, NO_LIMIT);
        helper.assertTrue(result.placed() == 10, "All 10 coils should be placed, got " + result.placed());
        helper.assertTrue(result.missing().getInt(GTBlocks.COIL_CUPRONICKEL.get()) == 6, "6 coils should be missing");
        int missing = result.missing().values().intStream().sum();
        helper.assertTrue(missing == 23, "23 blocks should be missing, got " + missing);
        helper.assertTrue(countItems(player) == 0, "No items should be left");
        helper.succeed();
    }

    @GameTest(template = "empty_11x11")
    public static void anyHatchOfTheSameKindIsUsedTest(GameTestHelper helper) {
        var controller = placeBlastFurnace(helper);
        ServerPlayer player = TestUtils.makeMockSurvivalServerPlayer(helper);
        Block wanted = GTMachines.MUFFLER_HATCH[GTValues.HV].getBlock();
        Cell muffler = blueprint(controller).getCells().stream()
                .filter(cell -> cell.getAlternatives().stream().anyMatch(info -> info.getBlockState().is(wanted)))
                .findFirst().orElseThrow();
        helper.assertTrue(!muffler.expected().is(wanted), "The test needs a hatch other than the suggested one");
        player.getInventory().add(new ItemStack(wanted));

        var result = build(player, controller, NO_LIMIT);
        helper.assertTrue(result.placed() == 1, "The hatch should be placed");
        helper.assertTrue(helper.getLevel().getBlockState(muffler.pos()).is(wanted), "Wrong position");
        helper.assertTrue(countItems(player) == 0, "The hatch should be spent");
        helper.succeed();
    }

    @GameTest(template = "empty_11x11")
    public static void buildDoesNotBreakAnythingTest(GameTestHelper helper) {
        var controller = placeBlastFurnace(helper);
        BlockPos coil = controller.getBlockPos().above();
        BlockPos grass = controller.getBlockPos().relative(Direction.SOUTH).above();
        helper.getLevel().setBlockAndUpdate(coil, Blocks.DIAMOND_BLOCK.defaultBlockState());
        helper.getLevel().setBlock(grass, Blocks.GRASS.defaultBlockState(), Block.UPDATE_CLIENTS);

        var result = build(creativePlayer(helper), controller, 0);
        helper.assertTrue(helper.getLevel().getBlockState(coil).is(Blocks.DIAMOND_BLOCK),
                "The diamond block should stay");
        helper.assertTrue(helper.getLevel().getBlockState(grass).isAir(), "Grass should be cleared");
        helper.assertTrue(result.blocked().equals(List.of(coil)), "Expected only the diamond block to be reported");
        helper.assertTrue(result.placed() == 32, "Everything else should be placed, got " + result.placed());
        helper.succeed();
    }

    @GameTest(template = "empty_11x11")
    public static void entityInTheWayCostsNothingTest(GameTestHelper helper) {
        var controller = placeBlastFurnace(helper);
        ServerPlayer player = TestUtils.makeMockSurvivalServerPlayer(helper);
        int needed = giveMaterials(player, blueprint(controller), helper);
        var stand = helper.spawn(EntityType.ARMOR_STAND, CENTER.east());
        stand.setNoGravity(true);

        var result = build(player, controller, NO_LIMIT);
        helper.assertTrue(!result.blocked().isEmpty(), "The armor stand should be in the way");
        helper.assertTrue(result.placed() + result.blocked().size() == needed, "Other blocks should be placed");
        helper.assertTrue(countItems(player) == result.blocked().size(), "Blocks that were not placed are kept");
        helper.succeed();
    }

    @GameTest(template = "empty_11x11")
    public static void chosenCoilIsNotReplacedTest(GameTestHelper helper) {
        var controller = placeBlastFurnace(helper);
        var settings = new MultiblockSchemaInfo(GTMultiMachines.ELECTRIC_BLAST_FURNACE);
        settings.getBlockPreferences().put('C',
                BlockInfo.fromBlock(GTBlocks.COIL_KANTHAL.get()));
        var blueprint = blueprint(controller, settings);
        long kanthal = blueprint.getCells().stream().filter(cell -> cell.expected().is(GTBlocks.COIL_KANTHAL.get()))
                .count();
        helper.assertTrue(kanthal == 16, "Expected 16 chosen coils, got " + kanthal);
        helper.assertTrue(findCell(blueprint, GTBlocks.COIL_KANTHAL.get()).chosen(), "The coil should be chosen");
        helper.succeed();
    }
}
