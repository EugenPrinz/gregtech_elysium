package com.gregtechceu.gtceu.common.machine.steam;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.fluids.SteamGrade;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import com.gregtechceu.gtceu.common.data.machines.GTMultiMachines;
import com.gregtechceu.gtceu.common.item.behavior.TurbineRotorBehaviour;
import com.gregtechceu.gtceu.common.machine.multiblock.generator.LargeTurbineMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.RotorHolderPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.SteamItemBusPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.steam.SteamParallelMultiblockMachine;
import com.gregtechceu.gtceu.gametest.util.TestUtils;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(GTCEu.MOD_ID)
@PrefixGameTestTemplate(false)
public class SteamTurbineTest {

    private static final String BATCH = "steamTurbine";

    @SuppressWarnings("unchecked")
    private static <T extends MetaMachine> T place(GameTestHelper helper, BlockPos pos, Block block, Direction front) {
        helper.setBlock(pos, block);
        T machine = (T) helper.getBlockEntity(pos);
        machine.setFrontFacing(front);
        return machine;
    }

    private static SteamTurbineMachine placeSmall(GameTestHelper helper, int tier) {
        return place(helper, new BlockPos(1, 2, 1), GTMachines.STEAM_TURBINE[tier].getBlock(), Direction.NORTH);
    }

