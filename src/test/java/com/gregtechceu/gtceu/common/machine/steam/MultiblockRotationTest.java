package com.gregtechceu.gtceu.common.machine.steam;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.machines.GTMultiMachines;
import com.gregtechceu.gtceu.gametest.util.TestUtils;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** A large boiler stands for all multiblocks here */
@GameTestHolder(GTCEu.MOD_ID)
@PrefixGameTestTemplate(false)
public class MultiblockRotationTest {

    private static final String BATCH = "multiblockRotation", TEMPLATE = "empty_5x5";

    private static void assertFormed(GameTestHelper helper, MultiblockControllerMachine machine, boolean formed,
                                     String message) {
        helper.assertTrue(machine.isFormed() == formed, message);
        helper.assertTrue(machine.getParts().isEmpty() != formed, message + ": wrong parts");
    }

    @GameTest(template = TEMPLATE, batch = BATCH)
    public static void turnedControllerTest(GameTestHelper helper) {
        var boiler = LargeBoilerPressureTest.placeBoiler(helper, false);
        int parts = boiler.getParts().size();
        boiler.setFrontFacing(Direction.SOUTH);
        helper.runAfterDelay(5, () -> {
            assertFormed(helper, boiler, false, "Formed although the controller looks inside");
            boiler.setFrontFacing(Direction.NORTH);
        });
        helper.runAfterDelay(10, () -> {
            assertFormed(helper, boiler, true, "Not formed after the controller was turned back");
            helper.assertTrue(boiler.getParts().size() == parts, "Some parts are missing");
            helper.succeed();
        });
    }

    /** Other mods turn blocks without asking the machine */
    @GameTest(template = TEMPLATE, batch = BATCH)
    public static void turnedBlockStateTest(GameTestHelper helper) {
        var boiler = LargeBoilerPressureTest.placeBoiler(helper, false);
        BlockPos pos = boiler.getBlockPos();
        var state = boiler.getBlockState();
        var property = state.hasProperty(BlockStateProperties.FACING) ? BlockStateProperties.FACING :
                BlockStateProperties.HORIZONTAL_FACING;
        helper.getLevel().setBlockAndUpdate(pos, state.setValue(property, Direction.SOUTH));
        helper.runAfterDelay(5, () -> {
            assertFormed(helper, boiler, false, "Formed although the controller looks inside");
            helper.getLevel().setBlockAndUpdate(pos, boiler.getBlockState().setValue(property, Direction.NORTH));
        });
        helper.runAfterDelay(10, () -> {
            assertFormed(helper, boiler, true, "Not formed after the controller was turned back");
            helper.succeed();
        });
    }

    /** Boilers always stand upright, so this one needs a machine which may lie on its side */
    @GameTest(template = TEMPLATE, batch = BATCH)
    public static void rolledControllerTest(GameTestHelper helper) {
        BlockPos controller = new BlockPos(1, 1, 0);
        for (BlockPos pos : BlockPos.betweenClosed(0, 1, 0, 2, 3, 2)) {
            helper.setBlock(pos, pos.getY() == 2 ? GTBlocks.COIL_CUPRONICKEL.get() :
                    GTBlocks.CASING_INVAR_HEATPROOF.get());
        }
        helper.setBlock(new BlockPos(1, 2, 1), Blocks.AIR);
        helper.setBlock(new BlockPos(1, 3, 1), GTMachines.MUFFLER_HATCH[GTValues.LV].getBlock());
        helper.setBlock(new BlockPos(0, 1, 1), GTMachines.ENERGY_INPUT_HATCH[GTValues.LV].getBlock());
        helper.setBlock(new BlockPos(2, 1, 1), GTMachines.AUTO_MAINTENANCE_HATCH.getBlock());
        helper.setBlock(new BlockPos(0, 1, 2), GTMachines.ITEM_IMPORT_BUS[GTValues.LV].getBlock());
        helper.setBlock(new BlockPos(2, 1, 2), GTMachines.ITEM_EXPORT_BUS[GTValues.LV].getBlock());
        helper.setBlock(controller, GTMultiMachines.MULTI_SMELTER.getBlock());
        var smelter = (MultiblockControllerMachine) helper.getBlockEntity(controller);
        smelter.setFrontFacing(Direction.NORTH);
        TestUtils.formMultiblock(helper, smelter);
        Direction up = smelter.getUpwardsFacing();
        smelter.setUpwardsFacing(Direction.EAST);
        helper.runAfterDelay(5, () -> {
            assertFormed(helper, smelter, false, "Formed although the controller lies on its side");
            smelter.setUpwardsFacing(up);
        });
        helper.runAfterDelay(10, () -> {
            assertFormed(helper, smelter, true, "Not formed after the controller was turned back");
            helper.succeed();
        });
    }

    /** A wrench on the front side changes nothing, the structure must still notice missing blocks afterwards */
    @GameTest(template = TEMPLATE, batch = BATCH)
    public static void sameFacingTest(GameTestHelper helper) {
        var boiler = LargeBoilerPressureTest.placeBoiler(helper, false);
        boiler.setFrontFacing(Direction.NORTH);
        assertFormed(helper, boiler, true, "The structure is lost without a reason");
        BlockPos casing = new BlockPos(2, 3, 2);
        helper.setBlock(casing, Blocks.AIR);
        helper.runAfterDelay(5, () -> {
            assertFormed(helper, boiler, false, "Formed although a block is missing");
            helper.setBlock(casing, GTBlocks.CASING_STEEL_SOLID.get());
        });
        helper.runAfterDelay(10, () -> {
            assertFormed(helper, boiler, true, "Not formed after the block was put back");
            helper.succeed();
        });
    }
}
