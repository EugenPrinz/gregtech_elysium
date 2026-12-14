package com.gregtechceu.gtceu.radiation;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.capability.GTCapabilityHelper;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.item.spoilage.SpoilUtils;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.items.ItemHandlerHelper;

import lombok.experimental.ExtensionMethod;

/** The dose of items, what they become because of it, and radioactive decay. */
@PrefixGameTestTemplate(false)
@GameTestHolder(GTCEu.MOD_ID)
@ExtensionMethod(TestUtils.class)
public class ItemRadiationTest {

    private static final int INTERVAL = 100;
    /** Long after the start, so that there is time to cool down before it. */
    private static final long TIME = 1_000_000;

    private record Source(double getRadiationStrength, RadiationShape getRadiationShape) implements IRadiationSource {}

    private static void assertClose(GameTestHelper helper, double actual, double expected, String what) {
        helper.assertTrue(Math.abs(actual - expected) <= Math.max(1.0E-3, Math.abs(expected) * 1.0E-3),
                what + " should be " + expected + ", is " + actual);
    }

    private static BlockPos skyPos(GameTestHelper helper) {
        return helper.absolutePos(BlockPos.ZERO).atY(250);
    }

    private static ItemStack topaz(int count) {
        return ChemicalHelper.get(TagPrefix.gem, GTMaterials.Topaz, count);
    }

