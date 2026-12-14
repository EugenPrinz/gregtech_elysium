package com.gregtechceu.gtceu.common.machine.steam;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.steam.BoilerStatus;
import com.gregtechceu.gtceu.api.machine.steam.IBoilerReadout;
import com.gregtechceu.gtceu.api.machine.steam.SteamBoilerMachine;
import com.gregtechceu.gtceu.common.data.GTBlocks;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(GTCEu.MOD_ID)
@PrefixGameTestTemplate(false)
public class BoilerStatusTest {

    private static final String BATCH = "boilerStatus";

    /** Heating up takes minutes, so the temperature is set directly */
    private static void setTemperature(MetaMachine boiler, int temperature) {
        Class<?> owner = boiler instanceof LargeBoilerMachine ? LargeBoilerMachine.class : SteamBoilerMachine.class;
        try {
            var field = owner.getDeclaredField("currentTemperature");
            field.setAccessible(true);
            field.setInt(boiler, temperature);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static SteamSolidBoilerMachine placeSmallBoiler(GameTestHelper helper, boolean fuel, int water) {
        BlockPos pos = new BlockPos(1, 2, 1);
        helper.setBlock(pos, GTMachines.STEAM_SOLID_BOILER.left().getBlock());
        var boiler = (SteamSolidBoilerMachine) helper.getBlockEntity(pos);
        if (fuel) boiler.fuelHandler.storage.setStackInSlot(0, new ItemStack(Items.COAL, 64));
        setWater(boiler, water);
        return boiler;
    }

    private static void setWater(SteamSolidBoilerMachine boiler, int amount) {
        boiler.waterTank.getStorages()[0].setFluid(new FluidStack(Fluids.WATER, amount));
    }

    private static void setSteam(SteamSolidBoilerMachine boiler, int amount) {
        boiler.steamTank.getStorages()[0].setFluid(GTMaterials.Steam.getFluid(amount));
    }

    private static void assertStatus(GameTestHelper helper, IBoilerReadout boiler, BoilerStatus expected) {
        helper.assertTrue(boiler.getBoilerStatus() == expected,
                "Expected %s, got %s".formatted(expected, boiler.getBoilerStatus()));
    }

    private static void assertBetween(GameTestHelper helper, String what, double value, double min, double max) {
        helper.assertTrue(value >= min && value <= max,
                "Expected %s between %s and %s, got %s".formatted(what, min, max, value));
    }

    @GameTest(template = "empty_5x5", batch = BATCH, timeoutTicks = 200)
    public static void smallBoilerHeatsUpTest(GameTestHelper helper) {
        var boiler = placeSmallBoiler(helper, false, 0);
        assertStatus(helper, boiler, BoilerStatus.IDLE);
        boiler.fuelHandler.storage.setStackInSlot(0, new ItemStack(Items.COAL, 64));
        helper.runAfterDelay(30, () -> {
            assertStatus(helper, boiler, BoilerStatus.HEATING_NO_WATER);
            setWater(boiler, 16000);
            assertStatus(helper, boiler, BoilerStatus.HEATING);
            // 100 degrees, 1 degree every 24 ticks
            assertBetween(helper, "time until steam", boiler.getBoilerStatusSeconds(), 115, 120);
            setTemperature(boiler, 100);
            assertStatus(helper, boiler, BoilerStatus.WARMING_UP);
            assertBetween(helper, "time until full power", boiler.getBoilerStatusSeconds(), 475, 480);
            setTemperature(boiler, 500);
            assertStatus(helper, boiler, BoilerStatus.WORKING);
            helper.assertTrue(boiler.getSteamRateTenths() == 60, "Expected 6 mB/t");
            helper.assertTrue(boiler.getWaterSeconds() == 8000, "Expected water for 8000 seconds");
            helper.succeed();
        });
    }

    @GameTest(template = "empty_5x5", batch = BATCH, timeoutTicks = 200)
    public static void smallBoilerWarnsAboutWaterTest(GameTestHelper helper) {
        var boiler = placeSmallBoiler(helper, true, 16000);
        helper.runAfterDelay(30, () -> {
            setTemperature(boiler, 500);
            setWater(boiler, 60);
            assertStatus(helper, boiler, BoilerStatus.LOW_WATER);
            helper.assertTrue(boiler.getBoilerStatusSeconds() == 30, "Expected water for 30 seconds");
            setWater(boiler, 0);
            assertStatus(helper, boiler, BoilerStatus.DRY);
            helper.assertTrue(boiler.getSteamRateTenths() == 0, "A dry boiler makes no steam");
        });
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(boiler.isHasNoWater(), "Boiler isn't dangerous");
            assertStatus(helper, boiler, BoilerStatus.DRY);
            helper.succeed();
        });
    }

