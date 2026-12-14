package com.gregtechceu.gtceu.radiation;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.capability.GTCapabilityHelper;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.common.blockentity.CableBlockEntity;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.gametest.util.TestUtils;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import lombok.experimental.ExtensionMethod;

/** The radioisotope thermoelectric generator, its capsules, and cables in strong radiation. */
@PrefixGameTestTemplate(false)
@GameTestHolder(GTCEu.MOD_ID)
@ExtensionMethod(TestUtils.class)
public class RtgTest {

    private static final long HALF_LIFE = 144 * 50 * 20;

    private record Source(double getRadiationStrength, RadiationShape getRadiationShape) implements IRadiationSource {}

    private static void assertClose(GameTestHelper helper, double actual, double expected, String what) {
        helper.assertTrue(Math.abs(actual - expected) <= Math.max(1.0E-3, Math.abs(expected) * 1.0E-2),
                what + " should be " + expected + ", is " + actual);
    }

    private static BlockPos skyPos(GameTestHelper helper) {
        return helper.absolutePos(BlockPos.ZERO).atY(250);
    }

    private static ItemStack capsule(GameTestHelper helper, long age) {
        ItemStack stack = RadiationContent.PLUTONIUM_241_CAPSULE.asStack();
        GTCapabilityHelper.getSpoilable(stack).setCreationTick(helper.getLevel().getGameTime() - age);
        return stack;
    }

    @GameTest(template = "empty", batch = "rtg")
    public static void rtgCapsuleTest(GameTestHelper helper) {
        assertClose(helper, RtgFuel.getPower(RadiationContent.PLUTONIUM_241_CAPSULE.asStack()), 64, "New power");
        assertClose(helper, RtgFuel.getPower(capsule(helper, HALF_LIFE)), 32, "Power after one half-life");
        assertClose(helper, RadioactiveMaterials.getStrength(capsule(helper, 2 * HALF_LIFE)), 125,
                "Radiation after two half-lives");
        assertClose(helper, RtgFuel.getPower(RadiationContent.EMPTY_CAPSULE.asStack()), 0, "Power of empty capsules");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "rtg", timeoutTicks = 200)
    public static void rtgTest(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = skyPos(helper);
        RtgMachine rtg = (RtgMachine) helper.setMachine(helper.relativePos(pos), GTMachines.RTG);
        var inventory = rtg.getInventory();
        helper.assertFalse(inventory.insertItem(0, ChemicalHelper.get(TagPrefix.dust, GTMaterials.Plutonium241), true)
                .isEmpty(), "Only capsules should fit in");
        for (int slot = 0; slot < 3; slot++) {
            helper.assertTrue(inventory.insertItem(slot, capsule(helper, 0), false).isEmpty(), "A capsule should fit in");
        }
        // will be empty in two seconds
        inventory.insertItem(3, capsule(helper, RtgFuel.HALF_LIVES * HALF_LIFE - 40), false);

        long[] energy = new long[1];
        helper.startSequence()
                .thenExecuteAfter(25, () -> {
                    assertClose(helper, rtg.getPower(), 3 * 64 + 1, "Power");
                    assertClose(helper, RadiationField.get(level).getRadiation(Vec3.atCenterOf(pos.above())),
                            1_508 + 0.1, "Radiation above the generator");
                    helper.assertTrue(inventory.extractItem(0, 1, true).isEmpty(), "Pipes shouldn't take full capsules");
                    helper.assertFalse(inventory.storage.extractItem(0, 1, true).isEmpty(), "Players can take them");
                    energy[0] = rtg.energyContainer.getEnergyStored();
                })
                .thenExecuteAfter(40, () -> {
                    assertClose(helper, rtg.energyContainer.getEnergyStored() - energy[0], 40 * 3 * 64.5, "Energy");
                    helper.assertTrue(inventory.extractItem(3, 1, true).is(RadiationContent.EMPTY_CAPSULE.get()),
                            "The last capsule should be empty");
                    for (int slot = 0; slot < RtgMachine.SLOTS; slot++) {
                        inventory.setStackInSlot(slot, ItemStack.EMPTY);
                    }
                    level.removeBlock(pos, false);
                    assertClose(helper, RadiationField.get(level).getRadiation(Vec3.atCenterOf(pos.above())), 0.1,
                            "Radiation after the generator is gone");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", batch = "irradiated_cables")
    public static void irradiatedCableTest(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = skyPos(helper), farPos = pos.east(6);
        var cableBlock = ChemicalHelper.getBlock(TagPrefix.cableGtSingle, GTMaterials.Copper).defaultBlockState();
        level.setBlockAndUpdate(pos, cableBlock);
        level.setBlockAndUpdate(farPos, cableBlock);
        CableBlockEntity cable = (CableBlockEntity) level.getBlockEntity(pos);
        CableBlockEntity farCable = (CableBlockEntity) level.getBlockEntity(farPos);
        IRadiationSource source = new Source(5_000, new RadiationShape.Point(Vec3.atCenterOf(pos.above(2))));

        helper.startSequence()
                // until the cables are loaded
                .thenExecuteAfter(2, () -> {
                    IrradiatedCables.check(level);
                    int loss = cable.getLossPerBlock();
                    helper.assertTrue(loss == cable.getNodeData().getLossPerBlock(), "Without radiation it's normal");

                    RadiationField.get(level).addSource(source);
                    IrradiatedCables.check(level);
                    int irradiatedLoss = cable.getLossPerBlock();
                    int farLoss = farCable.getLossPerBlock();

                    // lead between them
                    level.setBlockAndUpdate(pos.above(),
                            ChemicalHelper.getBlock(TagPrefix.block, GTMaterials.Lead).defaultBlockState());
                    IrradiatedCables.check(level);
                    int shieldedLoss = cable.getLossPerBlock();

                    RadiationField.get(level).removeSource(source);
                    for (BlockPos block : new BlockPos[] { pos, pos.above(), farPos }) {
                        level.setBlockAndUpdate(block, Blocks.AIR.defaultBlockState());
                    }
                    helper.assertTrue(irradiatedLoss == 2 * loss,
                            "The cable should lose as much as a wire, " + irradiatedLoss + " instead of " + loss);
                    helper.assertTrue(farLoss == loss, "The other cable is far enough away, but loses " + farLoss);
                    helper.assertTrue(shieldedLoss == loss, "The lead should protect it, but it loses " + shieldedLoss);
                })
                .thenSucceed();
    }
}