    @GameTest(template = "empty", batch = "item_radiation")
    public static void itemDoseTest(GameTestHelper helper) {
        ItemStack stack = topaz(10);
        // 10 times 5 seconds, which is one in-game hour
        for (int i = 0; i < 10; i++) {
            ItemStack result = ItemRadiation.expose(stack, 10_000, 1, TIME + i * INTERVAL, INTERVAL);
            helper.assertTrue(result == null, "It shouldn't become anything else yet");
        }
        long end = TIME + 9 * INTERVAL;
        assertClose(helper, ItemRadiation.getDose(stack, end), 10_000, "Dose after one hour");
        assertClose(helper, ItemRadiation.getStrength(stack, end), 40, "Radiation of 10 items with 10 000 mSv");

        // a second player nearby doesn't make it faster
        ItemRadiation.expose(stack, 10_000, 1, end, INTERVAL);
        assertClose(helper, ItemRadiation.getDose(stack, end), 10_000, "Dose after a second call in the same tick");

        assertClose(helper, ItemRadiation.getDose(stack, end + ItemRadiation.HALF_LIFE_TICKS), 5_000,
                "Dose after one half-life");
        long clean = end + ItemRadiation.getCooldown(stack, end) + 1;
        ItemRadiation.expose(stack, 0.1, 1, clean, INTERVAL);
        helper.assertTrue(ItemStack.isSameItemSameTags(stack, topaz(10)), "It should be like new, is " + stack.getTag());
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "item_radiation")
    public static void itemIrradiationTest(GameTestHelper helper) {
        ItemStack stack = topaz(10);
        ItemRadiation.setDose(stack, 49_500, TIME);
        ItemStack result = ItemRadiation.expose(stack, 10_000, 1, TIME + INTERVAL, INTERVAL);
        helper.assertTrue(result != null && ItemStack.matches(result,
                ChemicalHelper.get(TagPrefix.gem, GTMaterials.BlueTopaz, 10)), "It should be blue topaz, is " + result);

        // in every other form, too
        stack = ChemicalHelper.get(TagPrefix.dustSmall, GTMaterials.Topaz, 3);
        ItemRadiation.setDose(stack, 49_500, TIME);
        result = ItemRadiation.expose(stack, 10_000, 1, TIME + INTERVAL, INTERVAL);
        helper.assertTrue(result != null && ItemStack.matches(result,
                ChemicalHelper.get(TagPrefix.dustSmall, GTMaterials.BlueTopaz, 3)),
                "It should be blue topaz dust, is " + result);
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "item_radiation")
    public static void itemDoseOfOtherItemsTest(GameTestHelper helper) {
        ItemStack ingot = new ItemStack(Items.IRON_INGOT, 5), pickaxe = new ItemStack(Items.IRON_PICKAXE);
        ItemRadiation.expose(ingot, 50_000, 1, TIME, INTERVAL);
        helper.assertTrue(!ingot.hasTag(), "Ordinary items should never receive a dose");
        ItemRadiation.expose(pickaxe, 900, 1, TIME, INTERVAL);
        helper.assertTrue(!ItemRadiation.hasDose(pickaxe), "900 mSv/h shouldn't be enough for equipment");
        ItemRadiation.expose(pickaxe, 50_000, 1, TIME, INTERVAL);
        assertClose(helper, ItemRadiation.getDose(pickaxe, TIME), 5_000, "Dose of the pickaxe");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "item_radiation")
    public static void itemDoseStackingTest(GameTestHelper helper) {
        long time = helper.getLevel().getGameTime();
        ItemStack first = topaz(10), second = topaz(30);
        ItemRadiation.setDose(first, 8_000, time);
        ItemRadiation.setDose(second, 4_000, time);
        helper.assertTrue(ItemHandlerHelper.canItemStacksStack(first, second), "The stacks should stack");
        assertClose(helper, ItemRadiation.getDose(first, time), 5_000, "Average dose");

        ItemStack firstPickaxe = new ItemStack(Items.IRON_PICKAXE), secondPickaxe = firstPickaxe.copy();
        ItemRadiation.setDose(firstPickaxe, 8_000, time);
        ItemRadiation.setDose(secondPickaxe, 4_000, time);
        SpoilUtils.mergeSpoilables(firstPickaxe, secondPickaxe);
        assertClose(helper, ItemRadiation.getDose(firstPickaxe, time), 8_000, "Dose of the first pickaxe");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "item_radiation")
    public static void itemDoseOfManyItemsTest(GameTestHelper helper) {
        ItemStack stack = topaz(16);
        helper.assertTrue(ItemRadiation.getSharingCount(stack) == 16, "All 16 items should share the radiation");
        helper.assertTrue(ItemRadiation.getSharingCount(new ItemStack(Items.IRON_INGOT, 9)) == 0,
                "Ordinary items shouldn't slow down others");
        ItemRadiation.expose(stack, 10_000, 16, TIME, INTERVAL);
        // a single one would receive 1000 mSv
        assertClose(helper, ItemRadiation.getDose(stack, TIME), 250, "Dose of 16 items");

        // equipment doesn't become anything, so it isn't affected
        ItemStack pickaxe = new ItemStack(Items.IRON_PICKAXE);
        ItemRadiation.expose(pickaxe, 10_000, 16, TIME, INTERVAL);
        assertClose(helper, ItemRadiation.getDose(pickaxe, TIME), 1_000, "Dose of the pickaxe");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "item_radiation")
    public static void itemConversionPagesTest(GameTestHelper helper) {
        var pages = ItemConversions.IRRADIATION.getPages();
        helper.assertTrue(pages.stream().anyMatch(page -> page.input().is(topaz(1).getItem())),
                "There should be a page for topaz");
        helper.assertTrue(pages.stream().map(ItemConversions.Page::getId).distinct().count() == pages.size(),
                "Every page should have its own id");
        helper.assertTrue(pages.stream().noneMatch(page -> page.conversion().result().isEmpty()),
                "Every page should have a result");
        helper.assertFalse(ItemConversions.DECAY.getPages().isEmpty(), "There should be pages for decay");
        helper.succeed();
    }

    /** The outside reaches the items in a chest, but not in a lead crate. Irradiated items don't irradiate others. */
    @GameTest(template = "empty", batch = "item_radiation_containers")
    public static void itemDoseInContainersTest(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        long time = level.getGameTime();
        BlockPos pos = skyPos(helper).above(40), cratePos = pos.east(2);
        RadiationField field = RadiationField.get(level);
        IRadiationSource source = new Source(20_000, new RadiationShape.Point(Vec3.atCenterOf(pos.above(2))));

        level.setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState());
        Container chest = (Container) level.getBlockEntity(pos);
        CrateMachine crate = (CrateMachine) helper.setMachine(helper.relativePos(cratePos), GTMachines.LEAD_CRATE);
        ItemStack hot = new ItemStack(Items.IRON_PICKAXE);
        ItemRadiation.setDose(hot, ItemRadiation.MAX_EQUIPMENT_DOSE, time);
        chest.setItem(0, topaz(1));
        chest.setItem(1, hot);
        crate.inventory.storage.setStackInSlot(0, topaz(1));

