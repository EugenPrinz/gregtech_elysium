package com.gregtechceu.gtceu.common.data.worldgen;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.data.worldgen.GeoProvince;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.worldgen.DeepChunkGenerator;

import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.BootstapContext;
import net.minecraft.data.worldgen.SurfaceRuleData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.random.WeightedEntry;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.dimension.BuiltinDimensionTypes;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.presets.WorldPreset;
import net.minecraft.world.level.levelgen.synth.NormalNoise;

import java.util.List;
import java.util.Map;
import java.util.OptionalLong;

/**
 * The "deep" world type: an overworld with the sea at Y = {@value #SEA_LEVEL} that goes down to Y = {@value #MIN_Y},
 * see docs/design/deep-world.md.
 * <p>
 * Down to Y = {@value #UPPER_MIN_Y} the vanilla generator works with functions moved down to the lower sea. Below is
 * {@link com.gregtechceu.gtceu.common.worldgen.DeepTerrain}. The rocks come from {@link #strata()} and
 * {@link #bedding(GeoProvince)}.
 */
public class GTDeepWorld {

    public static final int MIN_Y = -1280;
    public static final int MAX_Y = 320;
    public static final int SEA_LEVEL = 0;
    /** What to add to a height that is meant for the vanilla sea level of 63. */
    public static final int HEIGHT_OFFSET = SEA_LEVEL - 63;
    /** The bottom of the part that the vanilla generator fills. Vanilla features take it for the bottom of the world. */
    public static final int UPPER_MIN_Y = -128;

    /** The magma zone begins below this height. */
    public static final int MAGMA_TOP = -1024;
    /** The lava sea of the magma zone. Every open space below this height holds lava. */
    public static final int LAVA_LEVEL = -1130;
    /** Flooded caves above this height hold water, below it lava. */
    public static final int WATER_MIN_Y = -620;
    /** Vertical distance between two horizons of wide winding tunnels. Vanilla has one horizon. */
    public static final int TUNNEL_HORIZON_SPACING = 192;

    /** Mountains are this much higher than in vanilla. The lower sea leaves room for them. */
    private static final double MOUNTAIN_SCALE = 1.35;

    private static final ResourceLocation DEEP_OVERWORLD = GTCEu.id("deep_overworld");

    // spotless:off
    public static final ResourceKey<DimensionType> DIMENSION_TYPE = ResourceKey.create(Registries.DIMENSION_TYPE, DEEP_OVERWORLD);
    public static final ResourceKey<NoiseGeneratorSettings> NOISE_SETTINGS = ResourceKey.create(Registries.NOISE_SETTINGS, DEEP_OVERWORLD);
    public static final ResourceKey<WorldPreset> WORLD_PRESET = ResourceKey.create(Registries.WORLD_PRESET, GTCEu.id("deep"));

    /**
     * The dimension key that ore veins and worldgen layers use to select the deep overworld.
     * <p>
     * No level has this key: the level itself is {@code minecraft:overworld} in both world types.
     * See {@link com.gregtechceu.gtceu.api.data.worldgen.WorldGeneratorUtils#getVeinDimension}.
     */
    public static final ResourceKey<Level> VEIN_DIMENSION = ResourceKey.create(Registries.DIMENSION, DEEP_OVERWORLD);

