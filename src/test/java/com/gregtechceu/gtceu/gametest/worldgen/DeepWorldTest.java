package com.gregtechceu.gtceu.gametest.worldgen;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.data.worldgen.GTOreDefinition;
import com.gregtechceu.gtceu.api.data.worldgen.GeoProvince;
import com.gregtechceu.gtceu.api.data.worldgen.IWorldGenLayer;
import com.gregtechceu.gtceu.api.data.worldgen.WorldGenLayers;
import com.gregtechceu.gtceu.api.data.worldgen.WorldGeneratorUtils;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.common.data.worldgen.GTDeepWorld;
import com.gregtechceu.gtceu.common.worldgen.DeepGeology;
import com.gregtechceu.gtceu.common.worldgen.DeepTerrain;
import com.gregtechceu.gtceu.core.IHeightOffset;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.WorldPresetTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.VerticalAnchor;
import net.minecraft.world.level.levelgen.WorldGenerationContext;
import net.minecraft.world.level.levelgen.presets.WorldPreset;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.*;
import java.util.stream.Collectors;

@PrefixGameTestTemplate(false)
@GameTestHolder(GTCEu.MOD_ID)
public class DeepWorldTest {

    private static final long SEED = 1;

    /** The overworld veins of GregTech itself. Worlds of the default type must keep exactly these. */
    private static final Set<String> NORMAL_VEINS = Set.of("apatite_vein", "cassiterite_vein", "coal_vein",
            "copper_tin_vein", "galena_vein", "garnet_tin_vein", "garnet_vein", "iron_vein", "lubricant_vein",
            "magnetite_vein_ow", "mineral_sand_vein", "nickel_vein", "salts_vein", "oilsands_vein", "copper_vein",
            "diamond_vein", "lapis_vein", "manganese_vein_ow", "mica_vein", "olivine_vein", "redstone_vein_ow",
            "sapphire_vein");

    @GameTest(template = "empty")
    public static void defaultWorldKeepsOriginalVeins(GameTestHelper helper) {
        helper.assertTrue(WorldGeneratorUtils.getVeinDimension(helper.getLevel()) == Level.OVERWORLD,
                "A world of the default type must use the overworld veins");
        assertEquals(helper, "default world veins", NORMAL_VEINS, veinsOf(Level.OVERWORLD));
        helper.assertFalse(WorldGenLayers.PLACER.isApplicableForLevel(Level.OVERWORLD.location()),
                "The placer layer must not exist in the default world type");
        helper.succeed();
    }

