package com.gregtechceu.gtceu.radiation;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.common.capability.MedicalConditionTestHelpers;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.GTMedicalConditions;
import com.gregtechceu.gtceu.gametest.util.TestUtils;
import com.gregtechceu.gtceu.radiation.RadiationSourceBlockEntity.DebugView;
import com.gregtechceu.gtceu.radiation.RadiationSourceBlockEntity.Form;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import lombok.experimental.ExtensionMethod;

import java.awt.Rectangle;
import java.awt.geom.Area;
import java.util.List;

/**
 * The field tests use their own {@link RadiationField}, so that sources of other tests don't matter.
 */
@PrefixGameTestTemplate(false)
@GameTestHolder(GTCEu.MOD_ID)
@ExtensionMethod({ TestUtils.class, MedicalConditionTestHelpers.class })
public class RadiationTest {

    private static final String BATCH = "radiation";
    private static final double BACKGROUND = 0.1;
    private static final double STRENGTH = 20_000;
    private static final Vec3 ZERO = Vec3.ZERO;

    private record Source(double getRadiationStrength, RadiationShape getRadiationShape) implements IRadiationSource {}

    private static void assertClose(GameTestHelper helper, double actual, double expected, String what) {
        helper.assertTrue(Math.abs(actual - expected) <= Math.max(1.0E-3, Math.abs(expected) * 1.0E-3),
                what + " should be " + expected + ", is " + actual);
    }

    private static void assertDistance(GameTestHelper helper, RadiationShape shape, Vec3 observer, double expected) {
        Vec3 closest = shape.closestPoint(observer);
        helper.assertTrue(closest != null, shape + " should irradiate " + observer);
        assertClose(helper, closest.distanceTo(observer), expected, "Distance from " + observer + " to " + shape);
    }

    /** High above the test structures and the terrain, so that there is nothing but air around. */
    private static BlockPos skyPos(GameTestHelper helper) {
        return helper.absolutePos(BlockPos.ZERO).atY(250);
    }

    // ---- shapes ----