    /** Where caves exist at all. They get rarer with depth. */
    public static final ResourceKey<NormalNoise.NoiseParameters> CAVE_PRESENCE_NOISE = noise("deep/cave_presence");
    /** Faults are where this noise is close to 0. */
    public static final ResourceKey<NormalNoise.NoiseParameters> FAULT_NOISE = noise("deep/fault");
    /** Regions that have faults. */
    public static final ResourceKey<NormalNoise.NoiseParameters> FAULT_PRESENCE_NOISE = noise("deep/fault_presence");
    /** Waves in the boundary between two strata. */
    public static final ResourceKey<NormalNoise.NoiseParameters> STRATA_BOUNDARY_NOISE = noise("deep/strata_boundary");
    /** Lenses of the second rock in a stratum. */
    public static final ResourceKey<NormalNoise.NoiseParameters> STRATA_LENS_NOISE = noise("deep/strata_lens");
    /** Flooded caves. */
    public static final ResourceKey<NormalNoise.NoiseParameters> FLUID_POCKET_NOISE = noise("deep/fluid_pocket");
    /** Roof, floor and columns of the halls in the magma zone. */
    public static final ResourceKey<NormalNoise.NoiseParameters> MAGMA_HALL_NOISE = noise("deep/magma_hall");
    /** Folds in the beds of the crust. */
    public static final ResourceKey<NormalNoise.NoiseParameters> FOLD_NOISE = noise("deep/fold");
    /** Tells apart the two provinces of the mountains and the two of the plains. */
    public static final ResourceKey<NormalNoise.NoiseParameters> PROVINCE_NOISE = noise("deep/province");

    private static final ResourceKey<DensityFunction> Y = function("minecraft:y");
    private static final ResourceKey<DensityFunction> SHIFT_X = function("minecraft:shift_x");
    private static final ResourceKey<DensityFunction> SHIFT_Z = function("minecraft:shift_z");
    private static final ResourceKey<DensityFunction> CONTINENTS = function("minecraft:overworld/continents");
    private static final ResourceKey<DensityFunction> EROSION = function("minecraft:overworld/erosion");
    private static final ResourceKey<DensityFunction> RIDGES = function("minecraft:overworld/ridges");
    private static final ResourceKey<DensityFunction> OFFSET = function("minecraft:overworld/offset");
    private static final ResourceKey<DensityFunction> FACTOR = function("minecraft:overworld/factor");
    private static final ResourceKey<DensityFunction> JAGGEDNESS = function("minecraft:overworld/jaggedness");
    private static final ResourceKey<DensityFunction> BASE_3D_NOISE = function("minecraft:overworld/base_3d_noise");
    private static final ResourceKey<DensityFunction> PILLARS = function("minecraft:overworld/caves/pillars");
    private static final ResourceKey<DensityFunction> SPAGHETTI_ROUGHNESS = function("minecraft:overworld/caves/spaghetti_roughness_function");
    private static final ResourceKey<DensityFunction> SPAGHETTI_2D_THICKNESS = function("minecraft:overworld/caves/spaghetti_2d_thickness_modulator");

    private static final ResourceKey<DensityFunction> DEPTH = function("gtceu:deep/depth");
    private static final ResourceKey<DensityFunction> SLOPED_CHEESE = function("gtceu:deep/sloped_cheese");
    private static final ResourceKey<DensityFunction> ENTRANCES = function("gtceu:deep/caves/entrances");
    private static final ResourceKey<DensityFunction> SPAGHETTI_2D = function("gtceu:deep/caves/spaghetti_2d");
    private static final ResourceKey<DensityFunction> NOODLE = function("gtceu:deep/caves/noodle");
    // spotless:on

    /**
     * A layer of rock.
     *
     * @param top  the height of its upper boundary, on average
     * @param wave how far the boundary strays from it in a typical wave
     * @param rock the main rock
     * @param lens the rock of the flat lenses in it. The first two strata have none,
     *             their rocks come from the {@link #bedding(GeoProvince) province} instead
     */
    public record Stratum(int top, int wave, BlockState rock, BlockState lens) {}

    /**
     * The rocks of a province in the crust, stacked in beds.
     *
     * @param foldHeight how far folds move the beds up and down. High folds make the beds steep
     * @param thickness  the thickness of a bed in blocks
     * @param rocks      the rocks and how common they are. Stone is in every province, because everybody needs it
     */
    public record Bedding(int foldHeight, int thickness, List<WeightedEntry.Wrapper<BlockState>> rocks) {}