    /** Every layer of the deep world has veins, and every province has veins that are at home there. */
    @GameTest(template = "empty")
    public static void deepWorldHasItsOwnVeins(GameTestHelper helper) {
        Set<String> veins = veinsOf(GTDeepWorld.VEIN_DIMENSION);
        NORMAL_VEINS.forEach(vein -> helper.assertFalse(veins.contains(vein), vein + " is in the deep world"));

        Set<IWorldGenLayer> layers = new HashSet<>();
        Set<GeoProvince> provinces = EnumSet.noneOf(GeoProvince.class);
        for (GTOreDefinition vein : GTRegistries.ORE_VEINS) {
            if (!isIn(vein, GTDeepWorld.VEIN_DIMENSION)) continue;
            layers.add(vein.layer());
            provinces.addAll(vein.provinceBonuses().keySet());
            helper.assertTrue(vein.weight() > 0, "Every vein needs a small chance everywhere");
        }
        for (IWorldGenLayer layer : GTRegistries.WORLD_GEN_LAYERS.values()) {
            if (!layer.isApplicableForLevel(GTDeepWorld.VEIN_DIMENSION.location())) continue;
            helper.assertTrue(layers.contains(layer), "No veins in " + layer.getSerializedName());
        }
        assertEquals(helper, "provinces with veins", EnumSet.allOf(GeoProvince.class), provinces);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void deepPresetIsOfferedAndDeep(GameTestHelper helper) {
        RegistryAccess registries = helper.getLevel().registryAccess();
        helper.assertTrue(registries.registryOrThrow(Registries.WORLD_PRESET)
                .getHolderOrThrow(GTDeepWorld.WORLD_PRESET).is(WorldPresetTags.NORMAL),
                "The deep world type is missing on the world creation screen");

        LevelStem stem = overworld(registries, GTDeepWorld.WORLD_PRESET);
        helper.assertTrue(stem.type().is(GTDeepWorld.DIMENSION_TYPE), "Wrong dimension type");
        assertEquals(helper, "min Y", GTDeepWorld.MIN_Y, stem.type().value().minY());
        assertEquals(helper, "sea level", GTDeepWorld.SEA_LEVEL, stem.generator().getSeaLevel());
        assertEquals(helper, "bottom for vanilla features", GTDeepWorld.UPPER_MIN_Y, stem.generator().getMinY());
        helper.succeed();
    }

    /** Heights in vanilla data are meant for a sea level of 63 and have to follow the sea, but only there. */
    @GameTest(template = "empty")
    public static void absoluteHeightsFollowTheSea(GameTestHelper helper) {
        RegistryAccess registries = helper.getLevel().registryAccess();
        VerticalAnchor seaLevel = VerticalAnchor.absolute(63);
        for (var preset : List.of(WorldPresets.NORMAL, GTDeepWorld.WORLD_PRESET)) {
            LevelStem stem = overworld(registries, preset);
            var context = new WorldGenerationContext(stem.generator(), heights(stem));
            assertEquals(helper, "height in " + preset.location(), stem.generator().getSeaLevel(),
                    seaLevel.resolveY(context));
            assertEquals(helper, "fixed height", 63, seaLevel.resolveY(IHeightOffset.withoutOffset(context)));
        }
        helper.succeed();
    }

    /** Land has to be at about the same height above the sea as in vanilla, with higher mountains. */
    @GameTest(template = "empty")
    public static void deepTerrainIsAtTheNewSeaLevel(GameTestHelper helper) {
        RegistryAccess registries = helper.getLevel().registryAccess();
        int[] seaLevels = { 63, GTDeepWorld.SEA_LEVEL };
        double[] averages = new double[2];
        for (int w = 0; w < 2; w++) {
            LevelStem stem = overworld(registries, w == 0 ? WorldPresets.NORMAL : GTDeepWorld.WORLD_PRESET);
            RandomState random = random(registries, stem);
            for (int i = 0; i < 400; i++) {
                averages[w] += (stem.generator().getBaseHeight(i % 20 * 211, i / 20 * 211,
                        Heightmap.Types.WORLD_SURFACE_WG, heights(stem), random) - seaLevels[w]) / 400.0;
            }
        }
        helper.assertTrue(averages[1] > averages[0] - 4 && averages[1] < averages[0] * 1.5 + 8,
                "Average height above the sea: %.1f in vanilla, %.1f in the deep world".formatted(averages[0],
                        averages[1]));
        helper.succeed();
    }

    /** Below the vanilla bottom there are strata in the right order, open caves and no leaking fluids. */
    @GameTest(template = "empty")
    public static void deepRockIsLayeredAndDry(GameTestHelper helper) {
        RegistryAccess registries = helper.getLevel().registryAccess();
        LevelStem stem = overworld(registries, GTDeepWorld.WORLD_PRESET);
        RandomState random = random(registries, stem);
        DeepTerrain terrain = new DeepTerrain(random, new DeepGeology(random), GTDeepWorld.MIN_Y);
        var strata = GTDeepWorld.strata();

        int rock = 0, air = 0;
        int[] misplaced = new int[strata.size()];
        for (int i = 0; i < 144; i++) {
            ProtoChunk chunk = new ProtoChunk(new ChunkPos(i * 5, i * 3), UpgradeData.EMPTY, heights(stem),
                    registries.registryOrThrow(Registries.BIOME), null);
            terrain.fill(chunk);
            BlockPos corner = chunk.getPos().getWorldPosition();
            for (BlockPos pos : BlockPos.betweenClosed(corner.atY(GTDeepWorld.MAGMA_TOP),
                    corner.offset(15, GTDeepWorld.UPPER_MIN_Y - 1, 15))) {
                BlockState state = chunk.getBlockState(pos);
                if (state.isAir()) air++;
                else if (state.getFluidState().isEmpty()) rock++;
                else for (Direction side : Direction.values()) {
                    BlockPos neighbor = pos.relative(side);
                    boolean known = neighbor.getY() < GTDeepWorld.UPPER_MIN_Y &&
                            new ChunkPos(neighbor).equals(chunk.getPos());
                    helper.assertFalse(known && chunk.getBlockState(neighbor).isAir(), "Open fluid at " + pos);
                }
            }
            // The first two strata take their rocks from the province
            for (int s = 2; s < strata.size() - 1; s++) {
                int bottom = strata.get(s + 1).top();
                BlockState state = chunk.getBlockState(corner.atY((strata.get(s).top() + bottom) / 2));
                boolean expected = state == strata.get(s).rock() || state == strata.get(s).lens() || state.isAir() ||
                        !state.getFluidState().isEmpty();
                if (!expected) misplaced[s]++;
            }
        }
        helper.assertTrue(rock > 5 * air && air > 0, "Wrong amount of caves: %d rock, %d air".formatted(rock, air));
        for (int s = 0; s < strata.size(); s++) {
            // The boundaries are wavy, but the middle of a stratum belongs to it almost everywhere
            helper.assertTrue(misplaced[s] < 12, "Wrong rock in stratum %d: %d of 144".formatted(s, misplaced[s]));
        }
        helper.succeed();
    }

    private static Set<String> veinsOf(ResourceKey<Level> dimension) {
        return GTRegistries.ORE_VEINS.entries().stream()
                .filter(entry -> isIn(entry.getValue(), dimension))
                .map(Map.Entry::getKey)
                .filter(id -> id.getNamespace().equals(GTCEu.MOD_ID))
                .map(id -> id.getPath())
                .collect(Collectors.toSet());
    }

    private static boolean isIn(GTOreDefinition vein, ResourceKey<Level> dimension) {
        return vein.dimensionFilter().contains(dimension) && vein.layer().isApplicableForLevel(dimension.location());
    }

    private static LevelStem overworld(RegistryAccess registries, ResourceKey<WorldPreset> preset) {
        return registries.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(preset).overworld().orElseThrow();
    }

    private static LevelHeightAccessor heights(LevelStem stem) {
        return LevelHeightAccessor.create(stem.type().value().minY(), stem.type().value().height());
    }

    private static RandomState random(RegistryAccess registries, LevelStem stem) {
        return RandomState.create(((NoiseBasedChunkGenerator) stem.generator()).generatorSettings().value(),
                registries.lookupOrThrow(Registries.NOISE), SEED);
    }

    private static void assertEquals(GameTestHelper helper, String what, Object expected, Object actual) {
        helper.assertTrue(expected.equals(actual), "Wrong %s: expected %s, got %s".formatted(what, expected, actual));
    }
}
