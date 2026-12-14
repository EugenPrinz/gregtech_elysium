package com.gregtechceu.gtceu.common.worldgen;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.data.worldgen.GeoProvince;
import com.gregtechceu.gtceu.common.data.worldgen.GTDeepWorld;

import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.random.WeightedEntry;
import net.minecraft.util.random.WeightedRandom;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.synth.NormalNoise;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Which rock is where in the deep world: {@link GeoProvince provinces}, beds and the boundaries of the strata.
 */
public class DeepGeology {

    /** Vanilla has an ocean where the continentalness is lower than this. */
    private static final double OCEAN = -0.19;
    /** Vanilla erosion is low in the mountains. */
    private static final double MOUNTAINS = -0.1;

    /** The order of beds in a province repeats after this many. */
    private static final int BEDS = 256;

    private static final int CRUST = 0;
    private static final int SLATE = 1;

    private final List<GTDeepWorld.Stratum> strata = GTDeepWorld.strata();
    private final Map<GeoProvince, Beds> beds = new EnumMap<>(GeoProvince.class);
    private final DensityFunction continentalness, erosion;
    private final NormalNoise province, fold, boundary;

    private record Beds(GTDeepWorld.Bedding bedding, BlockState[] crust, BlockState[] slate) {}

    public DeepGeology(RandomState random) {
        this.continentalness = random.router().continents();
        this.erosion = random.router().erosion();
        this.province = random.getOrCreateNoise(GTDeepWorld.PROVINCE_NOISE);
        this.fold = random.getOrCreateNoise(GTDeepWorld.FOLD_NOISE);
        this.boundary = random.getOrCreateNoise(GTDeepWorld.STRATA_BOUNDARY_NOISE);

        var randoms = random.getOrCreateRandomFactory(GTCEu.id("deep_beds"));
        for (GeoProvince province : GeoProvince.values()) {
            var bedding = GTDeepWorld.bedding(province);
            beds.put(province, new Beds(bedding,
                    stack(bedding.rocks(), randoms.at(province.ordinal(), CRUST, 0)),
                    stack(slateRocks(bedding.rocks()), randoms.at(province.ordinal(), SLATE, 0))));
        }
    }

    private static BlockState[] stack(List<WeightedEntry.Wrapper<BlockState>> rocks, RandomSource random) {
        BlockState[] stack = new BlockState[BEDS];
        for (int i = 0; i < BEDS; i++) {
            stack[i] = WeightedRandom.getRandomItem(random, rocks).orElseThrow().getData();
        }
        return stack;
    }

    /** Below the crust more than half of the rock is deepslate, the rest are the province's own rocks. */
    private static List<WeightedEntry.Wrapper<BlockState>> slateRocks(List<WeightedEntry.Wrapper<BlockState>> crust) {
        List<WeightedEntry.Wrapper<BlockState>> rocks = new ArrayList<>(crust);
        rocks.removeIf(rock -> rock.getData().is(Blocks.STONE));
        int weight = rocks.stream().mapToInt(rock -> rock.getWeight().asInt()).sum();
        rocks.add(WeightedEntry.wrap(Blocks.DEEPSLATE.defaultBlockState(), weight * 3 / 2));
        return rocks;
    }

    public GeoProvince provinceAt(int x, int z) {
        var position = new DensityFunction.SinglePointContext(x, 0, z);
        return classify(continentalness.compute(position), erosion.compute(position), province.getValue(x, 0, z));
    }

    private static GeoProvince classify(double continentalness, double erosion, double province) {
        if (continentalness < OCEAN) return GeoProvince.OCEAN_FLOOR;
        if (erosion < MOUNTAINS) return province > 0 ? GeoProvince.VOLCANIC_BELT : GeoProvince.FOLD_BELT;
        return province > 0 ? GeoProvince.SEDIMENTARY_BASIN : GeoProvince.GRANITE_SHIELD;
    }

    /** Gives the vanilla part of a chunk the rocks of its province. */
    public void replaceUpperRocks(ChunkAccess chunk) {
        ChunkRocks rocks = null;
        LevelChunkSection[] sections = chunk.getSections();
        for (int i = chunk.getSectionIndex(GTDeepWorld.UPPER_MIN_Y); i < sections.length; i++) {
            LevelChunkSection section = sections[i];
            if (!section.maybeHas(DeepGeology::isPlainRock)) continue;
            if (rocks == null) rocks = new ChunkRocks(chunk.getPos().getMinBlockX(), chunk.getPos().getMinBlockZ());

            int bottom = chunk.getSectionYFromSectionIndex(i) << 4;
            for (int y = 0; y < 16; y++) {
                for (int x = 0; x < 16; x++) {
                    for (int z = 0; z < 16; z++) {
                        if (isPlainRock(section.getBlockState(x, y, z))) {
                            int stratum = rocks.stratumAt(x, bottom + y, z);
                            section.setBlockState(x, y, z, rocks.beddedRock(stratum, x, bottom + y, z), false);
                        }
                    }
                }
            }
        }
    }

    private static boolean isPlainRock(BlockState state) {
        return state.is(Blocks.STONE) || state.is(Blocks.DEEPSLATE);
    }

    /** Everything about the rocks of a chunk that does not depend on the height. X and Z are inside of the chunk. */
    public class ChunkRocks {

        private final Beds[] columnBeds = new Beds[256];
        private final int[] folds = new int[256];
        private final int[][] tops = new int[256][strata.size()];

        public ChunkRocks(int minX, int minZ) {
            // These change slowly. Interpolating them between the corners of the chunk is enough
            double[] continents = new double[4], erosions = new double[4];
            for (int i = 0; i < 4; i++) {
                var corner = new DensityFunction.SinglePointContext(minX + (i & 1) * 16, 0, minZ + (i >> 1) * 16);
                continents[i] = continentalness.compute(corner);
                erosions[i] = erosion.compute(corner);
            }
            for (int column = 0; column < 256; column++) {
                int inX = column >> 4, inZ = column & 15;
                int x = minX + inX, z = minZ + inZ;
                columnBeds[column] = beds.get(classify(
                        Mth.lerp2(inX / 16.0, inZ / 16.0, continents[0], continents[1], continents[2], continents[3]),
                        Mth.lerp2(inX / 16.0, inZ / 16.0, erosions[0], erosions[1], erosions[2], erosions[3]),
                        province.getValue(x, 0, z)));
                folds[column] = Mth.floor(fold.getValue(x, 0, z) * columnBeds[column].bedding.foldHeight());
                for (int i = 0; i < strata.size(); i++) {
                    // The offset makes the boundaries independent of each other
                    double wave = Mth.clamp(boundary.getValue(x, i * 1000.0, z), -1.5, 1.5);
                    tops[column][i] = Mth.floor(strata.get(i).top() + wave * strata.get(i).wave());
                }
            }
        }

        public int stratumAt(int x, int y, int z) {
            int[] tops = this.tops[x << 4 | z];
            int index = 0;
            while (index + 1 < tops.length && y < tops[index + 1]) index++;
            return index;
        }

        /** Whether the rocks of the stratum come from the province instead of the stratum. */
        public boolean isBedded(int stratum) {
            return stratum <= SLATE;
        }

        public BlockState beddedRock(int stratum, int x, int y, int z) {
            Beds beds = columnBeds[x << 4 | z];
            int bed = Math.floorMod(Math.floorDiv(y + folds[x << 4 | z], beds.bedding.thickness()), BEDS);
            return stratum == CRUST ? beds.crust[bed] : beds.slate[bed];
        }
    }
}