        RadiationContainers.checkChunk(level, level.getChunkAt(pos));
        double withoutSource = ItemRadiation.getDose(chest.getItem(0), time);
        double outside = field.getRadiation(Vec3.atCenterOf(pos.below(2)));

        field.addSource(source);
        RadiationContainers.checkChunk(level, level.getChunkAt(pos));
        RadiationContainers.checkChunk(level, level.getChunkAt(cratePos));
        field.removeSource(source);
        double inChest = ItemRadiation.getDose(chest.getItem(0), time);
        boolean inCrate = ItemRadiation.hasDose(crate.inventory.storage.getStackInSlot(0));

        chest.clearContent();
        crate.inventory.storage.setStackInSlot(0, ItemStack.EMPTY);
        level.removeBlock(pos, false);
        level.removeBlock(cratePos, false);
        RadiationContainers.checkChunk(level, level.getChunkAt(pos));

        assertClose(helper, withoutSource, 0, "Dose next to an irradiated item");
        // 100 000 mSv / 2500 at 2 blocks
        assertClose(helper, outside, 10 + 0.1, "Radiation of the chest with an irradiated item");
        // 20 000 mSv/h at 2 blocks for 2 seconds
        assertClose(helper, inChest, 5_000 * 2 / 50.0, "Dose in the chest");
        helper.assertTrue(!inCrate, "Items in the lead crate shouldn't receive a dose");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "item_radiation_player", timeoutTicks = 400)
    public static void itemDoseInInventoryTest(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockSurvivalServerPlayer();
        player.setNoGravity(true);
        player.moveTo(Vec3.atCenterOf(skyPos(helper)));
        player.getInventory().setItem(0, topaz(1));
        // 1000 mSv/h
        player.getInventory().setItem(1, ChemicalHelper.get(TagPrefix.ingot, GTMaterials.Plutonium241, 50));
        player.getInventory().setItem(2, ChemicalHelper.get(TagPrefix.ingot, GTMaterials.Plutonium241, 50));

        helper.startSequence()
                .thenExecuteFor(2 * INTERVAL, () -> helper.tickEntity(player))
                .thenExecute(() -> assertClose(helper, ItemRadiation.getDose(player.getInventory().getItem(0),
                        player.level().getGameTime()), 1_000 * 10 / 50.0, "Dose of the carried item"))
                .thenSucceed();
    }

    @GameTest(template = "empty", batch = "item_radiation_decay", timeoutTicks = 200)
    public static void radioactiveDecayTest(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = skyPos(helper);
        level.setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState());
        Container chest = (Container) level.getBlockEntity(pos);
        ItemStack plutonium = ChemicalHelper.get(TagPrefix.ingot, GTMaterials.Plutonium241, 7);
        var decay = GTCapabilityHelper.getSpoilable(plutonium);
        helper.assertTrue(decay != null, "Plutonium 241 should decay");
        decay.setCreationTick(level.getGameTime() - 144 * 50 * 20 + 40);
        chest.setItem(0, plutonium);
        helper.assertTrue(GTCapabilityHelper.getSpoilable(
                ChemicalHelper.get(TagPrefix.ingot, GTMaterials.Uranium235)) == null, "Uranium 235 shouldn't decay");

        helper.startSequence()
                .thenExecuteAfter(20, () -> helper.assertTrue(chest.getItem(0).is(plutonium.getItem()),
                        "It shouldn't decay too early, is " + chest.getItem(0)))
                .thenExecuteAfter(40, () -> {
                    ItemStack result = chest.getItem(0).copy();
                    chest.clearContent();
                    level.removeBlock(pos, false);
                    helper.assertTrue(result.is(ChemicalHelper.getItem(TagPrefix.ingot, GTMaterials.Americium)) &&
                            result.getCount() == 7, "It should be americium, is " + result);
                })
                .thenSucceed();
    }
}
