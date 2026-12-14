package com.gregtechceu.gtceu.radiation;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.misc.LockableFluidTank;
import com.gregtechceu.gtceu.common.blockentity.FluidPipeBlockEntity;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.machines.GTMultiMachines;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.steam.HeatExchangerMachine;
import com.gregtechceu.gtceu.gametest.util.TestUtils;
import com.gregtechceu.gtceu.radiation.reactor.FastReactorMachine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import lombok.experimental.ExtensionMethod;

/** The heat exchanger, and the radiation of the fluids that go through it. */
@PrefixGameTestTemplate(false)
@GameTestHolder(GTCEu.MOD_ID)
@ExtensionMethod(TestUtils.class)
public class HeatExchangerTest {

    private static BlockPos skyPos(GameTestHelper helper) {
        return helper.absolutePos(BlockPos.ZERO).atY(250);
    }

    private static FluidHatchPartMachine hatch(GameTestHelper helper, BlockPos pos, boolean input) {
        return (FluidHatchPartMachine) ReactorTest.setMachine(helper, pos,
                (input ? GTMachines.FLUID_IMPORT_HATCH : GTMachines.FLUID_EXPORT_HATCH)[GTValues.EV]);
    }

    private static int getAmount(FluidHatchPartMachine hatch) {
        return hatch.tank.getFluidInTank(0).getAmount();
    }

    /** The controller is at {@code pos} and faces south. */
    private static HeatExchangerMachine build(GameTestHelper helper, BlockPos pos) {
        for (int x = -1; x <= 1; x++) {
            for (int y = -1; y <= 1; y++) {
                for (int z = 0; z < 4; z++) {
                    boolean inside = x == 0 && y == 0 && z > 0 && z < 3;
                    helper.getLevel().setBlockAndUpdate(pos.offset(x, y, -z),
                            (inside ? GTBlocks.CASING_STEEL_PIPE : GTBlocks.CASING_STAINLESS_CLEAN).getDefaultState());
                }
            }
        }
        HeatExchangerMachine machine = (HeatExchangerMachine) ReactorTest.setMachine(helper, pos, GTMultiMachines.HEAT_EXCHANGER);
        machine.setFrontFacing(Direction.SOUTH);
        return machine;
    }

    private static void remove(ServerLevel level, BlockPos pos) {
        ReactorTest.clear(level, pos.offset(-1, -1, -3), pos.offset(1, 1, 0));
    }

