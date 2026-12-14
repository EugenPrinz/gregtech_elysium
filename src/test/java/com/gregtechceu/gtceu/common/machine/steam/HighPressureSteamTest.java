package com.gregtechceu.gtceu.common.machine.steam;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.steam.SimpleSteamMachine;
import com.gregtechceu.gtceu.api.machine.steam.SteamBoilerMachine;
import com.gregtechceu.gtceu.api.misc.virtualregistry.entries.VirtualTank;
import com.gregtechceu.gtceu.common.blockentity.FluidPipeBlockEntity;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.machines.GTMultiMachines;
import com.gregtechceu.gtceu.common.machine.multiblock.electric.MultiblockTankMachine;
import com.gregtechceu.gtceu.common.machine.storage.QuantumTankMachine;
import com.gregtechceu.gtceu.common.pipelike.fluidpipe.longdistance.LDFluidEndpointMachine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidUtil;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(GTCEu.MOD_ID)
@PrefixGameTestTemplate(false)
public class HighPressureSteamTest {

    private static final String BATCH = "highPressureSteam";

    private static FluidStack low(int amount) {
        return GTMaterials.Steam.getFluid(amount);
    }

    private static FluidStack high(int amount) {
        return GTMaterials.HighPressureSteam.getFluid(amount);
    }

    @SuppressWarnings("unchecked")
    private static <T extends MetaMachine> T place(GameTestHelper helper, BlockPos pos, Block block) {
        helper.setBlock(pos, block);
        return (T) helper.getBlockEntity(pos);
    }

