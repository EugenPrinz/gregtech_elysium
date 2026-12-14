package com.gregtechceu.gtceu.common.pipelike;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.common.blockentity.FluidPipeBlockEntity;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.pipelike.fluidpipe.LevelFluidPipeNet;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import static com.gregtechceu.gtceu.api.data.tag.TagPrefix.*;

@GameTestHolder(GTCEu.MOD_ID)
@PrefixGameTestTemplate(false)
public class FluidPipePressureTest {

    private static final String BATCH = "pipePressure";
    /** A pipe updates every 5 ticks at a random offset, so the moment of an accident is only known roughly */
    private static final int MARGIN = 2 * FluidPipeBlockEntity.FREQUENCY;

    private static FluidPipeBlockEntity placePipe(GameTestHelper helper, BlockPos pos, TagPrefix size,
                                                  Material material) {
        helper.setBlock(pos, Block.byItem(ChemicalHelper.get(size, material).getItem()));
        if (helper.getBlockEntity(pos) instanceof FluidPipeBlockEntity pipe) return pipe;
        helper.fail("Expected a fluid pipe", pos);
        throw new IllegalStateException();
    }

    private static FluidPipeBlockEntity[] placeLine(GameTestHelper helper, int length, TagPrefix size,
                                                    Material material) {
        FluidPipeBlockEntity[] line = new FluidPipeBlockEntity[length];
        for (int i = 0; i < length; i++) {
            line[i] = placePipe(helper, new BlockPos(i, 2, 1), size, material);
            if (i > 0) line[i - 1].setConnection(Direction.EAST, true, false);
        }
        return line;
    }

    private static void fill(GameTestHelper helper, FluidPipeBlockEntity pipe, FluidStack stack) {
        helper.assertTrue(pipe.getTankList(Direction.UP).fill(stack, FluidAction.EXECUTE) > 0, "Pipe didn't accept " +
                stack.getDisplayName().getString());
    }

    private static void fillToTheTop(GameTestHelper helper, FluidPipeBlockEntity pipe, Material fluid) {
        fill(helper, pipe, fluid.getFluid(pipe.getCapacityPerTank()));
    }

    private static boolean isIntact(FluidPipeBlockEntity pipe) {
        return !pipe.isRemoved();
    }

    private static void assertLimit(GameTestHelper helper, TagPrefix size, Material material, float expected) {
        float actual = placePipe(helper, new BlockPos(1, 2, 1), size, material).getNodeData().getMaxPressure();
        helper.assertTrue(actual == expected, "Expected %s %s to hold %s bar, got %s"
                .formatted(material.getName(), size.name, expected, actual));
    }

    @GameTest(template = "empty_5x5", batch = BATCH)
    public static void widePipesHoldLessPressureTest(GameTestHelper helper) {
        assertLimit(helper, pipeTinyFluid, GTMaterials.Steel, 120);
        assertLimit(helper, pipeSmallFluid, GTMaterials.Steel, 90);
        assertLimit(helper, pipeNormalFluid, GTMaterials.Steel, 60);
        assertLimit(helper, pipeLargeFluid, GTMaterials.Steel, 45);
        assertLimit(helper, pipeHugeFluid, GTMaterials.Steel, 30);
        assertLimit(helper, pipeQuadrupleFluid, GTMaterials.Steel, 90);
        assertLimit(helper, pipeNormalFluid, GTMaterials.Copper, 10);
        assertLimit(helper, pipeLargeFluid, GTMaterials.Bronze, 12);
        helper.succeed();
    }

    // Steam at rest is dangerous too, so a full pipe without any flow has to survive for longer than a burst takes
    @GameTest(template = "empty_5x5", batch = BATCH, timeoutTicks = 500)
    public static void suitablePipesHoldSteamTest(GameTestHelper helper) {
        FluidPipeBlockEntity copper = placePipe(helper, new BlockPos(0, 2, 0), pipeNormalFluid, GTMaterials.Copper);
        FluidPipeBlockEntity bronze = placePipe(helper, new BlockPos(2, 2, 0), pipeLargeFluid, GTMaterials.Bronze);
        FluidPipeBlockEntity steel = placePipe(helper, new BlockPos(0, 2, 2), pipeLargeFluid, GTMaterials.Steel);
        fillToTheTop(helper, copper, GTMaterials.Steam);
        fillToTheTop(helper, bronze, GTMaterials.Steam);
        fillToTheTop(helper, steel, GTMaterials.HighPressureSteam);
        helper.runAfterDelay(FluidPipeBlockEntity.BURST_TICKS + 3 * MARGIN, () -> {
            for (FluidPipeBlockEntity pipe : new FluidPipeBlockEntity[] { copper, bronze, steel }) {
                helper.assertTrue(isIntact(pipe) && pipe.getPressureStress() == 0, "Pipe was damaged by its steam");
                helper.assertTrue(pipe.getFluidTanks()[0].getFluidAmount() == pipe.getCapacityPerTank(),
                        "Pipe lost steam");
            }
            helper.succeed();
        });
    }