    /** From top to bottom. */
    public static List<Stratum> strata() {
        BlockState stone = Blocks.STONE.defaultBlockState();
        BlockState deepslate = Blocks.DEEPSLATE.defaultBlockState();
        BlockState basalt = Blocks.BASALT.defaultBlockState();
        return List.of(
                new Stratum(MAX_Y, 0, stone, stone),
                new Stratum(-60, 15, deepslate, deepslate),
                new Stratum(-240, 40, Blocks.TUFF.defaultBlockState(), Blocks.ANDESITE.defaultBlockState()),
                new Stratum(-430, 40, Blocks.DIORITE.defaultBlockState(), basalt),
                new Stratum(-620, 40, GTBlocks.RED_GRANITE.getDefaultState(), Blocks.GRANITE.defaultBlockState()),
                new Stratum(-810, 40, GTBlocks.PERIDOTITE.getDefaultState(), basalt),
                new Stratum(MAGMA_TOP, 10, Blocks.BLACKSTONE.defaultBlockState(), basalt));
    }

    public static Bedding bedding(GeoProvince province) {
        var stone = WeightedEntry.wrap(Blocks.STONE.defaultBlockState(), 3);
        return switch (province) {
            case SEDIMENTARY_BASIN -> new Bedding(10, 6, List.of(stone,
                    WeightedEntry.wrap(GTBlocks.LIMESTONE.getDefaultState(), 4),
                    WeightedEntry.wrap(GTBlocks.SHALE.getDefaultState(), 3)));
            case VOLCANIC_BELT -> new Bedding(24, 10, List.of(stone,
                    WeightedEntry.wrap(Blocks.ANDESITE.defaultBlockState(), 4),
                    WeightedEntry.wrap(Blocks.TUFF.defaultBlockState(), 2),
                    WeightedEntry.wrap(Blocks.BASALT.defaultBlockState(), 1)));
            case GRANITE_SHIELD -> new Bedding(140, 22, List.of(stone,
                    WeightedEntry.wrap(Blocks.GRANITE.defaultBlockState(), 5),
                    WeightedEntry.wrap(GTBlocks.GNEISS.getDefaultState(), 2)));
            case FOLD_BELT -> new Bedding(90, 8, List.of(stone,
                    WeightedEntry.wrap(GTBlocks.GNEISS.getDefaultState(), 4),
                    WeightedEntry.wrap(GTBlocks.MARBLE.getDefaultState(), 3)));
            case OCEAN_FLOOR -> new Bedding(40, 16, List.of(stone,
                    WeightedEntry.wrap(Blocks.BASALT.defaultBlockState(), 5)));
        };
    }

    /** Whether the level is an overworld of the deep world type. Its own key is {@code minecraft:overworld}. */
    public static boolean isDeep(Level level) {
        return level.dimensionTypeId() == DIMENSION_TYPE;
    }

    public static void bootstrapDimensionType(BootstapContext<DimensionType> ctx) {
        // Same as the vanilla overworld, apart from the height
        ctx.register(DIMENSION_TYPE, new DimensionType(OptionalLong.empty(), true, false, false, true, 1.0, true, false,
                MIN_Y, MAX_Y - MIN_Y, MAX_Y - MIN_Y, BlockTags.INFINIBURN_OVERWORLD,
                BuiltinDimensionTypes.OVERWORLD_EFFECTS, 0.0f,
                new DimensionType.MonsterSettings(false, true, UniformInt.of(0, 7), 0)));
    }

    public static void bootstrapNoiseSettings(BootstapContext<NoiseGeneratorSettings> ctx) {
        ctx.register(NOISE_SETTINGS, new NoiseGeneratorSettings(
                NoiseSettings.create(UPPER_MIN_Y, MAX_Y - UPPER_MIN_Y, 1, 2),
                Blocks.STONE.defaultBlockState(), Blocks.WATER.defaultBlockState(),
                noiseRouter(ctx.lookup(Registries.DENSITY_FUNCTION), ctx.lookup(Registries.NOISE)),
                SurfaceRuleData.overworldLike(true, false, false),
                new OverworldBiomeBuilder().spawnTarget(),
                SEA_LEVEL, false, true, false, false));
    }

