package com.gregtechceu.gtceu.common.machine.steam;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.block.property.GTBlockStateProperties;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.fluids.SteamGrade;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.multiblock.pattern.BlockPattern;
import com.gregtechceu.gtceu.api.multiblock.util.RelativeDirection;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.machines.GTMultiMachines;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.SteamHatchPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.steam.SteamHammerMachine;
import com.gregtechceu.gtceu.gametest.util.TestUtils;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(GTCEu.MOD_ID)
@PrefixGameTestTemplate(false)
public class SteamHammerTest {

    private static final String BATCH = "steamHammer", TEMPLATE = "empty_14x21x19";
    private static final BlockPos CONTROLLER = new BlockPos(6, 2, 11);

    private record Hammer(GameTestHelper helper, SteamHammerMachine machine, ItemBusPartMachine input,
                          ItemBusPartMachine output, SteamHatchPartMachine hatch) {

        void setSteam(int amount) {
            hatch.tank.getStorages()[0].setFluid(SteamGrade.HIGH.getFluid(amount));
        }

        int getSteam() {
            return hatch.tank.getStorages()[0].getFluidAmount() + machine.getReceiverSteam();
        }

        void insert(TagPrefix prefix, int amount) {
            input.getInventory().storage.setStackInSlot(0, ChemicalHelper.get(prefix, GTMaterials.Iron, amount));
        }

        void assertOutput(TagPrefix prefix, int amount) {
            ItemStack stack = output.getInventory().storage.getStackInSlot(0);
            ItemStack expected = amount == 0 ? ItemStack.EMPTY :
                    ChemicalHelper.get(prefix, GTMaterials.Iron, amount);
            helper.assertTrue(ItemStack.matches(stack, expected), "Expected %s, got %s".formatted(expected, stack));
        }

        BlockPos head() {
            return CONTROLLER.offset(machine.getHeadPos().subtract(machine.getBlockPos()));
        }
    }

    private static BlockState getBlock(char c) {
        return (switch (c) {
            case 'R', 'G' -> Blocks.STONE_BRICKS;
            case 'K' -> Blocks.BRICKS;
            case 'S', 'A' -> GTBlocks.CASING_STEEL_SOLID.get();
            case 'B', 'H' -> GTBlocks.CASING_BRONZE_BRICKS.get();
            case 'P' -> GTBlocks.CASING_BRONZE_PIPE.get();
            case 'F' -> ChemicalHelper.getBlock(TagPrefix.frameGt, GTMaterials.Steel);
            case 'X' -> GTBlocks.STEAM_HAMMER_HEAD.get();
            case 'L' -> Blocks.WATER;
            default -> Blocks.AIR;
        }).defaultBlockState();
    }

    private static Hammer place(GameTestHelper helper, MachineDefinition steamHatch) {
        helper.setBlock(CONTROLLER, GTMultiMachines.STEAM_HAMMER.getBlock());
        var machine = (SteamHammerMachine) helper.getBlockEntity(CONTROLLER);
        machine.setFrontFacing(Direction.NORTH);
        var slices = ((BlockPattern) machine.getSubstructurePattern("main")).getSlices();
        int slice0 = 0, row0 = 0, column0 = 0;
        for (int s = 0; s < slices.length; s++) {
            int[] center = slices[s].firstInstanceOf('Q');
            if (center != null) {
                slice0 = s;
                row0 = center[0];
                column0 = center[1];
            }
        }
        Direction right = RelativeDirection.RIGHT.getRelativeFacing(Direction.NORTH, machine.getUpwardsFacing(), false);
        BlockPos input = null, output = null, hatch = null;
        for (int s = 0; s < slices.length; s++) {
            char[][] rows = slices[s].getPattern();
            for (int row = 0; row < rows.length; row++) {
                for (int column = 0; column < rows[row].length; column++) {
                    char c = rows[row][column];
                    if (c == 'Q' || c == ' ' || c == '#') continue;
                    BlockPos pos = CONTROLLER.relative(Direction.NORTH, s - slice0).above(row - row0)
                            .relative(right, column - column0);
                    helper.getLevel().setBlock(helper.absolutePos(pos), getBlock(c), Block.UPDATE_CLIENTS);
                    if (c == 'R' && input == null) input = pos;
                    else if (c == 'R') output = pos;
                    else if (c == 'H') hatch = pos;
                }
            }
        }
        helper.setBlock(input, GTMachines.STEAM_IMPORT_BUS.getBlock());
        helper.setBlock(output, GTMachines.STEAM_EXPORT_BUS.getBlock());
        helper.setBlock(hatch, steamHatch.getBlock());
        machine.checkAndFormStructure();
        return new Hammer(helper, machine, (ItemBusPartMachine) helper.getBlockEntity(input),
                (ItemBusPartMachine) helper.getBlockEntity(output),
                (SteamHatchPartMachine) helper.getBlockEntity(hatch));
    }