    @GameTest(template = "empty", batch = BATCH)
    public static void radiationShapeDistanceTest(GameTestHelper helper) {
        assertDistance(helper, new RadiationShape.Point(ZERO), new Vec3(3, 0, 4), 5);

        RadiationShape sphere = new RadiationShape.Sphere(ZERO, 3);
        assertDistance(helper, sphere, new Vec3(0, 10, 0), 7);
        assertDistance(helper, sphere, new Vec3(1, 1, 1), 0);

        // blocks from 0 to 4 in every direction
        RadiationShape box = RadiationShape.box(BlockPos.ZERO, new BlockPos(4, 4, 4));
        assertDistance(helper, box, new Vec3(8, 2, 2), 3);
        assertDistance(helper, box, new Vec3(-3, -4, 2), 5);
        assertDistance(helper, box, new Vec3(2, 2, 2), 0);

        RadiationShape segment = new RadiationShape.Segment(ZERO, new Vec3(0, 8, 0));
        assertDistance(helper, segment, new Vec3(5, 4, 0), 5);
        assertDistance(helper, segment, new Vec3(0, 10, 0), 2);

        assertDistance(helper, new RadiationShape.Compound(List.of(segment, sphere)), new Vec3(0, -10, 0), 7);
        assertDistance(helper, new RadiationShape.Compound(List.of(segment, sphere)), new Vec3(0, 10, 0), 2);
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void radiationConeTest(GameTestHelper helper) {
        // the length of the direction must not matter
        RadiationShape cone = new RadiationShape.Cone(ZERO, new Vec3(0, 5, 0), 30);
        assertDistance(helper, cone, new Vec3(0, 10, 0), 10);
        // 10 up and 5 to the side is 26.6 degrees, 6 to the side is 31 degrees
        assertDistance(helper, cone, new Vec3(5, 10, 0), Math.sqrt(125));
        helper.assertTrue(cone.closestPoint(new Vec3(6, 10, 0)) == null, "There should be no radiation beside a cone");
        helper.assertTrue(cone.closestPoint(new Vec3(0, -10, 0)) == null, "There should be no radiation behind a cone");
        helper.assertTrue(new RadiationShape.Compound(List.of(cone)).closestPoint(new Vec3(0, -10, 0)) == null,
                "There should be no radiation behind a cone in a compound");
        helper.succeed();
    }

    // ---- field ----

    @GameTest(template = "empty", batch = BATCH)
    public static void radiationDistanceTest(GameTestHelper helper) {
        BlockPos pos = skyPos(helper);
        Vec3 center = Vec3.atCenterOf(pos);
        RadiationField field = new RadiationField(helper.getLevel());
        assertClose(helper, field.getRadiation(center), BACKGROUND, "Radiation without sources");

        IRadiationSource source = new Source(STRENGTH, RadiationShape.point(pos));
        field.addSource(source);
        assertClose(helper, field.getRadiation(center.add(0, 1, 0)), STRENGTH + BACKGROUND, "Radiation at 1 block");
        assertClose(helper, field.getRadiation(center.add(0, 0.5, 0)), STRENGTH + BACKGROUND,
                "Radiation closer than 1 block");
        assertClose(helper, field.getRadiation(center.add(0, 5, 0)), 800 + BACKGROUND, "Radiation at 5 blocks");
        assertClose(helper, field.getRadiation(center.add(0, 129, 0)), BACKGROUND, "Radiation out of range");

        field.addSource(new Source(1_000_000, RadiationShape.point(pos)));
        assertClose(helper, field.getRadiation(center), RadiationField.MAX_RADIATION, "The highest radiation");

        field.removeSource(source);
        helper.assertFalse(field.hasSource(source), "The source should be removed");
        helper.succeed();
    }

    /** The examples from the design: a source of 20 000 and the player 5 blocks away. */
    @GameTest(template = "empty", batch = BATCH)
    public static void radiationShieldingTest(GameTestHelper helper) {
        Block lead = ChemicalHelper.getBlock(TagPrefix.block, GTMaterials.Lead);
        assertShielded(helper, Blocks.AIR, 4, 800);
        assertShielded(helper, lead, 1, 800 * 0.05);
        assertShielded(helper, lead, 2, 800 * 0.05 * 0.05);
        assertShielded(helper, Blocks.WHITE_CONCRETE, 4, 800 * 0.3 * 0.3 * 0.3 * 0.3);
        assertShielded(helper, ChemicalHelper.getBlock(TagPrefix.block, GTMaterials.Steel), 1, 800 * 0.2);
        assertShielded(helper, Blocks.STONE, 1, 800 * 0.5);
        assertShielded(helper, Blocks.OAK_PLANKS, 1, 800 * 0.8);
        // no collision, so nothing to stop the radiation
        assertShielded(helper, Blocks.COBWEB, 1, 800);
        helper.succeed();
    }

    private static void assertShielded(GameTestHelper helper, Block block, int amount, double expected) {
        BlockPos pos = skyPos(helper);
        RadiationField field = new RadiationField(helper.getLevel());
        field.addSource(new Source(STRENGTH, RadiationShape.point(pos)));
        for (int i = 1; i <= amount; i++) {
            helper.getLevel().setBlock(pos.above(i), block.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        double radiation = field.getRadiation(Vec3.atCenterOf(pos.above(5)));
        for (int i = 1; i <= amount; i++) {
            helper.getLevel().setBlock(pos.above(i), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        assertClose(helper, radiation, expected + BACKGROUND, "Radiation behind " + amount + " of " + block);
    }

    /** A wall shields by its thickness along the line, so the shadow has no pattern of single blocks. */
    @GameTest(template = "empty", batch = BATCH)
    public static void radiationSlantedWallTest(GameTestHelper helper) {
        BlockPos pos = BlockPos.ZERO;
        assertClose(helper, RadiationShielding.getLengthInside(pos, new Vec3(0.5, 0.5, -3), new Vec3(0.5, 0.5, 3)), 1,
                "Length of a straight line");
        assertClose(helper, RadiationShielding.getLengthInside(pos, new Vec3(-1, -1, 0.5), new Vec3(2, 2, 0.5)),
                Math.sqrt(2), "Length of a diagonal line");
        assertClose(helper, RadiationShielding.getLengthInside(pos, new Vec3(2, 0.5, -3), new Vec3(2, 0.5, 3)), 0,
                "Length of a line beside the block");
        assertClose(helper, RadiationShielding.getLengthInside(pos, new Vec3(0.5, 0.5, 0.5), new Vec3(0.5, 0.5, 3)),
                0.5, "Length of a line that begins inside");

        // a line through a wall of one block always has the same length inside it, however many blocks it crosses
        Vec3 from = new Vec3(0.3, 0.5, -2);
        for (double x = 0; x < 6; x += 0.1) {
            Vec3 to = new Vec3(x, 0.5, 3);
            double length = 0;
            for (int block = -1; block < 8; block++) {
                length += RadiationShielding.getLengthInside(new BlockPos(block, 0, 0), from, to);
            }
            assertClose(helper, length, from.distanceTo(to) / 5, "Length inside the wall on the way to " + to);
        }
        helper.succeed();
    }

    /** The blocks of the source itself don't shield it, but a wall right next to it does. */
    @GameTest(template = "empty", batch = BATCH)
    public static void radiationSourceBlocksTest(GameTestHelper helper) {
        Block lead = ChemicalHelper.getBlock(TagPrefix.block, GTMaterials.Lead);
        BlockPos pos = skyPos(helper);
        Vec3 observer = Vec3.atCenterOf(pos.above(5));

        for (RadiationShape shape : List.of(RadiationShape.point(pos), RadiationShape.box(pos, pos))) {
            RadiationField field = new RadiationField(helper.getLevel());
            field.addSource(new Source(STRENGTH, shape));
            double open = field.getRadiation(observer) - BACKGROUND;

            helper.getLevel().setBlock(pos, lead.defaultBlockState(), Block.UPDATE_CLIENTS);
            double own = field.getRadiation(observer) - BACKGROUND;
            helper.getLevel().setBlock(pos.above(), lead.defaultBlockState(), Block.UPDATE_CLIENTS);
            double wall = field.getRadiation(observer) - BACKGROUND;
            helper.getLevel().setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            helper.getLevel().setBlock(pos.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);

            assertClose(helper, own, open, "Radiation of a source made of lead, " + shape);
            assertClose(helper, wall, open * 0.05, "Radiation with lead on top of the source, " + shape);
        }
        helper.succeed();
    }

    /** The debug view has to stay on the ground when the player jumps or flies. */
    @GameTest(template = "empty", batch = BATCH)
    public static void radiationGroundTest(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = skyPos(helper);
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        double standing = y + 1 + 1.62;
        assertClose(helper, GroundFinder.findGround(level, x, standing, z), y + 1, "Ground while standing");
        assertClose(helper, GroundFinder.findGround(level, x, standing + 1.25, z), y + 1, "Ground while jumping");
        assertClose(helper, GroundFinder.findGround(level, x, standing + 20, z), y + 1, "Ground while flying");

        level.setBlock(pos.above(), Blocks.GRASS.defaultBlockState(), Block.UPDATE_CLIENTS);
        assertClose(helper, GroundFinder.findGround(level, x, standing, z), y + 1, "Ground below a plant");
        level.setBlock(pos.above(), Blocks.STONE_SLAB.defaultBlockState(), Block.UPDATE_CLIENTS);
        assertClose(helper, GroundFinder.findGround(level, x, standing, z), y + 1.5, "Ground on a slab");

        // a hill that is higher than the eyes
        for (int i = 1; i <= 4; i++) {
            level.setBlock(pos.above(i), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        assertClose(helper, GroundFinder.findGround(level, x, standing, z), y + 5, "Ground on a hill");
        for (int i = 0; i <= 4; i++) {
            level.setBlock(pos.above(i), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        helper.assertTrue(Double.isNaN(GroundFinder.findGround(level, x, level.getMaxBuildHeight() + 100, z)),
                "There should be no ground far away");
        helper.succeed();
    }

    /** Neighboring cells become one area, and what they surround stays free. */
    @GameTest(template = "empty", batch = BATCH)
    public static void radiationZonesTest(GameTestHelper helper) {
        RadiationZones zones = new RadiationZones();
        helper.assertFalse(zones.set(0, 0, RadiationLevel.SAFE), "A safe cell shouldn't change anything");
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                if (x != 0 || z != 0) zones.set(x, z, x == 1 ? RadiationLevel.HIGH : RadiationLevel.ELEVATED);
            }
        }
        helper.assertFalse(zones.set(1, 1, RadiationLevel.HIGH), "The same level shouldn't change anything");

        Area elevated = zones.getArea(RadiationLevel.ELEVATED);
        helper.assertTrue(elevated.getBounds().equals(new Rectangle(-4, -4, 12, 12)),
                "The zone should have 3x3 cells, is " + elevated.getBounds());
        helper.assertFalse(elevated.contains(2, 2), "The safe cell in the middle shouldn't be in the zone");
        helper.assertTrue(elevated.contains(-2, 2) && elevated.contains(6, 2), "The cells around it should be");
        helper.assertFalse(elevated.isSingular(), "The zone should have a hole");
        Area high = zones.getArea(RadiationLevel.HIGH);
        helper.assertTrue(high.equals(new Area(new Rectangle(4, -4, 4, 12))),
                "The more dangerous zone should be 3 cells long, is " + high.getBounds());

        helper.assertTrue(zones.get(1, 0) == RadiationLevel.HIGH && zones.get(0, 0) == RadiationLevel.SAFE,
                "Every cell should keep its level");
        helper.assertTrue(zones.set(1, 1, RadiationLevel.SAFE), "The cell should be safe again");
        helper.assertFalse(zones.getArea(RadiationLevel.ELEVATED).contains(6, 6), "The safe cell should be gone");
        helper.assertTrue(zones.getArea(RadiationLevel.DEADLY).isEmpty(), "There should be no deadly zone");
        helper.succeed();
    }

    // ---- dose ----

    @GameTest(template = "empty", batch = BATCH)
    public static void radiationDoseTest(GameTestHelper helper) {
        RadiationDose dose = new RadiationDose();
        dose.receive(10, 10_000);
        assertClose(helper, dose.getDose(), 0, "Dose from radiation that the body tolerates");
        // one in-game hour, 10 mSv of it are recovered
        dose.receive(1_000, 50);
        assertClose(helper, dose.getDose(), 990, "Dose after an hour with 1000 mSv/h");
        dose.receive(0, 50);
        assertClose(helper, dose.getDose(), 980, "Dose after an hour of recovery");

        dose.setDose(RadiationDose.CRITICAL);
        dose.receive(0, 50);
        assertClose(helper, dose.getDose(), RadiationDose.CRITICAL, "Critical dose after an hour of recovery");

        CompoundTag tag = dose.serializeNBT();
        RadiationDose loaded = new RadiationDose();
        loaded.deserializeNBT(tag);
        assertClose(helper, loaded.getDose(), RadiationDose.CRITICAL, "Loaded dose");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void radiationCarriedItemsTest(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockSurvivalServerPlayer();
        player.moveTo(Vec3.atCenterOf(skyPos(helper)));
        player.getInventory().add(ChemicalHelper.get(TagPrefix.ingot, GTMaterials.Uranium235, 64));
        player.getInventory().add(ChemicalHelper.get(TagPrefix.block, GTMaterials.Plutonium239, 2));
        // 64 * 1, and 2 blocks of 9 ingots with 3 each
        double expected = 64 + 2 * 9 * 3;
        assertClose(helper, RadiationDose.getCarriedRadiation(player), expected, "Carried radiation");

        RadiationDose dose = RadiationDose.get(player);
        helper.assertTrue(dose != null, "The player should have a radiation dose");
        helper.startSequence()
                .thenExecuteFor(5 * 20, () -> helper.tickEntity(player))
                .thenExecute(() -> {
                    assertClose(helper, dose.getRadiation(), expected + BACKGROUND, "Radiation of the player");
                    assertClose(helper, dose.getDose(), 5 * (expected + BACKGROUND - 10) / 50, "Dose after 5 seconds");
                    helper.assertFreeOfCondition(player, GTMedicalConditions.CARCINOGEN);
                })
                .thenSucceed();
    }

    /** The map only shows zones to players with a Geiger counter. */
    @GameTest(template = "empty", batch = BATCH)
    public static void geigerCounterCarriedTest(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockSurvivalServerPlayer();
        helper.assertFalse(GeigerCounterBehavior.isCarried(player), "The player has no Geiger counter");
        player.getInventory().setItem(20, RadiationContent.GEIGER_COUNTER.asStack());
        helper.assertTrue(GeigerCounterBehavior.isCarried(player), "The Geiger counter in the inventory should count");
        player.getInventory().clearContent();
        player.setItemSlot(EquipmentSlot.OFFHAND, RadiationContent.GEIGER_COUNTER.asStack());
        helper.assertTrue(GeigerCounterBehavior.isCarried(player), "The Geiger counter in the off hand should count");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void radiationSicknessTest(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockSurvivalServerPlayer();

        RadiationSickness.apply(player, RadiationDose.SICKNESS - 1);
        helper.assertFalse(player.hasEffect(MobEffects.WEAKNESS), "A small dose should have no effect");

        RadiationSickness.apply(player, RadiationDose.SICKNESS);
        helper.assertTrue(player.hasEffect(MobEffects.WEAKNESS), "The player should be sick");
        helper.assertFalse(player.hasEffect(MobEffects.DIG_SLOWDOWN), "The player shouldn't be severely sick");
        assertClose(helper, player.getMaxHealth(), 20, "Maximum health");

        RadiationSickness.apply(player, 4_500);
        helper.assertTrue(player.hasEffect(MobEffects.DIG_SLOWDOWN), "The player should be severely sick");
        assertClose(helper, player.getMaxHealth(), 15, "Maximum health halfway to the critical dose");

        RadiationSickness.apply(player, RadiationDose.CRITICAL);
        assertClose(helper, player.getMaxHealth(), 10, "Maximum health at the critical dose");
        RadiationSickness.apply(player, 0);
        assertClose(helper, player.getMaxHealth(), 20, "Maximum health after recovery");

        helper.startSequence()
                // new players are invulnerable for 3 seconds
                .thenExecuteFor(61, () -> helper.tickEntity(player))
                .thenExecute(() -> {
                    RadiationSickness.apply(player, RadiationDose.LETHAL);
                    helper.assertTrue(player.isDeadOrDying(), "The player should be dead");
                })
                .thenSucceed();
    }

    // ---- test block ----

    @GameTest(template = "empty", batch = "radiation_block")
    public static void radiationSourceBlockTest(GameTestHelper helper) {
        BlockPos pos = skyPos(helper);
        RadiationField field = RadiationField.get(helper.getLevel());
        helper.getLevel().setBlockAndUpdate(pos, RadiationContent.RADIATION_SOURCE.getDefaultState());

        helper.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    Vec3 above = Vec3.atCenterOf(pos.above(10));
                    Vec3 below = Vec3.atCenterOf(pos.below(10));
                    assertClose(helper, field.getRadiation(above), 10 + BACKGROUND, "Radiation of the block");

                    var source = (RadiationSourceBlockEntity) helper.getLevel().getBlockEntity(pos);
                    source.setForm(Form.SPHERE);
                    source.setSize(3);
                    assertClose(helper, field.getRadiation(above), 1_000 / 49.0 + BACKGROUND, "Radiation of the sphere");
                    source.setSize(5);
                    assertClose(helper, field.getRadiation(above), 1_000 / 25.0 + BACKGROUND,
                            "Radiation of the bigger sphere");

                    source.setForm(Form.CONE);
                    source.setStrength(10_000);
                    assertClose(helper, field.getRadiation(above), 100 + BACKGROUND, "Radiation inside the cone");
                    assertClose(helper, field.getRadiation(below), BACKGROUND, "Radiation outside the cone");
                    source.setDirection(Direction.DOWN);
                    source.setAngle(45);
                    assertClose(helper, field.getRadiation(above), BACKGROUND, "Radiation behind the turned cone");
                    assertClose(helper, field.getRadiation(below), 100 + BACKGROUND, "Radiation in the turned cone");

                    source.setStrength(Integer.MAX_VALUE);
                    assertClose(helper, source.getStrength(), RadiationField.MAX_RADIATION, "The highest strength");
                    source.setDebugView(DebugView.FIELD);

                    for (Form form : Form.values()) {
                        source.setForm(form);
                        var copy = new RadiationSourceBlockEntity(source.getType(), pos, source.getBlockState());
                        copy.load(source.getUpdateTag());
                        helper.assertTrue(copy.getStrength() == source.getStrength() &&
                                copy.getRadiationShape().equals(source.getRadiationShape()) &&
                                copy.getDebugView() == DebugView.FIELD,
                                "The settings of " + form + " should be saved and sent to the client");
                    }

                    helper.getLevel().setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
                    helper.assertFalse(field.hasSource(source), "A broken block shouldn't emit radiation");
                })
                .thenSucceed();
    }
}