    public static void bootstrapWorldPreset(BootstapContext<WorldPreset> ctx) {
        var dimensionTypes = ctx.lookup(Registries.DIMENSION_TYPE);
        var noiseSettings = ctx.lookup(Registries.NOISE_SETTINGS);
        var biomeParameters = ctx.lookup(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST);

        LevelStem overworld = new LevelStem(dimensionTypes.getOrThrow(DIMENSION_TYPE), new DeepChunkGenerator(
                MultiNoiseBiomeSource.createFromPreset(
                        biomeParameters.getOrThrow(MultiNoiseBiomeSourceParameterLists.OVERWORLD)),
                noiseSettings.getOrThrow(NOISE_SETTINGS)));
        LevelStem nether = new LevelStem(dimensionTypes.getOrThrow(BuiltinDimensionTypes.NETHER),
                new NoiseBasedChunkGenerator(
                        MultiNoiseBiomeSource.createFromPreset(
                                biomeParameters.getOrThrow(MultiNoiseBiomeSourceParameterLists.NETHER)),
                        noiseSettings.getOrThrow(NoiseGeneratorSettings.NETHER)));
        LevelStem end = new LevelStem(dimensionTypes.getOrThrow(BuiltinDimensionTypes.END),
                new NoiseBasedChunkGenerator(TheEndBiomeSource.create(ctx.lookup(Registries.BIOME)),
                        noiseSettings.getOrThrow(NoiseGeneratorSettings.END)));

        ctx.register(WORLD_PRESET, new WorldPreset(
                Map.of(LevelStem.OVERWORLD, overworld, LevelStem.NETHER, nether, LevelStem.END, end)));
    }

    public static void bootstrapNoises(BootstapContext<NormalNoise.NoiseParameters> ctx) {
        ctx.register(CAVE_PRESENCE_NOISE, new NormalNoise.NoiseParameters(-7, 1.0, 1.0));
        ctx.register(FAULT_NOISE, new NormalNoise.NoiseParameters(-8, 1.0, 0.5, 0.0, 0.1));
        ctx.register(FAULT_PRESENCE_NOISE, new NormalNoise.NoiseParameters(-9, 1.0));
        ctx.register(STRATA_BOUNDARY_NOISE, new NormalNoise.NoiseParameters(-8, 1.0, 1.0, 0.5, 0.0, 0.25, 0.25));
        ctx.register(STRATA_LENS_NOISE, new NormalNoise.NoiseParameters(-6, 1.0, 1.0, 0.5));
        ctx.register(FLUID_POCKET_NOISE, new NormalNoise.NoiseParameters(-6, 1.0));
        ctx.register(MAGMA_HALL_NOISE, new NormalNoise.NoiseParameters(-6, 1.0, 0.5, 0.25));
        ctx.register(FOLD_NOISE, new NormalNoise.NoiseParameters(-7, 1.0, 0.5, 0.0, 0.05));
        ctx.register(PROVINCE_NOISE, new NormalNoise.NoiseParameters(-10, 1.0, 1.0, 0.0, 0.0, 0.2));
    }