    private static Hammer placeFormed(GameTestHelper helper) {
        Hammer hammer = place(helper, GTMachines.HIGH_PRESSURE_STEAM_HATCH);
        TestUtils.formMultiblock(helper, hammer.machine);
        return hammer;
    }

    private static void assertHeadHidden(GameTestHelper helper, BlockPos pos, boolean hidden) {
        BlockState state = helper.getBlockState(pos);
        helper.assertTrue(state.is(GTBlocks.STEAM_HAMMER_HEAD.get()), "Expected the head, got " + state);
        helper.assertTrue(state.getValue(GTBlockStateProperties.ACTIVE) == hidden, "Wrong state of the head");
    }

    @GameTest(template = TEMPLATE, batch = BATCH)
    public static void headIsHiddenWhileFormedTest(GameTestHelper helper) {
        Hammer hammer = placeFormed(helper);
        BlockPos head = hammer.head();
        helper.runAfterDelay(5, () -> {
            assertHeadHidden(helper, head, true);
            assertHeadHidden(helper, head.offset(1, 1, -1), true);
            // turned controller: the head is no longer behind it
            hammer.machine.setFrontFacing(Direction.SOUTH);
        });
        helper.runAfterDelay(10, () -> {
            helper.assertFalse(hammer.machine.isFormed(), "Hammer is still formed");
            assertHeadHidden(helper, head, false);
            assertHeadHidden(helper, head.offset(1, 1, -1), false);
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE, batch = BATCH)
    public static void lowPressureHatchIsRefusedTest(GameTestHelper helper) {
        Hammer hammer = place(helper, GTMachines.STEAM_HATCH);
        helper.assertFalse(hammer.machine.isFormed(), "Hammer accepted a hatch for low pressure steam");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = BATCH, timeoutTicks = 200)
    public static void forgesPlatesWithoutLossTest(GameTestHelper helper) {
        Hammer hammer = placeFormed(helper);
        hammer.setSteam(10000);
        hammer.insert(TagPrefix.ingot, 8);
        helper.runAfterDelay(60, () -> hammer.assertOutput(TagPrefix.plate, 0));
        helper.runAfterDelay(120, () -> {
            hammer.assertOutput(TagPrefix.plate, 8);
            helper.assertTrue(hammer.getSteam() == 9000, "Two blows must take 1000 mB, left " + hammer.getSteam());
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE, batch = BATCH, timeoutTicks = 400)
    public static void waitsForSteamBetweenBlowsTest(GameTestHelper helper) {
        Hammer hammer = placeFormed(helper);
        // 3 blows of 1500 mB, enough for two of them
        hammer.setSteam(3500);
        hammer.insert(TagPrefix.plate, 8);
        helper.runAfterDelay(200, () -> {
            hammer.assertOutput(TagPrefix.plateDouble, 0);
            helper.assertTrue(hammer.machine.getRecipeLogic().isWaiting(), "Hammer must wait for steam");
            helper.assertTrue(hammer.machine.getRecipeLogic().getProgress() == 2 * SteamHammerMachine.BLOW_TICKS,
                    "Progress is lost: " + hammer.machine.getRecipeLogic().getProgress());
            helper.assertTrue(hammer.getSteam() == 500, "Wrong amount of steam: " + hammer.getSteam());
            hammer.setSteam(1000);
        });
        helper.runAfterDelay(260, () -> {
            hammer.assertOutput(TagPrefix.plateDouble, 4);
            helper.assertTrue(hammer.getSteam() == 0, "Wrong amount of steam: " + hammer.getSteam());
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE, batch = BATCH, timeoutTicks = 200)
    public static void killsUnderTheHeadTest(GameTestHelper helper) {
        Hammer hammer = placeFormed(helper);
        hammer.setSteam(10000);
        BlockPos anvil = hammer.head().below(SteamHammerMachine.STROKE);
        var victim = helper.spawnWithNoFreeWill(EntityType.COW, anvil);
        var witness = helper.spawnWithNoFreeWill(EntityType.COW, anvil.north(5));
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(victim.isAlive(), "A standing hammer must not hurt anyone");
            hammer.insert(TagPrefix.ingot, 8);
        });
        helper.runAfterDelay(60, () -> {
            helper.assertFalse(victim.isAlive(), "The victim survived the blow");
            helper.assertTrue(witness.isAlive(), "The hammer killed someone beside it");
            helper.succeed();
        });
    }
}
