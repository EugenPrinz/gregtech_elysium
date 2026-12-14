package com.gregtechceu.gtceu.radiation;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.machine.storage.CrateMachine;
import com.gregtechceu.gtceu.gametest.util.TestUtils;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import lombok.experimental.ExtensionMethod;

/** Containers as sources, the lead crate, armor and medicine. */
@PrefixGameTestTemplate(false)
@GameTestHolder(GTCEu.MOD_ID)
@ExtensionMethod(TestUtils.class)
public class RadiationProtectionTest {

    private static final double BACKGROUND = 0.1;

    private static void assertClose(GameTestHelper helper, double actual, double expected, String what) {
        helper.assertTrue(Math.abs(actual - expected) <= Math.max(1.0E-3, Math.abs(expected) * 1.0E-3),
                what + " should be " + expected + ", is " + actual);
    }

    private static BlockPos skyPos(GameTestHelper helper) {
        return helper.absolutePos(BlockPos.ZERO).atY(250);
    }

    private static ItemStack uranium(int count) {
        return ChemicalHelper.get(TagPrefix.ingot, GTMaterials.Uranium235, count);
    }

    @GameTest(template = "empty", batch = "radiation_containers")
    public static void radiationChestTest(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = skyPos(helper);
        RadiationField field = RadiationField.get(level);
        Vec3 observer = Vec3.atCenterOf(pos.above(2));

        level.setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState());
        ((Container) level.getBlockEntity(pos)).setItem(0, uranium(40));
        RadiationContainers.checkChunk(level, level.getChunkAt(pos));
        // 40 ingots at 2 blocks
        assertClose(helper, field.getRadiation(observer), 10 + BACKGROUND, "Radiation above the chest");

        ((Container) level.getBlockEntity(pos)).setItem(1, uranium(40));
        RadiationContainers.checkChunk(level, level.getChunkAt(pos));
        assertClose(helper, field.getRadiation(observer), 20 + BACKGROUND, "Radiation above the fuller chest");