    /// Vanilla functions that contain a height, moved down to the lower sea.
    /// The noise in them is not moved, so terrain differs from a normal world with the same seed.
    public static void bootstrapDensityFunctions(BootstapContext<DensityFunction> ctx) {
        var functions = ctx.lookup(Registries.DENSITY_FUNCTION);
        var noises = ctx.lookup(Registries.NOISE);

        // `NoiseRouterData.registerTerrainNoises`. A slope of 1 per 128 blocks, so that terrain is at
        // sea level + 128 * (offset + 0.508). Offsets that are more than 20 blocks above the sea are stretched.
        double seaOffset = -0.508;
        DensityFunction offset = get(functions, OFFSET);
        DensityFunction mountains = DensityFunctions.max(DensityFunctions.constant(0), DensityFunctions.mul(
                DensityFunctions.constant(MOUNTAIN_SCALE - 1),
                DensityFunctions.add(DensityFunctions.constant(-seaOffset - 20 / 128.0), offset)));
        double top = 1.5 - (MAX_Y - (-64 + HEIGHT_OFFSET)) / 128.0;
        DensityFunction depth = new DensityFunctions.HolderHolder(ctx.register(DEPTH, DensityFunctions.add(
                DensityFunctions.yClampedGradient(-64 + HEIGHT_OFFSET, MAX_Y, 1.5, top),
                DensityFunctions.flatCache(DensityFunctions.add(offset, mountains)))));
        DensityFunction jaggedness = DensityFunctions.mul(get(functions, JAGGEDNESS),
                DensityFunctions.noise(noises.getOrThrow(Noises.JAGGED), 1500.0, 0.0).halfNegative());
        ctx.register(SLOPED_CHEESE, DensityFunctions.add(
                gradientDensity(DensityFunctions.add(depth, jaggedness), get(functions, FACTOR)),
                get(functions, BASE_3D_NOISE)));

        // `NoiseRouterData.entrances`
        DensityFunction rarity = DensityFunctions
                .cacheOnce(DensityFunctions.noise(noises.getOrThrow(Noises.SPAGHETTI_3D_RARITY), 2.0, 1.0));
        DensityFunction tunnels = DensityFunctions.add(
                DensityFunctions.max(
                        DensityFunctions.weirdScaledSampler(rarity, noises.getOrThrow(Noises.SPAGHETTI_3D_1),
                                DensityFunctions.WeirdScaledSampler.RarityValueMapper.TYPE1),
                        DensityFunctions.weirdScaledSampler(rarity, noises.getOrThrow(Noises.SPAGHETTI_3D_2),
                                DensityFunctions.WeirdScaledSampler.RarityValueMapper.TYPE1)),
                DensityFunctions.mappedNoise(noises.getOrThrow(Noises.SPAGHETTI_3D_THICKNESS), -0.065, -0.088))
                .clamp(-1.0, 1.0);
        ctx.register(ENTRANCES, DensityFunctions.cacheOnce(DensityFunctions.min(
                DensityFunctions.add(
                        DensityFunctions.add(DensityFunctions.noise(noises.getOrThrow(Noises.CAVE_ENTRANCE), 0.75, 0.5),
                                DensityFunctions.constant(0.37)),
                        DensityFunctions.yClampedGradient(-10 + HEIGHT_OFFSET, 30 + HEIGHT_OFFSET, 0.3, 0.0)),
                DensityFunctions.add(get(functions, SPAGHETTI_ROUGHNESS), tunnels))));

        // `NoiseRouterData.spaghetti2D`
        DensityFunction thickness = get(functions, SPAGHETTI_2D_THICKNESS);
        DensityFunction distance = DensityFunctions.add(
                DensityFunctions.mappedNoise(noises.getOrThrow(Noises.SPAGHETTI_2D_ELEVATION), 0.0, -8.0, 8.0),
                DensityFunctions.yClampedGradient(-64 + HEIGHT_OFFSET, 320 + HEIGHT_OFFSET, 8.0, -40.0)).abs();
        ctx.register(SPAGHETTI_2D, DensityFunctions.max(
                DensityFunctions.add(
                        DensityFunctions.weirdScaledSampler(
                                DensityFunctions.noise(noises.getOrThrow(Noises.SPAGHETTI_2D_MODULATOR), 2.0, 1.0),
                                noises.getOrThrow(Noises.SPAGHETTI_2D),
                                DensityFunctions.WeirdScaledSampler.RarityValueMapper.TYPE2),
                        DensityFunctions.mul(DensityFunctions.constant(0.083), thickness)),
                DensityFunctions.add(distance, thickness).cube()).clamp(-1.0, 1.0));

        // `NoiseRouterData.noodle`
        double scale = 2.6666666666666665;
        DensityFunction ridgeA = noodle(functions,
                DensityFunctions.noise(noises.getOrThrow(Noises.NOODLE_RIDGE_A), scale, scale), 0);
        DensityFunction ridgeB = noodle(functions,
                DensityFunctions.noise(noises.getOrThrow(Noises.NOODLE_RIDGE_B), scale, scale), 0);
        ctx.register(NOODLE, DensityFunctions.rangeChoice(
                noodle(functions, DensityFunctions.noise(noises.getOrThrow(Noises.NOODLE), 1.0, 1.0), -1),
                -1000000.0, 0.0, DensityFunctions.constant(64.0),
                DensityFunctions.add(
                        noodle(functions, DensityFunctions.mappedNoise(noises.getOrThrow(Noises.NOODLE_THICKNESS),
                                1.0, 1.0, -0.05, -0.1), 0),
                        DensityFunctions.mul(DensityFunctions.constant(1.5),
                                DensityFunctions.max(ridgeA.abs(), ridgeB.abs())))));
    }