    private static SteamSolidBoilerMachine placeBoiler(GameTestHelper helper, BlockPos pos, int temperature) {
        SteamSolidBoilerMachine boiler = place(helper, pos, GTMachines.STEAM_SOLID_BOILER.right().getBlock());
        boiler.fuelHandler.storage.setStackInSlot(0, new ItemStack(Items.COAL, 64));
        boiler.waterTank.getStorages()[0].setFluid(new FluidStack(Fluids.WATER, 16000));
        try {
            var field = SteamBoilerMachine.class.getDeclaredField("currentTemperature");
            field.setAccessible(true);
            field.setInt(boiler, temperature);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        return boiler;
    }

    private static void assertAmount(GameTestHelper helper, String what, int actual, int min, int max) {
        helper.assertTrue(actual >= min && actual <= max,
                "Expected %s between %s and %s mB, got %s".formatted(what, min, max, actual));
    }

    @GameTest(template = "empty_5x5", batch = BATCH, timeoutTicks = 300)
    public static void steelBoilerMakesDenseSteamTest(GameTestHelper helper) {
        var boiler = placeBoiler(helper, new BlockPos(1, 2, 1), 1000);
        helper.runAfterDelay(200, () -> {
            FluidStack steam = boiler.steamTank.getFluidInTank(0);
            helper.assertTrue(steam.isFluidEqual(high(1)), "Steel boiler made the wrong steam");
            boiler.waterTank.setFluidInTank(0, FluidStack.EMPTY);
            helper.assertTrue(boiler.waterTank.fill(GTMaterials.DistilledWater.getFluid(100), FluidAction.SIMULATE) ==
                    100, "Small boiler refuses distilled water");
            // 15 mB/t of ordinary steam are 3.75 mB/t of dense steam
            assertAmount(helper, "steam", steam.getAmount(), 700, 800);
            helper.succeed();
        });
    }

    // A cold boiler makes less than a whole mB per cycle more than it can give out, nothing of it may be lost
    @GameTest(template = "empty_5x5", batch = BATCH, timeoutTicks = 300)
    public static void coldSteelBoilerLosesNothingTest(GameTestHelper helper) {
        var boiler = placeBoiler(helper, new BlockPos(1, 2, 1), 100);
        helper.runAfterDelay(250, () -> {
            // 15 to 18 mB of ordinary steam per cycle, 24 or 25 cycles. Rounding down would give 100 mB at most
            assertAmount(helper, "steam", boiler.steamTank.getFluidInTank(0).getAmount(), 90, 115);
            helper.assertFalse(boiler.getSteamFill() == 0, "Boiler vented");
            helper.succeed();
        });
    }

    @GameTest(template = "empty_5x5", batch = BATCH, timeoutTicks = 900)
    public static void bothMachinesUseTheSameEnergyTest(GameTestHelper helper) {
        SimpleSteamMachine bronze = place(helper, new BlockPos(0, 2, 0), GTMachines.STEAM_FURNACE.left().getBlock());
        SimpleSteamMachine steel = place(helper, new BlockPos(3, 2, 0), GTMachines.STEAM_FURNACE.right().getBlock());
        helper.assertTrue(steel.steamTank.fill(low(1000), FluidAction.EXECUTE) == 0, "Steel machine took old steam");
        helper.assertTrue(bronze.steamTank.fill(high(1000), FluidAction.EXECUTE) == 0, "Bronze machine took dense steam");
        helper.assertTrue(steel.steamTank.fill(high(8000), FluidAction.EXECUTE) == 8000, "Steel machine took no steam");
        helper.assertTrue(bronze.steamTank.fill(low(8000), FluidAction.EXECUTE) == 8000, "Bronze machine took no steam");
        bronze.importItems.storage.setStackInSlot(0, new ItemStack(Items.COBBLESTONE));
        steel.importItems.storage.setStackInSlot(0, new ItemStack(Items.COBBLESTONE));
        helper.succeedWhen(() -> {
            helper.assertTrue(bronze.exportItems.getStackInSlot(0).is(Items.STONE), "Bronze furnace isn't done");
            helper.assertTrue(steel.exportItems.getStackInSlot(0).is(Items.STONE), "Steel furnace isn't done");
            int usedLow = 8000 - bronze.steamTank.getFluidInTank(0).getAmount();
            int usedHigh = 8000 - steel.steamTank.getFluidInTank(0).getAmount();
            helper.assertTrue(usedHigh > 0 && usedLow == usedHigh * 4,
                    "Used %s mB of low and %s mB of high pressure steam".formatted(usedLow, usedHigh));
        });
    }

    @GameTest(template = "empty_5x5", batch = BATCH)
    public static void oldSteamDoesNotBlockSteelMachinesTest(GameTestHelper helper) {
        SimpleSteamMachine machine = place(helper, new BlockPos(1, 2, 1), GTMachines.STEAM_FURNACE.right().getBlock());
        machine.steamTank.setFluidInTank(0, low(5000));
        machine.onUnload();
        machine.onLoad();
        helper.assertTrue(machine.steamTank.isEmpty() || machine.steamTank.getFluidInTank(0).isEmpty(),
                "Old steam stayed in the machine");
        helper.assertTrue(machine.steamTank.fill(high(100), FluidAction.EXECUTE) == 100, "Machine is still blocked");
        helper.succeed();
    }

    /** A furnace with the vent to the east and enough steam for many recipes */
    private static SimpleSteamMachine placeFurnace(GameTestHelper helper, boolean highPressure, int cobblestone) {
        var definition = highPressure ? GTMachines.STEAM_FURNACE.right() : GTMachines.STEAM_FURNACE.left();
        SimpleSteamMachine furnace = place(helper, new BlockPos(1, 2, 1), definition.getBlock());
        furnace.setFrontFacing(Direction.NORTH);
        furnace.setOutputFacing(Direction.EAST);
        furnace.steamTank.fill(highPressure ? high(16000) : low(16000), FluidAction.EXECUTE);
        furnace.importItems.storage.setStackInSlot(0, new ItemStack(Items.COBBLESTONE, cobblestone));
        return furnace;
    }

    private static QuantumTankMachine placeCollector(GameTestHelper helper) {
        QuantumTankMachine tank = place(helper, new BlockPos(2, 2, 1), GTMachines.SUPER_TANK[GTValues.LV].getBlock());
        tank.setFrontFacing(Direction.UP);
        return tank;
    }

    private static void assertSmelted(GameTestHelper helper, SimpleSteamMachine furnace, int amount) {
        helper.assertTrue(furnace.exportItems.getStackInSlot(0).getCount() >= amount,
                "Furnace isn't done: " + furnace.exportItems.getStackInSlot(0));
    }

    @GameTest(template = "empty_5x5", batch = BATCH, timeoutTicks = 900)
    public static void exhaustIsCollectedTest(GameTestHelper helper) {
        SimpleSteamMachine furnace = placeFurnace(helper, true, 2);
        QuantumTankMachine tank = placeCollector(helper);
        helper.succeedWhen(() -> {
            assertSmelted(helper, furnace, 2);
            int used = 16000 - furnace.steamTank.getFluidInTank(0).getAmount();
            helper.assertTrue(tank.getStored().isFluidEqual(low(1)), "Exhaust is the wrong steam");
            helper.assertTrue(used > 0 && tank.getStoredAmount() == used,
                    "Used %s mB, but %s mB came out".formatted(used, tank.getStoredAmount()));
        });
    }

    @GameTest(template = "empty_5x5", batch = BATCH, timeoutTicks = 900)
    public static void fullCollectorDoesNotStopMachineTest(GameTestHelper helper) {
        SimpleSteamMachine furnace = placeFurnace(helper, true, 2);
        // an old machine right at the vent, with a full tank and nothing to do
        SimpleSteamMachine old = place(helper, new BlockPos(2, 2, 1), GTMachines.STEAM_FURNACE.left().getBlock());
        old.steamTank.fill(low(16000), FluidAction.EXECUTE);
        helper.succeedWhen(() -> assertSmelted(helper, furnace, 2));
    }

    @GameTest(template = "empty_5x5", batch = BATCH, timeoutTicks = 1400)
    public static void exhaustFeedsOldMachineTest(GameTestHelper helper) {
        SimpleSteamMachine furnace = placeFurnace(helper, true, 8);
        SimpleSteamMachine old = place(helper, new BlockPos(2, 2, 1), GTMachines.STEAM_FURNACE.left().getBlock());
        old.importItems.storage.setStackInSlot(0, new ItemStack(Items.COBBLESTONE));
        helper.succeedWhen(() -> helper.assertTrue(old.exportItems.getStackInSlot(0).is(Items.STONE),
                "Old furnace doesn't run on the exhaust of the new one: " + furnace.getRecipeLogic().getStatus()));
    }

    @GameTest(template = "empty_5x5", batch = BATCH, timeoutTicks = 700)
    public static void wallStillBlocksVentTest(GameTestHelper helper) {
        SimpleSteamMachine furnace = placeFurnace(helper, true, 4);
        helper.setBlock(new BlockPos(2, 2, 1), Blocks.STONE);
        helper.runAfterDelay(600, () -> {
            helper.assertTrue(furnace.exportItems.getStackInSlot(0).getCount() <= 1,
                    "Furnace works with its vent in a wall");
            helper.succeed();
        });
    }

    @GameTest(template = "empty_5x5", batch = BATCH, timeoutTicks = 600)
    public static void bronzeMachineHasNoUsefulExhaustTest(GameTestHelper helper) {
        placeFurnace(helper, false, 2);
        QuantumTankMachine tank = placeCollector(helper);
        helper.runAfterDelay(500, () -> {
            helper.assertTrue(tank.getStored().isEmpty(), "Bronze machine gives steam back");
            helper.succeed();
        });
    }

    // The supply line of a machine is empty every other moment, its own exhaust must not get in there
    @GameTest(template = "empty_5x5", batch = BATCH, timeoutTicks = 400)
    public static void exhaustStaysOutOfSupplyLineTest(GameTestHelper helper) {
        placePipe(helper, new BlockPos(2, 2, 1), GTMaterials.Steel);
        var pipe = (FluidPipeBlockEntity) helper.getBlockEntity(new BlockPos(2, 2, 1));
        pipe.setConnection(Direction.WEST, true, false);
        pipe.getFluidTanks()[0].setFluid(high(100));
        helper.runAfterDelay(20, () -> {
            pipe.getFluidTanks()[0].setFluid(FluidStack.EMPTY);
            helper.assertTrue(pipe.carriesOtherSteam(GTMaterials.Steam.getFluid()), "Pipe forgot its steam");
            helper.assertFalse(pipe.carriesOtherSteam(GTMaterials.HighPressureSteam.getFluid()),
                    "Pipe refuses its own steam");
            placeFurnace(helper, true, 1);
        });
        helper.onEachTick(() -> helper.assertFalse(
                pipe.getFluidTanks()[0].getFluid().getFluid() == GTMaterials.Steam.getFluid() &&
                        helper.getTick() < 180,
                "Exhaust got into the supply line"));
        helper.runAfterDelay(200, helper::succeed);
    }

    private static SteamReducerMachine placeReducer(GameTestHelper helper, BlockPos pos) {
        SteamReducerMachine reducer = place(helper, pos, GTMachines.STEAM_REDUCER.getBlock());
        reducer.setFrontFacing(Direction.EAST);
        return reducer;
    }

    @GameTest(template = "empty_5x5", batch = BATCH, timeoutTicks = 200)
    public static void reducerExpandsSteamTest(GameTestHelper helper) {
        var reducer = placeReducer(helper, new BlockPos(1, 2, 1));
        QuantumTankMachine tank = place(helper, new BlockPos(2, 2, 1), GTMachines.SUPER_TANK[GTValues.LV].getBlock());
        tank.setFrontFacing(Direction.UP);

        IFluidHandler back = reducer.getFluidHandlerCap(Direction.WEST, true);
        IFluidHandler front = reducer.getFluidHandlerCap(Direction.EAST, true);
        helper.assertTrue(reducer.getFluidHandlerCap(Direction.NORTH, true) == null, "Reducer has a tank at its side");
        helper.assertTrue(front.fill(high(1000), FluidAction.EXECUTE) == 0, "Reducer took steam at the front");
        helper.assertTrue(back.fill(low(1000), FluidAction.EXECUTE) == 0, "Reducer took low pressure steam");
        helper.assertTrue(back.fill(high(1000), FluidAction.EXECUTE) == 1000, "Reducer took no steam at the back");
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(tank.getStored().isFluidEqual(low(1)), "Wrong fluid behind the reducer");
            assertAmount(helper, "steam behind the reducer", (int) tank.getStoredAmount(), 4000, 4000);
            helper.assertTrue(reducer.inputTank.getFluidInTank(0).isEmpty(), "Steam is left in the reducer");
            helper.succeed();
        });
    }

    @GameTest(template = "empty_5x5", batch = BATCH, timeoutTicks = 200)
    public static void reducerTakesSuperheatedSteamTest(GameTestHelper helper) {
        var reducer = placeReducer(helper, new BlockPos(1, 2, 1));
        // an odd amount: 1 mB becomes 2.5 mB, and the half has to wait for the next one
        reducer.inputTank.fillInternal(GTMaterials.SuperheatedSteam.getFluid(1001), FluidAction.EXECUTE);
        helper.runAfterDelay(40, () -> {
            FluidStack output = reducer.outputTank.getFluidInTank(0);
            helper.assertTrue(output.isFluidEqual(high(1)), "Reducer made the wrong steam");
            assertAmount(helper, "steam", output.getAmount(), 2502, 2502);
            helper.assertTrue(reducer.inputTank.getFluidInTank(0).isEmpty(), "Steam is left in the reducer");
            reducer.inputTank.fillInternal(GTMaterials.SuperheatedSteam.getFluid(1), FluidAction.EXECUTE);
        });
        helper.runAfterDelay(60, () -> {
            assertAmount(helper, "steam", reducer.outputTank.getFluidInTank(0).getAmount(), 2505, 2505);
            helper.succeed();
        });
    }

    @GameTest(template = "empty_5x5", batch = BATCH, timeoutTicks = 200)
    public static void blockedReducerLosesNothingTest(GameTestHelper helper) {
        var reducer = placeReducer(helper, new BlockPos(1, 2, 1));
        reducer.outputTank.setFluidInTank(0, low(15998));
        reducer.inputTank.fillInternal(high(1000), FluidAction.EXECUTE);
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(reducer.inputTank.getFluidInTank(0).getAmount() == 1000, "Reducer lost its input");
            helper.assertTrue(reducer.outputTank.getFluidInTank(0).getAmount() == 15998, "Reducer overfilled");
            helper.succeed();
        });
    }

    private static void placePipe(GameTestHelper helper, BlockPos pos, Material material) {
        helper.setBlock(pos, Block.byItem(ChemicalHelper.get(TagPrefix.pipeNormalFluid, material).getItem()));
        var pipe = (FluidPipeBlockEntity) helper.getBlockEntity(pos);
        pipe.setConnection(Direction.WEST, true, false);
        pipe.setConnection(Direction.EAST, true, false);
    }

    // The whole point of the reducer: a steel boiler feeds an old bronze line
    @GameTest(template = "empty_5x5", batch = BATCH, timeoutTicks = 1000)
    public static void steelBoilerFeedsBronzeLineTest(GameTestHelper helper) {
        placeBoiler(helper, new BlockPos(0, 2, 1), 1000);
        placeReducer(helper, new BlockPos(2, 2, 1));
        SimpleSteamMachine furnace = place(helper, new BlockPos(4, 2, 1),
                GTMachines.STEAM_FURNACE.left().getBlock());
        furnace.importItems.storage.setStackInSlot(0, new ItemStack(Items.COBBLESTONE));
        placePipe(helper, new BlockPos(1, 2, 1), GTMaterials.Steel);
        placePipe(helper, new BlockPos(3, 2, 1), GTMaterials.Bronze);
        helper.succeedWhen(() -> {
            helper.assertTrue(helper.getBlockEntity(new BlockPos(1, 2, 1)) instanceof FluidPipeBlockEntity,
                    "Steel pipe burst");
            helper.assertTrue(helper.getBlockEntity(new BlockPos(3, 2, 1)) instanceof FluidPipeBlockEntity,
                    "Bronze pipe burst");
            helper.assertTrue(furnace.exportItems.getStackInSlot(0).is(Items.STONE), "Furnace isn't done");
        });
    }

    private static void assertHolds(GameTestHelper helper, String what, IFluidHandler handler, boolean dense) {
        helper.assertTrue(handler.fill(low(1000), FluidAction.SIMULATE) > 0, what + " doesn't hold ordinary steam");
        helper.assertTrue(handler.fill(high(1000), FluidAction.SIMULATE) > 0 == dense,
                what + (dense ? " doesn't hold" : " holds") + " high pressure steam");
    }

    private static IFluidHandler itemTank(ItemStack stack) {
        return FluidUtil.getFluidHandler(stack).orElseThrow(IllegalStateException::new);
    }

    @GameTest(template = "empty_5x5", batch = BATCH)
    public static void onlyStrongTanksHoldDenseSteamTest(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 2, 1);
        for (var entry : new Object[][] { { GTMachines.BRONZE_DRUM, false }, { GTMachines.ALUMINIUM_DRUM, false },
                { GTMachines.STEEL_DRUM, true }, { GTMachines.SUPER_TANK[GTValues.LV], false },
                { GTMachines.QUANTUM_TANK[GTValues.IV], false } }) {
            var definition = (com.gregtechceu.gtceu.api.machine.MachineDefinition) entry[0];
            MetaMachine machine = place(helper, pos, definition.getBlock());
            assertHolds(helper, definition.getName(), machine.getFluidHandlerCap(null, false), (boolean) entry[1]);
        }
        assertHolds(helper, "Bronze drum item", itemTank(GTMachines.BRONZE_DRUM.asStack()), false);
        assertHolds(helper, "Steel drum item", itemTank(GTMachines.STEEL_DRUM.asStack()), true);
        assertHolds(helper, "Universal cell", itemTank(GTItems.FLUID_CELL_UNIVERSAL.asStack()), false);
        assertHolds(helper, "Steel cell", itemTank(GTItems.FLUID_CELL_LARGE_STEEL.asStack()), true);

        MultiblockTankMachine bronze = place(helper, pos, GTMultiMachines.BRONZE_MULTIBLOCK_TANK.getBlock());
        assertHolds(helper, "Bronze multiblock tank", bronze.getTank(), false);
        MultiblockTankMachine steel = place(helper, pos, GTMultiMachines.STEEL_MULTIBLOCK_TANK.getBlock());
        assertHolds(helper, "Steel multiblock tank", steel.getTank(), true);

        assertHolds(helper, "Ender link", new VirtualTank().getFluidTank(), false);
        assertHolds(helper, "Long distance pipeline",
                new LDFluidEndpointMachine.FluidHandlerWrapper(new FluidTank(16000)), false);
        helper.succeed();
    }
}