        ((Container) level.getBlockEntity(pos)).clearContent();
        level.removeBlock(pos, false);
        RadiationContainers.checkChunk(level, level.getChunkAt(pos));
        assertClose(helper, field.getRadiation(observer), BACKGROUND, "Radiation after the chest is gone");
        helper.assertTrue(field.getContainers(level.getChunkAt(pos).getPos()).isEmpty(), "No chest should be left");
        helper.succeed();
    }

    /** Every half of a large chest only emits the radiation of its own items. */
    @GameTest(template = "empty", batch = "radiation_containers")
    public static void radiationLargeChestTest(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = skyPos(helper).above(10);
        var state = Blocks.CHEST.defaultBlockState();
        BlockPos other = pos.relative(ChestBlock.getConnectedDirection(state.setValue(ChestBlock.TYPE, ChestType.LEFT)));
        level.setBlockAndUpdate(pos, state.setValue(ChestBlock.TYPE, ChestType.LEFT));
        level.setBlockAndUpdate(other, state.setValue(ChestBlock.TYPE, ChestType.RIGHT));
        ((Container) level.getBlockEntity(pos)).setItem(0, uranium(5));

        double both = RadiationContainers.getStrength(level.getBlockEntity(pos)) +
                RadiationContainers.getStrength(level.getBlockEntity(other));
        ((Container) level.getBlockEntity(pos)).clearContent();
        level.removeBlock(pos, false);
        level.removeBlock(other, false);
        assertClose(helper, both, 5, "Radiation of the large chest");
        helper.succeed();
    }

    /** Checking a loot chest that nobody opened must not generate its loot. */
    @GameTest(template = "empty", batch = "radiation_containers")
    public static void radiationLootChestTest(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = skyPos(helper).above(20);
        level.setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState());
        ChestBlockEntity chest = (ChestBlockEntity) level.getBlockEntity(pos);
        chest.setLootTable(BuiltInLootTables.SIMPLE_DUNGEON, 1);

        assertClose(helper, RadiationContainers.getStrength(chest), 0, "Radiation of the loot chest");
        helper.assertTrue(chest.saveWithoutMetadata().contains("LootTable"), "The loot shouldn't be generated yet");
        chest.setLootTable(null, 0);
        level.removeBlock(pos, false);
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "radiation_containers")
    public static void radiationCrateTest(GameTestHelper helper) {
        BlockPos pos = helper.relativePos(skyPos(helper).above(30));
        CrateMachine bronze = (CrateMachine) helper.setMachine(pos, GTMachines.BRONZE_CRATE);
        CrateMachine lead = (CrateMachine) helper.setMachine(pos.above(), GTMachines.LEAD_CRATE);
        for (CrateMachine crate : new CrateMachine[] { bronze, lead }) {
            crate.inventory.storage.setStackInSlot(0, uranium(64));
        }
        double bronzeStrength = RadiationContainers.getStrength(bronze);
        double leadStrength = RadiationContainers.getStrength(lead);
        for (CrateMachine crate : new CrateMachine[] { bronze, lead }) {
            crate.inventory.storage.setStackInSlot(0, ItemStack.EMPTY);
        }
        helper.setBlock(pos, Blocks.AIR);
        helper.setBlock(pos.above(), Blocks.AIR);

        assertClose(helper, bronzeStrength, 64, "Radiation of the bronze crate");
        assertClose(helper, leadStrength, 0, "Radiation of the lead crate");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "radiation_items")
    public static void radiationHazmatSuitTest(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockSurvivalServerPlayer();
        player.moveTo(Vec3.atCenterOf(skyPos(helper)));
        player.setItemSlot(EquipmentSlot.HEAD, GTItems.HAZMAT_HELMET.asStack());
        assertClose(helper, RadiationArmor.getProtection(player), 0.125, "Protection of a single piece");
        player.setItemSlot(EquipmentSlot.CHEST, GTItems.HAZMAT_CHESTPLATE.asStack());
        player.setItemSlot(EquipmentSlot.LEGS, GTItems.HAZMAT_LEGGINGS.asStack());
        player.setItemSlot(EquipmentSlot.FEET, GTItems.HAZMAT_BOOTS.asStack());
        assertClose(helper, RadiationArmor.getProtection(player), 0.5, "Protection of the whole suit");

        player.getInventory().add(uranium(64));
        RadiationDose dose = RadiationDose.get(player);
        helper.startSequence()
                .thenExecuteFor(5 * 20, () -> helper.tickEntity(player))
                .thenExecute(() -> {
                    assertClose(helper, dose.getRadiation(), 64 + BACKGROUND, "Radiation outside the suit");
                    assertClose(helper, dose.getDose(), 5 * ((64 + BACKGROUND) / 2 - 10) / 50, "Dose in the suit");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", batch = "radiation_items")
    public static void radiationMedicineTest(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockSurvivalServerPlayer();
        RadiationDose dose = RadiationDose.get(player);
        dose.setDose(7_500);
        ItemStack pills = GTItems.RAD_AWAY_PILL.asStack(3);
        ItemStack left = pills.finishUsingItem(helper.getLevel(), player);
        assertClose(helper, dose.getDose(), 6_500, "Dose after one pill");
        helper.assertTrue(left.getCount() == 2, "Exactly one pill should be eaten, " + left.getCount() + " are left");
        dose.setDose(300);
        left.finishUsingItem(helper.getLevel(), player);
        assertClose(helper, dose.getDose(), 0, "Dose after the second pill");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "radiation_dropped_items")
    public static void radiationDroppedItemTest(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockSurvivalServerPlayer();
        BlockPos pos = skyPos(helper);
        player.setNoGravity(true);
        player.moveTo(Vec3.atBottomCenterOf(pos));
        Vec3 eyes = player.getEyePosition();
        ItemEntity item = new ItemEntity(helper.getLevel(), eyes.x, eyes.y - 0.125, eyes.z + 4, uranium(64), 0, 0, 0);
        item.setNoGravity(true);
        helper.getLevel().addFreshEntity(item);

        helper.startSequence()
                .thenExecuteFor(20, () -> helper.tickEntity(player))
                .thenExecute(() -> {
                    item.discard();
                    // 64 ingots at 4 blocks
                    assertClose(helper, RadiationDose.get(player).getRadiation(), 4 + BACKGROUND,
                            "Radiation of the dropped item, there is " + RadiationField.get(helper.getLevel()).getSources()
                                    .stream().map(source -> source.getRadiationStrength() + " at " +
                                            source.getRadiationShape().closestPoint(player.position()))
                                    .toList());
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", batch = "radiation_items")
    public static void shieldedContainerTest(GameTestHelper helper) {
        int[] slots = { 1, 2, 4, 6, 8 };
        double[] transmissions = { 0.5, 0.4, 0.3, 0.2, 0.1 };
        for (int tier = 0; tier < slots.length; tier++) {
            ItemStack stack = RadiationContent.SHIELDED_CONTAINERS.get(tier).asStack();
            ShieldedContainerItem item = (ShieldedContainerItem) stack.getItem();
            var contents = item.load(stack);
            helper.assertTrue(contents.getSlots() == slots[tier], item + " has " + contents.getSlots() + " slots");

            helper.assertFalse(contents.insertItem(0, new ItemStack(Blocks.STONE), false).isEmpty(),
                    "Ordinary items shouldn't fit in");
            for (int slot = 0; slot < slots[tier]; slot++) {
                helper.assertTrue(contents.insertItem(slot, uranium(10), false).isEmpty(), "Uranium should fit in");
            }
            ShieldedContainerItem.save(stack, contents);
            double strength = 10 * slots[tier] * transmissions[tier];
            assertClose(helper, RadioactiveMaterials.getStrength(stack), strength, "Radiation of " + item);
            assertClose(helper, ItemRadiation.getStrength(stack, 0), strength, "Total radiation of " + item);

            ItemStack other = RadiationContent.SHIELDED_CONTAINERS.get(0).asStack();
            helper.assertFalse(((ShieldedContainerItem) other.getItem()).load(other).insertItem(0, stack, true)
                    .isEmpty(), "A container shouldn't fit into another one");

            // the items are still there, and an empty container is like a new one
            contents = item.load(stack);
            helper.assertTrue(ItemStack.matches(contents.getStackInSlot(slots[tier] - 1), uranium(10)),
                    "The last slot has " + contents.getStackInSlot(slots[tier] - 1));
            contents.clear();
            ShieldedContainerItem.save(stack, contents);
            helper.assertFalse(stack.hasTag(), "An empty container shouldn't have a tag, but has " + stack.getTag());
        }
        helper.succeed();
    }
}