    private static DensityFunction noodle(HolderGetter<DensityFunction> functions, DensityFunction function,
                                          int otherwise) {
        return DensityFunctions.interpolated(DensityFunctions.rangeChoice(get(functions, Y), -60 + HEIGHT_OFFSET,
                MAX_Y + 1, function, DensityFunctions.constant(otherwise)));
    }

    /// `NoiseRouterData.noiseGradientDensity`
    private static DensityFunction gradientDensity(DensityFunction depth, DensityFunction factor) {
        return DensityFunctions.mul(DensityFunctions.constant(4.0),
                DensityFunctions.mul(depth, factor).quarterNegative());
    }

    /// The vanilla overworld router (`NoiseRouterData.overworld`) with moved functions and without its bottom:
    /// terrain does not turn solid at the lower end, where the deep part continues it.
    private static NoiseRouter noiseRouter(HolderGetter<DensityFunction> functions,
                                           HolderGetter<NormalNoise.NoiseParameters> noises) {
        DensityFunction shiftX = get(functions, SHIFT_X);
        DensityFunction shiftZ = get(functions, SHIFT_Z);
        DensityFunction depth = get(functions, DEPTH);
        DensityFunction slopedCheese = get(functions, SLOPED_CHEESE);

        DensityFunction nearSurface = DensityFunctions.min(slopedCheese,
                DensityFunctions.mul(DensityFunctions.constant(5.0), get(functions, ENTRANCES)));
        DensityFunction terrain = DensityFunctions.rangeChoice(slopedCheese, -1000000.0, 1.5625, nearSurface,
                underground(functions, noises, slopedCheese));
        DensityFunction finalDensity = DensityFunctions.min(
                DensityFunctions.mul(DensityFunctions.interpolated(DensityFunctions.blendDensity(slide(terrain))),
                        DensityFunctions.constant(0.64)).squeeze(),
                get(functions, NOODLE));

        // Only biomes and aquifers read this. Below the vanilla part the biomes of the surface win at a depth of 1.0,
        // otherwise the deep dark would fill whole columns.
        DensityFunction biomeDepth = DensityFunctions.rangeChoice(get(functions, Y), UPPER_MIN_Y, 1000000.0,
                depth, DensityFunctions.constant(1.0));
        // Aquifers ask for the lava noise at a 40th of the height. Vanilla has lava from 73 blocks below the sea on
        DensityFunction lava = DensityFunctions.rangeChoice(get(functions, Y), -1000000.0, -1.5,
                DensityFunctions.noise(noises.getOrThrow(Noises.AQUIFER_LAVA)), DensityFunctions.zero());

        return new NoiseRouter(
                DensityFunctions.noise(noises.getOrThrow(Noises.AQUIFER_BARRIER), 0.5),
                DensityFunctions.noise(noises.getOrThrow(Noises.AQUIFER_FLUID_LEVEL_FLOODEDNESS), 0.67),
                DensityFunctions.noise(noises.getOrThrow(Noises.AQUIFER_FLUID_LEVEL_SPREAD), 0.7142857142857143),
                lava,
                DensityFunctions.shiftedNoise2d(shiftX, shiftZ, 0.25, noises.getOrThrow(Noises.TEMPERATURE)),
                DensityFunctions.shiftedNoise2d(shiftX, shiftZ, 0.25, noises.getOrThrow(Noises.VEGETATION)),
                get(functions, CONTINENTS), get(functions, EROSION), biomeDepth, get(functions, RIDGES),
                slide(DensityFunctions.add(
                        gradientDensity(depth, DensityFunctions.cache2d(get(functions, FACTOR))),
                        DensityFunctions.constant(-0.703125)).clamp(-64.0, 64.0)),
                finalDensity,
                // No large vanilla ore veins
                DensityFunctions.zero(), DensityFunctions.zero(), DensityFunctions.zero());
    }

