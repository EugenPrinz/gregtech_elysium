package com.gregtechceu.gtceu.common.machine.steam;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.fluids.SteamGrade;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.steam.BoilerStatus;
import com.gregtechceu.gtceu.common.blockentity.FluidPipeBlockEntity;
import com.gregtechceu.gtceu.common.cover.detector.PressureGaugeCover;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTCovers;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.machines.GTMultiMachines;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.steam.LargeBoilerMachine;
import com.gregtechceu.gtceu.gametest.util.TestUtils;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(GTCEu.MOD_ID)
@PrefixGameTestTemplate(false)
public class LargeBoilerPressureTest {

    private static final String BATCH = "largeBoilerPressure";
    private static final int BURST_TICKS = LargeBoilerMachine.BURST_SECONDS * 20;

    static final BlockPos CONTROLLER = new BlockPos(1, 2, 0);
    private static final BlockPos WATER_HATCH = new BlockPos(0, 1, 1);
    private static final BlockPos STEAM_HATCH = new BlockPos(1, 4, 1);
    private static final BlockPos VALVE = new BlockPos(1, 3, 2);

    private static void setField(LargeBoilerMachine boiler, String name, Object value) {
        try {
            var field = LargeBoilerMachine.class.getDeclaredField(name);
            field.setAccessible(true);
            field.set(boiler, value);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Heating up takes minutes and needs fuel, so the temperature is set directly */
    private static void setTemperature(LargeBoilerMachine boiler, int temperature) {
        setField(boiler, "currentTemperature", temperature);
    }

    static LargeBoilerMachine placeBoiler(GameTestHelper helper, boolean valve) {
        for (BlockPos pos : BlockPos.betweenClosed(0, 1, 0, 2, 4, 2)) {
            helper.setBlock(pos, pos.getY() == 1 ? GTBlocks.FIREBOX_STEEL.get() : GTBlocks.CASING_STEEL_SOLID.get());
        }
        helper.setBlock(new BlockPos(1, 2, 1), GTBlocks.CASING_STEEL_PIPE.get());
        helper.setBlock(new BlockPos(1, 3, 1), GTBlocks.CASING_STEEL_PIPE.get());
        helper.setBlock(WATER_HATCH, GTMachines.FLUID_IMPORT_HATCH[GTValues.LV].getBlock());
        helper.setBlock(new BlockPos(2, 1, 1), GTMachines.AUTO_MAINTENANCE_HATCH.getBlock());
        helper.setBlock(new BlockPos(1, 1, 2), GTMachines.MUFFLER_HATCH[GTValues.LV].getBlock());
        helper.setBlock(STEAM_HATCH, GTMachines.FLUID_EXPORT_HATCH[GTValues.LV].getBlock());
        if (valve) helper.setBlock(VALVE, GTMachines.SAFETY_VALVE.getBlock());
        helper.setBlock(CONTROLLER, GTMultiMachines.LARGE_BOILER_STEEL.getBlock());
        var boiler = (LargeBoilerMachine) helper.getBlockEntity(CONTROLLER);
        boiler.setFrontFacing(Direction.NORTH);
        TestUtils.formMultiblock(helper, boiler);
        return boiler;
    }

    private static void setHatch(GameTestHelper helper, BlockPos pos, FluidStack stack) {
        ((FluidHatchPartMachine) helper.getBlockEntity(pos)).tank.getStorages()[0].setFluid(stack);
    }

    /** Runs the boiler at full power for the whole test */
    private static void keepRunning(GameTestHelper helper, LargeBoilerMachine boiler, boolean water) {
        setTemperature(boiler, boiler.getMaxTemperature());
        boiler.formStructure("main"); // starts the heat logic
        helper.onEachTick(() -> {
            if (isGone(helper)) return;
            setTemperature(boiler, boiler.getMaxTemperature());
            if (water) setHatch(helper, WATER_HATCH, new FluidStack(Fluids.WATER, 16000));
        });
    }

    private static void blockOutput(GameTestHelper helper) {
        setHatch(helper, STEAM_HATCH, GTMaterials.Steam.getFluid(16000));
    }

    private static boolean isGone(GameTestHelper helper) {
        return helper.getLevel().getBlockState(helper.absolutePos(CONTROLLER)).isAir();
    }

    private static void assertStatus(GameTestHelper helper, LargeBoilerMachine boiler, BoilerStatus expected) {
        helper.assertTrue(boiler.getBoilerStatus() == expected,
                "Expected %s, got %s".formatted(expected, boiler.getBoilerStatus()));
    }

    @GameTest(template = "empty_5x5", batch = BATCH, timeoutTicks = BURST_TICKS + 200)
    public static void blockedBoilerExplodesTest(GameTestHelper helper) {
        LargeBoilerMachine boiler = placeBoiler(helper, false);
        blockOutput(helper);
        setField(boiler, "pressure", 100f);
        keepRunning(helper, boiler, true);
        helper.runAfterDelay(40, () -> {
            assertStatus(helper, boiler, BoilerStatus.OVERPRESSURE);
            int seconds = boiler.getBoilerStatusSeconds();
            helper.assertTrue(seconds >= 55 && seconds <= 60, "Expected about 58 seconds left, got " + seconds);
        });
        helper.runAfterDelay(BURST_TICKS - 30, () -> {
            helper.assertFalse(isGone(helper), "Boiler exploded too early");
            helper.assertTrue(boiler.getPressure() > LargeBoilerMachine.WARNING_PRESSURE, "Pressure is too low");
        });
        helper.runAfterDelay(BURST_TICKS + 60, () -> {
            helper.assertTrue(isGone(helper), "Boiler didn't explode");
            helper.succeed();
        });
    }

    @GameTest(template = "empty_5x5", batch = BATCH, timeoutTicks = BURST_TICKS + 400)
    public static void valveSavesBoilerTest(GameTestHelper helper) {
        LargeBoilerMachine boiler = placeBoiler(helper, true);
        blockOutput(helper);
        setField(boiler, "pressure", 100f);
        keepRunning(helper, boiler, true);
        helper.runAfterDelay(BURST_TICKS + 200, () -> {
            helper.assertFalse(isGone(helper), "Boiler exploded in spite of the valve");
            helper.assertTrue(boiler.getPressure() == LargeBoilerMachine.VALVE_PRESSURE,
                    "Expected the valve to hold 110%, got " + boiler.getPressure());
            assertStatus(helper, boiler, BoilerStatus.VALVE_OPEN);
            helper.succeed();
        });
    }

    @GameTest(template = "empty_5x5", batch = BATCH, timeoutTicks = 400)
    public static void pressureFallsWhenSteamIsTakenTest(GameTestHelper helper) {
        LargeBoilerMachine boiler = placeBoiler(helper, false);
        setField(boiler, "pressure", 130f);
        keepRunning(helper, boiler, true);
        helper.onEachTick(() -> setHatch(helper, STEAM_HATCH, FluidStack.EMPTY));
        helper.runAfterDelay(340, () -> {
            helper.assertTrue(boiler.getPressure() == LargeBoilerMachine.NORMAL_PRESSURE,
                    "Expected 100%, got " + boiler.getPressure());
            helper.assertTrue(boiler.getSteamRateTenths() >= 17000, "Boiler doesn't run at full power");
            helper.succeed();
        });
    }

    @GameTest(template = "empty_5x5", batch = BATCH, timeoutTicks = 400)
    public static void dryBoilerWarnsBeforeExplosionTest(GameTestHelper helper) {
        LargeBoilerMachine boiler = placeBoiler(helper, false);
        keepRunning(helper, boiler, false);
        helper.runAfterDelay(LargeBoilerMachine.DRY_TICKS - 40, () -> {
            helper.assertFalse(isGone(helper), "Dry boiler exploded without a long enough warning");
            assertStatus(helper, boiler, BoilerStatus.OUT_OF_WATER);
        });
        helper.runAfterDelay(LargeBoilerMachine.DRY_TICKS + 40, () -> {
            helper.assertTrue(isGone(helper), "Dry boiler didn't explode");
            helper.succeed();
        });
    }

    @GameTest(template = "empty_5x5", batch = BATCH, timeoutTicks = 400)
    public static void fusiblePlugSavesDryBoilerTest(GameTestHelper helper) {
        LargeBoilerMachine boiler = placeBoiler(helper, false);
        boiler.plugSlot.setStackInSlot(0, GTItems.FUSIBLE_PLUG.asStack());
        setTemperature(boiler, boiler.getMaxTemperature());
        boiler.formStructure("main"); // starts the heat logic
        helper.runAfterDelay(LargeBoilerMachine.DRY_TICKS + 60, () -> {
            helper.assertFalse(isGone(helper), "Dry boiler exploded in spite of the plug");
            helper.assertTrue(boiler.plugSlot.getStackInSlot(0).isEmpty(), "The plug is still there");
            helper.assertTrue(boiler.getCurrentTemperature() < 100, "Boiler is still hot");
            assertStatus(helper, boiler, BoilerStatus.PLUG_MELTED);
            helper.assertFalse(boiler.getRecipeLogic().isWorkingEnabled(), "Boiler would heat up again");

            boiler.plugSlot.setStackInSlot(0, GTItems.FUSIBLE_PLUG.asStack());
            helper.assertTrue(boiler.getRecipeLogic().isWorkingEnabled(), "A new plug doesn't start the boiler");
            assertStatus(helper, boiler, BoilerStatus.IDLE);
            helper.succeed();
        });
    }

    @GameTest(template = "empty_5x5", batch = BATCH, timeoutTicks = 200)
    public static void boilerTakesWaterOfTurbinesTest(GameTestHelper helper) {
        LargeBoilerMachine boiler = placeBoiler(helper, true);
        keepRunning(helper, boiler, false);
        helper.onEachTick(() -> {
            if (!isGone(helper)) setHatch(helper, WATER_HATCH, GTMaterials.DistilledWater.getFluid(16000));
        });
        helper.runAfterDelay(50, () -> {
            helper.assertTrue(boiler.getSteamRateTenths() >= 17000, "Boiler makes no steam from distilled water");
            helper.assertTrue(boiler.getWaterSeconds() > 60, "Boiler window doesn't count distilled water");
            helper.succeed();
        });
    }

    @GameTest(template = "empty_5x5", batch = BATCH, timeoutTicks = 500)
    public static void waterInTimeSavesBoilerTest(GameTestHelper helper) {
        LargeBoilerMachine boiler = placeBoiler(helper, true);
        keepRunning(helper, boiler, false);
        helper.onEachTick(() -> {
            if (helper.getTick() > LargeBoilerMachine.DRY_TICKS / 2 && !isGone(helper)) {
                setHatch(helper, WATER_HATCH, new FluidStack(Fluids.WATER, 16000));
                setHatch(helper, STEAM_HATCH, FluidStack.EMPTY);
            }
        });
        helper.runAfterDelay(LargeBoilerMachine.DRY_TICKS * 2, () -> {
            helper.assertFalse(isGone(helper), "Boiler exploded although it got water again");
            helper.assertTrue(boiler.getBoilerStatus() != BoilerStatus.OUT_OF_WATER, "Boiler didn't recover");
            helper.succeed();
        });
    }

    @GameTest(template = "empty_5x5", batch = BATCH, timeoutTicks = 200)
    public static void steamGradeCanBeChosenTest(GameTestHelper helper) {
        LargeBoilerMachine boiler = placeBoiler(helper, true);
        blockOutput(helper);
        boiler.setSteamGrade(SteamGrade.HIGH);
        var tank = ((FluidHatchPartMachine) helper.getBlockEntity(STEAM_HATCH)).tank;
        helper.assertTrue(tank.getFluidInTank(0).isEmpty(), "Old steam blocks the output hatch");
        keepRunning(helper, boiler, true);
        helper.runAfterDelay(25, () -> {
            helper.assertTrue(SteamGrade.HIGH.matches(tank.getFluidInTank(0)), "Boiler made the wrong steam");
            // 1800 mB/t of ordinary steam are 450 mB/t of dense steam
            int rate = boiler.getSteamRateTenths();
            helper.assertTrue(rate >= 4400 && rate <= 4500, "Expected about 450 mB/t, got " + rate / 10.0);
            helper.succeed();
        });
    }

    @GameTest(template = "empty_5x5", batch = BATCH)
    public static void bronzeBoilerOnlyMakesOrdinarySteamTest(GameTestHelper helper) {
        helper.setBlock(CONTROLLER, GTMultiMachines.LARGE_BOILER_BRONZE.getBlock());
        var boiler = (LargeBoilerMachine) helper.getBlockEntity(CONTROLLER);
        boiler.setSteamGrade(SteamGrade.HIGH);
        helper.assertTrue(boiler.getSteamGrade() == SteamGrade.LOW, "Bronze boiler makes high pressure steam");
        helper.succeed();
    }

    @GameTest(template = "empty_5x5", batch = BATCH, timeoutTicks = 400)
    public static void gaugeOnBoilerHatchGivesRedstoneTest(GameTestHelper helper) {
        LargeBoilerMachine boiler = placeBoiler(helper, true);
        blockOutput(helper);
        setField(boiler, "pressure", 109f);
        keepRunning(helper, boiler, true);
        var hatch = (MetaMachine) helper.getBlockEntity(WATER_HATCH);
        var gauge = (PressureGaugeCover) TestUtils.placeCover(helper, hatch, GTItems.COVER_PRESSURE_GAUGE.asStack(),
                Direction.WEST);
        helper.runAfterDelay(120, () -> {
            helper.assertTrue(gauge.getRedstoneSignalOutput() == 11,
                    "Expected a signal of 11 at 110%, got " + gauge.getRedstoneSignalOutput());
            helper.assertTrue(gauge.getNeedle() == PressureGaugeCover.HIGH, "Needle is in the wrong place");
            helper.succeed();
        });
    }

    // The front is the only free side of the controller, so a machine controller has to fit there
    @GameTest(template = "empty_5x5", batch = BATCH, timeoutTicks = 200)
    public static void redstonePutsOutTheFireTest(GameTestHelper helper) {
        LargeBoilerMachine boiler = placeBoiler(helper, true);
        boiler.setFrontFacing(Direction.NORTH);
        TestUtils.placeCover(helper, boiler, GTItems.COVER_MACHINE_CONTROLLER.asStack(), Direction.NORTH);
        helper.assertTrue(boiler.getRecipeLogic().isWorkingEnabled(), "Boiler is off without a signal");
        helper.setBlock(CONTROLLER.north(), Blocks.REDSTONE_BLOCK);
        helper.runAfterDelay(10, () -> {
            boolean running = boiler.getRecipeLogic().isWorkingEnabled();
            // outside of the test area, nobody else cleans it up
            helper.setBlock(CONTROLLER.north(), Blocks.AIR);
            helper.assertFalse(running, "Redstone doesn't stop the boiler");
            helper.succeed();
        });
    }

    @GameTest(template = "empty_5x5", batch = BATCH, timeoutTicks = 200)
    public static void gaugeOnPipeShowsDangerTest(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 2, 1);
        helper.setBlock(pos, Block.byItem(
                ChemicalHelper.get(TagPrefix.pipeNormalFluid, GTMaterials.Bronze).getItem()));
        var pipe = (FluidPipeBlockEntity) helper.getBlockEntity(pos);
        helper.assertTrue(pipe.getCoverContainer().placeCoverOnSide(Direction.NORTH,
                GTItems.COVER_PRESSURE_GAUGE.asStack(), GTCovers.PRESSURE_GAUGE, null), "Gauge doesn't fit on a pipe");
        var gauge = (PressureGaugeCover) pipe.getCoverContainer().getCoverAtSide(Direction.NORTH);
        pipe.getTankList(Direction.UP).fill(GTMaterials.Steam.getFluid(500), FluidAction.EXECUTE);
        helper.runAfterDelay(25, () -> {
            // 10 of 16 bar
            helper.assertTrue(gauge.getRedstoneSignalOutput() == 6,
                    "Expected a signal of 6, got " + gauge.getRedstoneSignalOutput());
            helper.assertTrue(gauge.getNeedle() == PressureGaugeCover.NORMAL, "Needle should be green");
            pipe.getFluidTanks()[0].setFluid(GTMaterials.HighPressureSteam.getFluid(500));
        });
        helper.runAfterDelay(50, () -> {
            helper.assertTrue(gauge.getRedstoneSignalOutput() == 15,
                    "Expected a signal of 15, got " + gauge.getRedstoneSignalOutput());
            helper.assertTrue(gauge.getNeedle() == PressureGaugeCover.DANGER, "Needle should be red");
            helper.succeed();
        });
    }
}