    @GameTest(template = "empty_5x5", batch = BATCH, timeoutTicks = 200)
    public static void smallBoilerTellsThatItVentsTest(GameTestHelper helper) {
        var boiler = placeSmallBoiler(helper, true, 16000);
        helper.runAfterDelay(30, () -> {
            setTemperature(boiler, 500);
            setSteam(boiler, 16000);
        });
        helper.runAfterDelay(60, () -> {
            assertBetween(helper, "fill level after venting", boiler.getSteamFill(), 0.75, 0.8);
            assertStatus(helper, boiler, BoilerStatus.FULL);
            // somebody takes the steam
            setSteam(boiler, 5000);
        });
        helper.runAfterDelay(90, () -> {
            assertStatus(helper, boiler, BoilerStatus.WORKING);
            helper.succeed();
        });
    }

    @GameTest(template = "empty_5x5", batch = BATCH, timeoutTicks = 200)
    public static void largeBoilerStatusTest(GameTestHelper helper) {
        LargeBoilerMachine boiler = placeLargeBoiler(helper);
        TestUtils.formMultiblock(helper, boiler);
        var water = (FluidHatchPartMachine) helper.getBlockEntity(new BlockPos(0, 1, 1));
        var steam = (FluidHatchPartMachine) helper.getBlockEntity(new BlockPos(1, 4, 1));
        assertStatus(helper, boiler, BoilerStatus.IDLE);

        water.tank.getStorages()[0].setFluid(new FluidStack(Fluids.WATER, 16000));
        setTemperature(boiler, 1000);
        boiler.formStructure("main"); // starts the heat logic
        helper.runAfterDelay(10, () -> {
            assertStatus(helper, boiler, BoilerStatus.COOLING);
            assertBetween(helper, "steam rate", boiler.getSteamRateTenths(), 9000, 10000);
            // 1000 mB/t of steam need about 6 mB/t of water
            assertBetween(helper, "water time", boiler.getWaterSeconds(), 120, 140);
            helper.assertTrue(boiler.getSteamFill() > 0, "No pressure in the boiler");
            steam.tank.getStorages()[0].setFluid(GTMaterials.Steam.getFluid(steam.tank.getTankCapacity(0)));
        });
        helper.runAfterDelay(30, () -> {
            assertStatus(helper, boiler, BoilerStatus.LOW_WATER);
            assertBetween(helper, "time until the water is gone", boiler.getBoilerStatusSeconds(), 3, 10);
            setTemperature(boiler, 0);
            helper.succeed();
        });
        helper.runAfterDelay(20, () -> {
            assertStatus(helper, boiler, BoilerStatus.OVERPRESSURE);
            steam.tank.getStorages()[0].setFluid(FluidStack.EMPTY);
            water.tank.getStorages()[0].setFluid(new FluidStack(Fluids.WATER, 1000));
        });
    }

    private static LargeBoilerMachine placeLargeBoiler(GameTestHelper helper) {
        for (BlockPos pos : BlockPos.betweenClosed(0, 1, 0, 2, 4, 2)) {
            helper.setBlock(pos, pos.getY() == 1 ? GTBlocks.FIREBOX_STEEL.get() : GTBlocks.CASING_STEEL_SOLID.get());
        }
        helper.setBlock(new BlockPos(1, 2, 1), GTBlocks.CASING_STEEL_PIPE.get());
        helper.setBlock(new BlockPos(1, 3, 1), GTBlocks.CASING_STEEL_PIPE.get());
        helper.setBlock(new BlockPos(0, 1, 1), GTMachines.FLUID_IMPORT_HATCH[GTValues.LV].getBlock());
        helper.setBlock(new BlockPos(2, 1, 1), GTMachines.AUTO_MAINTENANCE_HATCH.getBlock());
        helper.setBlock(new BlockPos(1, 1, 2), GTMachines.MUFFLER_HATCH[GTValues.LV].getBlock());
        helper.setBlock(new BlockPos(1, 4, 1), GTMachines.FLUID_EXPORT_HATCH[GTValues.LV].getBlock());
        BlockPos controller = new BlockPos(1, 2, 0);
        helper.setBlock(controller, GTMultiMachines.LARGE_BOILER_STEEL.getBlock());
        var boiler = (LargeBoilerMachine) helper.getBlockEntity(controller);
        boiler.setFrontFacing(Direction.NORTH);
        return boiler;
    }
}