    /// `NoiseRouterData.underground`. [com.gregtechceu.gtceu.common.worldgen.DeepTerrain] continues it further down.
    private static DensityFunction underground(HolderGetter<DensityFunction> functions,
                                               HolderGetter<NormalNoise.NoiseParameters> noises,
                                               DensityFunction slopedCheese) {
        DensityFunction layers = DensityFunctions.mul(DensityFunctions.constant(4.0),
                DensityFunctions.noise(noises.getOrThrow(Noises.CAVE_LAYER), 8.0).square());
        DensityFunction caverns = DensityFunctions.add(
                DensityFunctions.add(DensityFunctions.constant(0.27),
                        DensityFunctions.noise(noises.getOrThrow(Noises.CAVE_CHEESE), 0.6666666666666666))
                        .clamp(-1.0, 1.0),
                DensityFunctions.add(DensityFunctions.constant(1.5),
                        DensityFunctions.mul(DensityFunctions.constant(-0.64), slopedCheese)).clamp(0.0, 0.5));
        DensityFunction caves = DensityFunctions.min(
                DensityFunctions.min(DensityFunctions.add(layers, caverns), get(functions, ENTRANCES)),
                DensityFunctions.add(get(functions, SPAGHETTI_2D), get(functions, SPAGHETTI_ROUGHNESS)));
        DensityFunction pillars = get(functions, PILLARS);
        return DensityFunctions.max(caves, DensityFunctions.rangeChoice(pillars, -1000000.0, 0.03,
                DensityFunctions.constant(-1000000.0), pillars));
    }

    /// The upper half of `NoiseRouterData.slideOverworld`: fades terrain into air at the top.
    private static DensityFunction slide(DensityFunction density) {
        DensityFunction top = DensityFunctions.yClampedGradient(MAX_Y - 56, MAX_Y - 40, 1.0, 0.0);
        return DensityFunctions.lerp(top, -0.078125, density);
    }

    private static ResourceKey<NormalNoise.NoiseParameters> noise(String name) {
        return ResourceKey.create(Registries.NOISE, GTCEu.id(name));
    }

    private static ResourceKey<DensityFunction> function(String id) {
        return ResourceKey.create(Registries.DENSITY_FUNCTION, new ResourceLocation(id));
    }

    private static DensityFunction get(HolderGetter<DensityFunction> functions, ResourceKey<DensityFunction> key) {
        return new DensityFunctions.HolderHolder(functions.getOrThrow(key));
    }
}