    @GameTest(template = "empty_5x5", batch = BATCH)
    public static void turbinesTakeTheSteamOfTheirTierTest(GameTestHelper helper) {
        for (int tier : new int[] { GTValues.LV, GTValues.MV, GTValues.HV }) {
            var tank = placeSmall(helper, tier).importFluids;
            for (SteamGrade grade : SteamGrade.values()) {
                boolean expected = grade.ordinal() <= SteamTurbineMachine.getMaxSteamGrade(tier).ordinal();
                boolean actual = tank.fill(grade.getFluid(100), FluidAction.SIMULATE) > 0;
                helper.assertTrue(actual == expected, "Turbine of tier %s %s %s".formatted(GTValues.VN[tier],
                        actual ? "takes" : "refuses", grade));
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty_5x5", batch = BATCH, timeoutTicks = 200)
    public static void denseSteamGivesTheSameEnergyTest(GameTestHelper helper) {
        var turbine = placeSmall(helper, GTValues.MV);
        turbine.importFluids.fill(GTMaterials.HighPressureSteam.getFluid(1600), FluidAction.EXECUTE);
        helper.runAfterDelay(80, () -> {
            // 2 EU for every mB, four times as much as ordinary steam
            helper.assertTrue(turbine.energyContainer.getEnergyStored() == 3200,
                    "Expected 3200 EU, got " + turbine.energyContainer.getEnergyStored());
            helper.succeed();
        });
    }

    @GameTest(template = "empty_5x5", batch = BATCH, timeoutTicks = 400)
    public static void leftoverSteamDoesNotBlockTurbineTest(GameTestHelper helper) {
        var turbine = placeSmall(helper, GTValues.MV);
        turbine.importFluids.fill(GTMaterials.Steam.getFluid(100), FluidAction.EXECUTE);
        helper.runAfterDelay(100, () -> helper.assertTrue(
                turbine.importFluids.getFluidInTank(0).getAmount() == 100, "Turbine lost its steam too early"));
        helper.runAfterDelay(280, () -> {
            helper.assertTrue(turbine.importFluids.fill(GTMaterials.HighPressureSteam.getFluid(100),
                    FluidAction.EXECUTE) == 100, "Old steam still blocks the turbine");
            helper.succeed();
        });
    }

    //////////////////////////////////////
    // ********* Cascade *********//
    //////////////////////////////////////

    private static GTRecipe getRecipe(GameTestHelper helper, String id) {
        return (GTRecipe) helper.getLevel().getRecipeManager().byKey(GTCEu.id(id)).orElseThrow(
                () -> new IllegalStateException("No recipe " + id));
    }

    /** Energy of a recipe, plus the energy which an ordinary turbine gets out of the steam it gives back */
    private static double getEnergy(GTRecipe recipe) {
        double energy = recipe.getOutputEUt().getTotalEU() * recipe.duration;
        for (var content : recipe.getOutputContents(FluidRecipeCapability.CAP)) {
            FluidStack output = FluidRecipeCapability.CAP.of(content.content()).getStacks()[0];
            SteamGrade grade = SteamGrade.of(output);
            if (grade != null) energy += output.getAmount() * grade.getDensity() * 0.5;
        }
        return energy;
    }

    @GameTest(template = "empty_5x5", batch = BATCH)
    public static void cascadeGivesAQuarterMoreEnergyTest(GameTestHelper helper) {
        double ordinary = getEnergy(getRecipe(helper, "steam_turbine/steam"));
        double single = getEnergy(getRecipe(helper, "steam_turbine/high_pressure_steam"));
        double cascade = getEnergy(getRecipe(helper, "steam_turbine_cascade/high_pressure_steam"));
        helper.assertTrue(ordinary == 320 && single == 320, "Grades should hold the same energy");
        helper.assertTrue(cascade == single * 1.25, "Expected 400 EU from a cascade, got " + cascade);

        double superheated = getEnergy(getRecipe(helper, "steam_turbine/superheated_steam"));
        double superheatedCascade = getEnergy(getRecipe(helper, "steam_turbine_cascade/superheated_steam"));
        helper.assertTrue(superheated == 320 * 1.2, "Expected 384 EU, got " + superheated);
        helper.assertTrue(superheatedCascade > superheated, "A cascade isn't worth it for superheated steam");
        helper.succeed();
    }

    private static final BlockPos STEAM_IN = new BlockPos(2, 2, 2);
    private static final BlockPos OUT_A = new BlockPos(2, 3, 1);
    private static final BlockPos OUT_B = new BlockPos(3, 3, 1);

    private static LargeTurbineMachine placeLargeTurbine(GameTestHelper helper) {
        // the controller isn't in the middle, so try both sides
        for (int x = 2; x <= 3; x++) {
            for (BlockPos pos : BlockPos.betweenClosed(1, 1, 0, 4, 3, 2)) {
                helper.setBlock(pos, GTBlocks.CASING_STEEL_TURBINE.get());
            }
            helper.setBlock(new BlockPos(2, 2, 1), GTBlocks.CASING_STEEL_GEARBOX.get());
            helper.setBlock(new BlockPos(3, 2, 1), GTBlocks.CASING_STEEL_GEARBOX.get());
            RotorHolderPartMachine holder = place(helper, new BlockPos(1, 2, 1),
                    GTMachines.ROTOR_HOLDER[GTValues.HV].getBlock(), Direction.WEST);
            place(helper, new BlockPos(4, 2, 1), GTMachines.ENERGY_OUTPUT_HATCH[GTValues.HV].getBlock(),
                    Direction.EAST);
            place(helper, STEAM_IN, GTMachines.FLUID_IMPORT_HATCH[GTValues.HV].getBlock(), Direction.SOUTH);
            place(helper, new BlockPos(3, 2, 2), GTMachines.AUTO_MAINTENANCE_HATCH.getBlock(), Direction.SOUTH);
            place(helper, OUT_A, GTMachines.FLUID_EXPORT_HATCH[GTValues.HV].getBlock(), Direction.UP);
            place(helper, OUT_B, GTMachines.FLUID_EXPORT_HATCH[GTValues.HV].getBlock(), Direction.UP);
            LargeTurbineMachine turbine = place(helper, new BlockPos(x, 2, 0),
                    GTMultiMachines.LARGE_STEAM_TURBINE.getBlock(), Direction.NORTH);
            turbine.checkAndFormStructure();
            if (!turbine.isFormed() && x == 2) continue;
            TestUtils.formMultiblock(helper, turbine);

            ItemStack rotor = GTItems.TURBINE_ROTOR.asStack();
            TurbineRotorBehaviour.getBehaviour(rotor).setPartMaterial(rotor, GTMaterials.Titanium);
            holder.inventory.storage.setStackInSlot(0, rotor);
            holder.setRotorSpeed(holder.getMaxRotorHolderSpeed());
            return turbine;
        }
        throw new IllegalStateException();
    }

    private static int count(GameTestHelper helper, Fluid fluid) {
        int amount = 0;
        for (BlockPos pos : new BlockPos[] { STEAM_IN, OUT_A, OUT_B }) {
            FluidStack stack = ((FluidHatchPartMachine) helper.getBlockEntity(pos)).tank.getFluidInTank(0);
            if (stack.getFluid() == fluid) amount += stack.getAmount();
        }
        return amount;
    }

    private static void setCascade(GameTestHelper helper, LargeTurbineMachine turbine) {
        turbine.cycleActiveRecipeType();
        helper.assertTrue(turbine.getRecipeType() == GTRecipeTypes.STEAM_TURBINE_CASCADE_FUELS,
                "Turbine has no cascade mode");
    }

    @GameTest(template = "empty_5x5", batch = BATCH, timeoutTicks = 200)
    public static void cascadeGivesSteamBackTest(GameTestHelper helper) {
        LargeTurbineMachine turbine = placeLargeTurbine(helper);
        setCascade(helper, turbine);
        ((FluidHatchPartMachine) helper.getBlockEntity(STEAM_IN)).tank.setFluidInTank(0,
                GTMaterials.HighPressureSteam.getFluid(1600));
        helper.runAfterDelay(120, () -> {
            helper.assertTrue(count(helper, GTMaterials.HighPressureSteam.getFluid()) == 0, "Turbine doesn't run: " +
                    turbine.getRecipeLogic().getStatus());
            helper.assertTrue(count(helper, GTMaterials.Steam.getFluid()) == 4800,
                    "Expected 4800 mB of steam, got " + count(helper, GTMaterials.Steam.getFluid()));
            helper.assertTrue(count(helper, GTMaterials.DistilledWater.getFluid()) == 10,
                    "Expected 10 mB of water, got " + count(helper, GTMaterials.DistilledWater.getFluid()));
            helper.succeed();
        });
    }

    @GameTest(template = "empty_5x5", batch = BATCH, timeoutTicks = 200)
    public static void blockedCascadeStopsTest(GameTestHelper helper) {
        LargeTurbineMachine turbine = placeLargeTurbine(helper);
        setCascade(helper, turbine);
        var steamOut = ((FluidHatchPartMachine) helper.getBlockEntity(OUT_A)).tank;
        steamOut.setFluidInTank(0, GTMaterials.Steam.getFluid(steamOut.getTankCapacity(0)));
        ((FluidHatchPartMachine) helper.getBlockEntity(OUT_B)).tank.setFluidInTank(0,
                GTMaterials.DistilledWater.getFluid(1));
        ((FluidHatchPartMachine) helper.getBlockEntity(STEAM_IN)).tank.setFluidInTank(0,
                GTMaterials.HighPressureSteam.getFluid(1600));
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(count(helper, GTMaterials.HighPressureSteam.getFluid()) == 1600,
                    "Cascade runs although nobody takes its steam");
            helper.succeed();
        });
    }

    //////////////////////////////////////
    // ***** Steam multiblocks *****//
    //////////////////////////////////////

    private static SteamParallelMultiblockMachine placeGrinder(GameTestHelper helper, SteamGrade grade) {
        for (BlockPos pos : BlockPos.betweenClosed(0, 1, 0, 2, 3, 2)) {
            helper.setBlock(pos, GTBlocks.CASING_BRONZE_BRICKS.get());
        }
        helper.destroyBlock(new BlockPos(1, 2, 1));
        FluidHatchPartMachine hatch = place(helper, new BlockPos(0, 2, 1),
                (grade == SteamGrade.LOW ? GTMachines.STEAM_HATCH : GTMachines.HIGH_PRESSURE_STEAM_HATCH).getBlock(),
                Direction.WEST);
        SteamItemBusPartMachine input = place(helper, new BlockPos(2, 2, 1), GTMachines.STEAM_IMPORT_BUS.getBlock(),
                Direction.EAST);
        place(helper, new BlockPos(1, 2, 2), GTMachines.STEAM_EXPORT_BUS.getBlock(), Direction.SOUTH);
        SteamParallelMultiblockMachine grinder = place(helper, new BlockPos(1, 2, 0),
                GTMultiMachines.STEAM_GRINDER.getBlock(), Direction.NORTH);
        TestUtils.formMultiblock(helper, (MultiblockControllerMachine) grinder);
        hatch.tank.setFluidInTank(0, grade.getFluid(32000));
        input.getInventory().storage.setStackInSlot(0, new ItemStack(Items.COBBLESTONE, 64));
        return grinder;
    }

    @GameTest(template = "empty_5x5", batch = BATCH, timeoutTicks = 200)
    public static void denseSteamMakesMultiblocksFasterTest(GameTestHelper helper) {
        var slow = placeGrinder(helper, SteamGrade.LOW);
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(slow.getRecipeLogic().isWorking(), "Grinder doesn't run on ordinary steam");
            int slowDuration = slow.getRecipeLogic().getDuration();
            var fast = placeGrinder(helper, SteamGrade.HIGH);
            helper.runAfterDelay(20, () -> {
                helper.assertTrue(fast.getSteamGrade() == SteamGrade.HIGH && fast.getConversionRate() == 0.5,
                        "Grinder didn't notice the high pressure hatch");
                helper.assertTrue(fast.getRecipeLogic().isWorking(), "Grinder doesn't run on high pressure steam");
                int fastDuration = fast.getRecipeLogic().getDuration();
                helper.assertTrue(Math.abs(fastDuration * 1.5 - slowDuration) <= 2,
                        "Expected %s to be 1.5 times faster than %s".formatted(fastDuration, slowDuration));
                helper.succeed();
            });
        });
    }
}