    @GameTest(template = "empty_5x5", batch = BATCH, timeoutTicks = 500)
    public static void slightOverpressureBurstsSlowlyTest(GameTestHelper helper) {
        FluidPipeBlockEntity pipe = placePipe(helper, new BlockPos(1, 2, 1), pipeLargeFluid, GTMaterials.Copper);
        fillToTheTop(helper, pipe, GTMaterials.Steam);
        // the first half is only a warning
        helper.runAfterDelay(FluidPipeBlockEntity.BURST_TICKS / 2 - MARGIN, () -> {
            helper.assertTrue(pipe.getPressureStress() > 0.3f, "Pipe isn't under stress");
            helper.assertTrue(pipe.getFluidTanks()[0].getFluidAmount() == pipe.getCapacityPerTank(),
                    "Pipe leaks before the warning is over");
        });
        helper.runAfterDelay(FluidPipeBlockEntity.BURST_TICKS - MARGIN, () -> {
            helper.assertTrue(isIntact(pipe), "Pipe burst too early");
            helper.assertTrue(pipe.getFluidTanks()[0].getFluidAmount() < pipe.getCapacityPerTank(),
                    "Pipe doesn't leak");
        });
        helper.runAfterDelay(FluidPipeBlockEntity.BURST_TICKS + MARGIN, () -> {
            helper.assertFalse(isIntact(pipe), "Pipe didn't burst");
            helper.succeed();
        });
    }

    // A new steel boiler on an old bronze line: there is a warning, and only one pipe is lost
    @GameTest(template = "empty_5x5", batch = BATCH, timeoutTicks = 400)
    public static void onlyOnePipeOfLineBurstsTest(GameTestHelper helper) {
        FluidPipeBlockEntity[] line = placeLine(helper, 5, pipeNormalFluid, GTMaterials.Bronze);
        for (FluidPipeBlockEntity pipe : line) {
            fillToTheTop(helper, pipe, GTMaterials.HighPressureSteam);
        }
        helper.runAfterDelay(FluidPipeBlockEntity.HEAVY_BURST_TICKS - MARGIN, () -> {
            for (FluidPipeBlockEntity pipe : line) {
                helper.assertTrue(isIntact(pipe), "Pipe burst without a long enough warning");
            }
        });
        // long enough for a second accident if any steam was left
        helper.runAfterDelay(3 * FluidPipeBlockEntity.HEAVY_BURST_TICKS, () -> {
            int intact = 0;
            for (FluidPipeBlockEntity pipe : line) {
                if (!isIntact(pipe)) continue;
                intact++;
                helper.assertTrue(pipe.getFluidTanks()[0].isEmpty(), "Line kept its steam after the accident");
            }
            helper.assertTrue(intact == line.length - 1, "Expected exactly one lost pipe, %s of %s are left"
                    .formatted(intact, line.length));
            helper.succeed();
        });
    }

    @GameTest(template = "empty_5x5", batch = BATCH, timeoutTicks = 300)
    public static void weakFlowIsDangerousTooTest(GameTestHelper helper) {
        FluidPipeBlockEntity pipe = placePipe(helper, new BlockPos(1, 2, 1), pipeNormalFluid, GTMaterials.Bronze);
        // the pipe is filled for a moment and empties again, as with a small boiler and a hungry machine
        helper.onEachTick(() -> {
            if (!isIntact(pipe)) return;
            if (helper.getTick() % 10 == 0) {
                pipe.getTankList(Direction.UP).fill(GTMaterials.HighPressureSteam.getFluid(3), FluidAction.EXECUTE);
            } else if (helper.getTick() % 10 == 5) {
                pipe.getFluidTanks()[0].setFluid(FluidStack.EMPTY);
            }
        });
        helper.runAfterDelay(FluidPipeBlockEntity.HEAVY_BURST_TICKS + 3 * MARGIN, () -> {
            helper.assertFalse(isIntact(pipe), "Pipe with a weak flow didn't burst");
            helper.succeed();
        });
    }

    @GameTest(template = "empty_5x5", batch = BATCH, timeoutTicks = 300)
    public static void pipeRecoversTest(GameTestHelper helper) {
        FluidPipeBlockEntity[] line = placeLine(helper, 4, pipeNormalFluid, GTMaterials.Bronze);
        for (FluidPipeBlockEntity pipe : line) {
            fillToTheTop(helper, pipe, GTMaterials.HighPressureSteam);
        }
        helper.runAfterDelay(FluidPipeBlockEntity.HEAVY_BURST_TICKS / 2, () -> {
            helper.assertTrue(line[0].getPressureStress() > 0, "Pipe isn't under stress");
            // this is what the plunger does
            var net = LevelFluidPipeNet.getOrCreate(helper.getLevel()).getNetFromPos(line[0].getBlockPos());
            helper.assertTrue(net.ventFluid(GTMaterials.HighPressureSteam.getFluid()), "Nothing was vented");
            fillToTheTop(helper, line[0], GTMaterials.Steam);
        });
        helper.runAfterDelay(FluidPipeBlockEntity.HEAVY_BURST_TICKS * 2, () -> {
            for (FluidPipeBlockEntity pipe : line) {
                helper.assertTrue(isIntact(pipe) && pipe.getPressureStress() == 0, "Pipe didn't recover");
            }
            helper.succeed();
        });
    }

    @GameTest(template = "empty_5x5", batch = BATCH, timeoutTicks = 300)
    public static void fluidsWithoutPressureAreSafeTest(GameTestHelper helper) {
        FluidPipeBlockEntity water = placePipe(helper, new BlockPos(0, 2, 0), pipeHugeFluid, GTMaterials.Copper);
        FluidPipeBlockEntity gas = placePipe(helper, new BlockPos(2, 2, 0), pipeHugeFluid, GTMaterials.Lead);
        fill(helper, water, new FluidStack(Fluids.WATER, 1000));
        fillToTheTop(helper, gas, GTMaterials.Methane);
        helper.runAfterDelay(50, () -> {
            helper.assertTrue(isIntact(water) && water.getPressureStress() == 0, "Water damaged a pipe");
            helper.assertTrue(isIntact(gas) && gas.getPressureStress() == 0, "Methane damaged a pipe");
            helper.succeed();
        });
    }
}