    @GameTest(template = "empty", batch = "heat_exchanger", timeoutTicks = 300)
    public static void heatExchangerSodiumTest(GameTestHelper helper) {
        BlockPos pos = skyPos(helper);
        HeatExchangerMachine machine = build(helper, pos);
        var hot = hatch(helper, pos.east(), true);
        var water = hatch(helper, pos.west(), true);
        var cold = hatch(helper, pos.above(), false);
        var steam = hatch(helper, pos.below(), false);
        hot.tank.setFluidInTank(0, GTMaterials.RadioactiveSodium.getFluid(2_000));
        water.tank.setFluidInTank(0, GTMaterials.Water.getFluid(10_000));

        helper.startSequence()
                .thenExecuteAfter(5, () -> helper.formMultiblock(machine))
                .thenWaitUntil(() -> helper.assertTrue(getAmount(hot) == 0, "All hot sodium should be used"))
                .thenExecuteAfter(10, () -> {
                    // the hatches take any fluid, so it doesn't matter which one has which
                    boolean sodiumFirst = cold.tank.getFluidInTank(0).getFluid() == GTMaterials.Sodium.getFluid();
                    int sodium = getAmount(sodiumFirst ? cold : steam), boiled = getAmount(sodiumFirst ? steam : cold);
                    int usedWater = 10_000 - getAmount(water);
                    remove(helper.getLevel(), pos);
                    helper.assertTrue(sodium == 2_000, "All sodium should come out again, but there is " + sodium);
                    // 16 EU per mB of sodium, 2 mB of steam per EU
                    helper.assertTrue(boiled == 64_000, "There should be 64 000 mB of steam, not " + boiled);
                    helper.assertTrue(usedWater == 400, "It should use 400 mB of water, not " + usedWater);
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", batch = "heat_exchanger_lava", timeoutTicks = 300)
    public static void heatExchangerLavaTest(GameTestHelper helper) {
        BlockPos pos = skyPos(helper);
        HeatExchangerMachine machine = build(helper, pos);
        var lava = hatch(helper, pos.east(), true);
        var water = hatch(helper, pos.west(), true);
        var steam = hatch(helper, pos.above(), false);
        ReactorTest.setMachine(helper, pos.below(), GTMachines.ITEM_EXPORT_BUS[GTValues.EV]);
        lava.tank.setFluidInTank(0, new FluidStack(Fluids.LAVA, 400));
        water.tank.setFluidInTank(0, GTMaterials.DistilledWater.getFluid(10_000));

        helper.startSequence()
                .thenExecuteAfter(5, () -> helper.formMultiblock(machine))
                .thenWaitUntil(() -> helper.assertTrue(getAmount(lava) == 0, "All lava should be used"))
                .thenExecuteAfter(10, () -> {
                    int boiled = getAmount(steam);
                    remove(helper.getLevel(), pos);
                    helper.assertTrue(boiled == 60_000, "There should be 60 000 mB of steam, not " + boiled);
                })
                .thenSucceed();
    }

    /** The whole loop: the reactor heats sodium, pipes bring it to the exchanger, and the clean sodium comes back. */
    @GameTest(template = "empty", batch = "sodium_loop", timeoutTicks = 4_000)
    public static void sodiumLoopTest(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = skyPos(helper), exchangerPos = pos.east(5);
        FastReactorMachine reactor = ReactorTest.build(helper, pos);
        HeatExchangerMachine exchanger = build(helper, exchangerPos);

        // from west to east: reactor, one pipe, exchanger
        var reactorOut = hatch(helper, pos.offset(2, 0, -1), false);
        var reactorIn = hatch(helper, pos.offset(2, 0, -3), true);
        reactorOut.setFrontFacing(Direction.EAST);
        reactorIn.setFrontFacing(Direction.EAST);
        var exchangerIn = hatch(helper, pos.offset(4, 0, -1), true);
        var exchangerOut = hatch(helper, pos.offset(4, 0, -3), false);
        exchangerIn.setFrontFacing(Direction.WEST);
        exchangerOut.setFrontFacing(Direction.WEST);
        var pipeBlock = ChemicalHelper.getBlock(TagPrefix.pipeLargeFluid, GTMaterials.StainlessSteel)
                .defaultBlockState();
        for (int z = -3; z <= -1; z += 2) {
            level.setBlockAndUpdate(pos.offset(3, 0, z), pipeBlock);
            var pipe = (FluidPipeBlockEntity) level.getBlockEntity(pos.offset(3, 0, z));
            pipe.setConnection(Direction.EAST, true, false);
            pipe.setConnection(Direction.WEST, true, false);
        }
        var water = hatch(helper, exchangerPos.east().north(), true);
        var steam = hatch(helper, exchangerPos.above().north(), false);
        // otherwise the steam could go into the pipe back to the reactor
        ((LockableFluidTank) exchangerOut.tank).setLocked(true, GTMaterials.Sodium.getFluid(1));
        water.tank.setFluidInTank(0, GTMaterials.Water.getFluid(60_000));
        int sodium = 2_000;
        reactorIn.tank.setFluidInTank(0, GTMaterials.Sodium.getFluid(sodium));

        var core = reactor.getInventory().storage;
        for (int cell : new int[] { 7, 11, 12, 17 }) {
            core.setStackInSlot(cell, RadiationContent.PLUTONIUM_ASSEMBLY.asStack());
        }
        core.setStackInSlot(13, RadiationContent.SODIUM_CHANNEL.asStack());

        helper.startSequence()
                .thenExecuteAfter(5, () -> {
                    ReactorTest.form(helper, reactor);
                    ReactorTest.form(helper, exchanger);
                    reactor.setWorkingEnabled(true);
                })
                // 64 000 mB of steam is what all sodium could make if it went around only once
                .thenWaitUntil(() -> {
                    helper.assertTrue(getAmount(steam) >= 120_000, "There are only " + getAmount(steam) +
                            " mB of steam, the core has " + reactor.getHighestTemperature() + " °C");
                })
                .thenExecute(() -> {
                    int left = 0;
                    for (var tank : new FluidHatchPartMachine[] { reactorIn, reactorOut, exchangerIn, exchangerOut }) {
                        left += getAmount(tank);
                    }
                    for (int z = -3; z <= -1; z += 2) {
                        left += ((FluidPipeBlockEntity) level.getBlockEntity(pos.offset(3, 0, z)))
                                .getContainedFluids()[0].getAmount();
                    }
                    core.clear();
                    remove(level, exchangerPos);
                    ReactorTest.clear(level, pos.offset(-3, -1, -4), pos.offset(3, 4, 0));
                    helper.assertTrue(left >= sodium - 500 && left <= sodium,
                            "All sodium should still be in the loop, except what is boiling water, but " + left);
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", batch = "radioactive_fluids")
    public static void radioactiveFluidTest(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = skyPos(helper), pipePos = pos.above(3);
        var tank = hatch(helper, pos, true);
        tank.tank.setFluidInTank(0, GTMaterials.Sodium.getFluid(50_000));
        double clean = RadiationContainers.getStrength(tank);
        tank.tank.setFluidInTank(0, GTMaterials.RadioactiveSodium.getFluid(50_000));
        double radioactive = RadiationContainers.getStrength(tank);

        level.setBlockAndUpdate(pipePos, ChemicalHelper.getBlock(TagPrefix.pipeNormalFluid, GTMaterials.StainlessSteel)
                .defaultBlockState());
        FluidPipeBlockEntity pipe = (FluidPipeBlockEntity) level.getBlockEntity(pipePos);
        int inPipe = pipe.getFluidTanks()[0].fill(GTMaterials.RadioactiveSodium.getFluid(1_000), FluidAction.EXECUTE);
        double pipeStrength = RadiationContainers.getStrength(pipe);

        ReactorTest.clear(level, pos, pipePos);

        helper.assertTrue(clean == 0, "Clean sodium shouldn't radiate, but has " + clean);
        // 10 mSv/h per bucket, rounded up by at most 25%
        helper.assertTrue(radioactive >= 500 && radioactive <= 625, "The tank should have 500, has " + radioactive);
        helper.assertTrue(pipeStrength >= inPipe / 100.0 && pipeStrength <= inPipe / 80.0,
                "The pipe with " + inPipe + " mB has " + pipeStrength);

        ItemStack bucket = new ItemStack(GTMaterials.RadioactiveSodium.getFluid().getBucket());
        helper.assertFalse(bucket.isEmpty(), "There should be a bucket for it");
        helper.assertTrue(Math.abs(RadioactiveMaterials.getStrength(bucket) - 10) < 0.01,
                "A bucket should have 10, has " + RadioactiveMaterials.getStrength(bucket));
        helper.assertTrue(RadioactiveMaterials.getStrength(new ItemStack(GTMaterials.Water.getFluid().getBucket())) == 0,
                "Water shouldn't radiate");
        helper.succeed();
    }
}
