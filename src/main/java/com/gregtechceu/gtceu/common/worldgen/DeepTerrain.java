package com.gregtechceu.gtceu.common.worldgen;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.common.data.worldgen.GTDeepWorld;

import net.minecraft.core.SectionPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.levelgen.Noises;
import net.minecraft.world.level.levelgen.PositionalRandomFactory;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.synth.NormalNoise;

import java.util.List;

/**
 * Fills a chunk of the deep world below Y = {@value GTDeepWorld#UPPER_MIN_Y}: strata, caves, faults and
 * the magma zone.
 * <p>
 * Vanilla asks every block for its density and its aquifer. Almost everything down here is solid rock, so this class
 * samples noise at the corners of vanilla's 4x8x4 cells only, creates a section from a single rock
 * and then touches just the blocks that differ from it.
 * <p>
 * At the border the cave noise is the same as in vanilla, so caves continue downwards without a seam.
 */
public class DeepTerrain {

    private static final int CELL_WIDTH = 4;
    private static final int CELL_HEIGHT = 8;
    private static final int CELLS = 16 / CELL_WIDTH;

    /** Lens noise above this is lens rock. */
    private static final double LENS_THRESHOLD = 0.2;
    /** In the magma zone lens noise below this is a magma block. */
    private static final double MAGMA_THRESHOLD = -0.45;
    /** Caves are flooded where the fluid noise is above this. */
    private static final double FLUID_THRESHOLD = 0.5;
    /** Caves around a flooded one are walled off where the fluid noise is this close to the threshold. */
    private static final double FLUID_WALL = 0.2;

    private final RandomState random;
    private final int minY;
    private final DeepGeology geology;
    private final List<GTDeepWorld.Stratum> strata = GTDeepWorld.strata();
    private final PositionalRandomFactory bedrockRandom;

    private final NormalNoise cavePresence, fault, faultPresence, lens, fluid, magmaHall;
    private final NormalNoise caveLayer, caveCheese, caveEntrance;
    private final NormalNoise tunnelRarity, tunnelThickness, tunnelA, tunnelB, roughness, roughnessModulator;
    private final NormalNoise wideTunnel, wideTunnelModulator, wideTunnelElevation, wideTunnelThickness;
    private final NormalNoise pillar, pillarRareness, pillarThickness;

    public DeepTerrain(RandomState random, DeepGeology geology, int minY) {
        this.random = random;
        this.geology = geology;
        this.minY = minY;
        this.bedrockRandom = random.getOrCreateRandomFactory(GTCEu.id("deep_bedrock"));

        this.cavePresence = random.getOrCreateNoise(GTDeepWorld.CAVE_PRESENCE_NOISE);
        this.fault = random.getOrCreateNoise(GTDeepWorld.FAULT_NOISE);
        this.faultPresence = random.getOrCreateNoise(GTDeepWorld.FAULT_PRESENCE_NOISE);
        this.magmaHall = random.getOrCreateNoise(GTDeepWorld.MAGMA_HALL_NOISE);
        this.lens = random.getOrCreateNoise(GTDeepWorld.STRATA_LENS_NOISE);
        this.fluid = random.getOrCreateNoise(GTDeepWorld.FLUID_POCKET_NOISE);

        this.caveLayer = random.getOrCreateNoise(Noises.CAVE_LAYER);
        this.caveCheese = random.getOrCreateNoise(Noises.CAVE_CHEESE);
        this.caveEntrance = random.getOrCreateNoise(Noises.CAVE_ENTRANCE);
        this.tunnelRarity = random.getOrCreateNoise(Noises.SPAGHETTI_3D_RARITY);
        this.tunnelThickness = random.getOrCreateNoise(Noises.SPAGHETTI_3D_THICKNESS);
        this.tunnelA = random.getOrCreateNoise(Noises.SPAGHETTI_3D_1);
        this.tunnelB = random.getOrCreateNoise(Noises.SPAGHETTI_3D_2);
        this.roughness = random.getOrCreateNoise(Noises.SPAGHETTI_ROUGHNESS);
        this.roughnessModulator = random.getOrCreateNoise(Noises.SPAGHETTI_ROUGHNESS_MODULATOR);
        this.wideTunnel = random.getOrCreateNoise(Noises.SPAGHETTI_2D);
        this.wideTunnelModulator = random.getOrCreateNoise(Noises.SPAGHETTI_2D_MODULATOR);
        this.wideTunnelElevation = random.getOrCreateNoise(Noises.SPAGHETTI_2D_ELEVATION);
        this.wideTunnelThickness = random.getOrCreateNoise(Noises.SPAGHETTI_2D_THICKNESS);
        this.pillar = random.getOrCreateNoise(Noises.PILLAR);
        this.pillarRareness = random.getOrCreateNoise(Noises.PILLAR_RARENESS);
        this.pillarThickness = random.getOrCreateNoise(Noises.PILLAR_THICKNESS);
    }

    public boolean isFor(RandomState random, int minY) {
        return this.random == random && this.minY == minY;
    }

    public void fill(ChunkAccess chunk) {
        new ChunkFiller(chunk).fill();
    }

    /// Solid where positive
    private double density(Corners corners, int x, int y, int z) {
        double density = y > GTDeepWorld.MAGMA_TOP ? caves(x, y, z) : 1;
        if (corners.faultWidth > 0) density = Math.min(density, fault(corners.faultWidth, x, y, z));
        if (y < corners.hallTop + 16) density = Math.min(density, magmaZone(corners, x, y, z));
        return density;
    }

    /// `NoiseRouterData.underground`, where areas without caves appear with depth and grow
    private double caves(int x, int y, int z) {
        double depth = GTDeepWorld.UPPER_MIN_Y - y;
        double rarity = depth < 136 ? Mth.map(depth, 0, 136, -2.0, -0.35) : Mth.map(depth, 136, 800, -0.35, 0.3);
        double closed = 6 * (rarity - cavePresence.getValue(x, y, z));
        closed = Math.max(closed, Mth.clampedMap(y, GTDeepWorld.MAGMA_TOP, GTDeepWorld.MAGMA_TOP + 24, 1, 0));
        // All noise below together is never less than -1, so there is nothing left to compute
        if (closed >= 1) return 1;

        double layer = caveLayer.getValue(x, y * 8.0, z);
        // Caverns grow with depth, while the narrow tunnels do not
        double caves = 4 * layer * layer + depth * 0.0001 +
                Mth.clamp(0.27 - depth * 0.0002 + caveCheese.getValue(x, y * 0.6666666666666666, z), -1, 1);

        double rough = mapped(roughnessModulator.getValue(x, y, z), 0, -0.1) *
                (Math.abs(roughness.getValue(x, y, z)) - 0.4);
        double size = tunnelSize(tunnelRarity.getValue(x * 2.0, y, z * 2.0));
        double tunnel = Math.max(
                size * Math.abs(tunnelA.getValue(x / size, y / size, z / size)),
                size * Math.abs(tunnelB.getValue(x / size, y / size, z / size)));
        tunnel = Mth.clamp(tunnel + mapped(tunnelThickness.getValue(x, y, z), -0.065, -0.088), -1, 1);
        caves = Math.min(caves, rough + tunnel);
        caves = Math.min(caves, rough + wideTunnel(x, y, z));
        if (depth < 64) {
            // Belongs to cave entrances at the surface, but reaches down to the border. Fades out below it
            caves = Math.min(caves, caveEntrance.getValue(x * 0.75, y * 0.5, z * 0.75) + 0.67 + depth / 64);
        }

        if (caves < 1) {
            double thickness = mapped(pillarThickness.getValue(x, y, z), 0, 1.1);
            double pillars = (2 * pillar.getValue(x * 25.0, y * 0.3, z * 25.0) +
                    mapped(pillarRareness.getValue(x, y, z), 0, -2)) * thickness * thickness * thickness;
            if (pillars >= 0.03) caves = Math.max(caves, pillars);
        }
        return caves + Math.max(0, closed);
    }

    /// A long, deep crack. It follows the line where the noise is 0, and leans because the noise changes with height
    private double fault(double width, int x, int y, int z) {
        // Closed at the border to the vanilla part, open from 50 blocks below down to the magma zone
        width *= Mth.clampedMap(y, GTDeepWorld.UPPER_MIN_Y - 50, GTDeepWorld.UPPER_MIN_Y - 8, 1, 0);
        return width <= 0 ? 1 : Math.min(1, 10 * (Math.abs(fault.getValue(x, y * 0.15, z)) - width));
    }

    /// Halls with columns above a sea of lava, and chambers of lava in the rock under it
    private double magmaZone(Corners corners, int x, int y, int z) {
        double fromRoof = (y - corners.hallTop) / 8;
        double fromFloor = (corners.hallBottom - y) / 8;
        // The columns are thicker at both ends
        double middle = (y - (corners.hallTop + corners.hallBottom) / 2) / (corners.hallTop - corners.hallBottom) * 2;
        double columns = 6 * (corners.hallColumns - 0.5 + 0.35 * middle * middle);
        double hall = Math.max(Math.max(fromRoof, fromFloor), columns);

        double chambers = fromFloor < 2 ? 1 : 6 * (0.45 - fluid.getValue(x, y * 1.5, z));
        double nearBottom = Mth.clampedMap(y, minY + 8, minY + 48, 1, -1);
        return Mth.clamp(Math.min(hall, Math.max(chambers, nearBottom)), -1, 1);
    }

    /** What the densities of a column of corners have in common. */
    private class Corners {

        final double faultWidth, nearFault, hallTop, hallBottom, hallColumns;

        Corners(int x, int z) {
            double presence = faultPresence.getValue(x, 0, z);
            faultWidth = 0.045 * Mth.clampedMap(presence, 0.4, 0.6, 0, 1);
            // Reaches 1 before faults begin, and slowly enough to keep the walls of flooded caves thick
            nearFault = Mth.clampedMap(presence, 0.15, 0.38, 0, 1);
            // The offsets make the surfaces independent of each other
            hallTop = GTDeepWorld.MAGMA_TOP - 36 + 24 * magmaHall.getValue(x, 0, z);
            hallBottom = GTDeepWorld.LAVA_LEVEL - 16 + 22 * magmaHall.getValue(x, 1000, z);
            hallColumns = magmaHall.getValue(x * 2.0, 2000, z * 2.0);
        }
    }

    /// `NoiseRouterData.spaghetti2D`, whose tunnels follow one wavy surface near the top of the slate.
    /// Here the surface repeats every [GTDeepWorld#TUNNEL_HORIZON_SPACING] blocks.
    private double wideTunnel(int x, int y, int z) {
        int spacing = GTDeepWorld.TUNNEL_HORIZON_SPACING;
        double distance = y - GTDeepWorld.HEIGHT_OFFSET - 64 * wideTunnelElevation.getValue(x, 0, z);
        distance = Math.abs(distance - spacing * Math.rint(distance / spacing)) / 8;
        double thickness = mapped(wideTunnelThickness.getValue(x * 2.0, y, z * 2.0), -0.6, -1.3);
        double band = distance + thickness;
        if (band >= 1) return 1;

        double size = wideTunnelSize(wideTunnelModulator.getValue(x * 2.0, y, z * 2.0));
        double tunnel = size * Math.abs(wideTunnel.getValue(x / size, y / size, z / size)) + 0.083 * thickness;
        return Mth.clamp(Math.max(tunnel, band * band * band), -1, 1);
    }

    private static double mapped(double noise, double from, double to) {
        return (from + to) / 2 + noise * (to - from) / 2;
    }

    /// `NoiseRouterData.QuantizedSpaghettiRarity.getSpaghettiRarity3D`
    private static double tunnelSize(double rarity) {
        if (rarity < -0.5) return 0.75;
        if (rarity < 0) return 1;
        return rarity < 0.5 ? 1.5 : 2;
    }

    /// `NoiseRouterData.QuantizedSpaghettiRarity.getSphaghettiRarity2D`
    private static double wideTunnelSize(double rarity) {
        if (rarity < -0.75) return 0.5;
        if (rarity < -0.5) return 0.75;
        if (rarity < 0.5) return 1;
        return rarity < 0.75 ? 2 : 3;
    }

    private class ChunkFiller {

        private final ChunkAccess chunk;
        private final int minX, minZ;

        /** Indexed by the corner of a cell: x, z, y. Y 0 is the bottom of the world. */
        private final double[][][] density, lensNoise, fluidNoise;
        private final DeepGeology.ChunkRocks rocks;

        ChunkFiller(ChunkAccess chunk) {
            this.chunk = chunk;
            this.minX = chunk.getPos().getMinBlockX();
            this.minZ = chunk.getPos().getMinBlockZ();

            this.rocks = geology.new ChunkRocks(minX, minZ);

            int cornersY = (GTDeepWorld.UPPER_MIN_Y - minY) / CELL_HEIGHT + 1;
            this.density = new double[CELLS + 1][CELLS + 1][cornersY];
            this.lensNoise = new double[CELLS + 1][CELLS + 1][cornersY];
            this.fluidNoise = new double[CELLS + 1][CELLS + 1][cornersY];
            for (int cx = 0; cx <= CELLS; cx++) {
                for (int cz = 0; cz <= CELLS; cz++) {
                    int x = minX + cx * CELL_WIDTH;
                    int z = minZ + cz * CELL_WIDTH;
                    Corners corners = new Corners(x, z);
                    for (int cy = 0; cy < cornersY; cy++) {
                        int y = minY + cy * CELL_HEIGHT;
                        density[cx][cz][cy] = DeepTerrain.this.density(corners, x, y, z);
                        lensNoise[cx][cz][cy] = lens.getValue(x, y * 3.0, z);
                        // Flooded caves keep away from the vanilla part, from the magma zone and from faults
                        double nearTop = 1 - (GTDeepWorld.UPPER_MIN_Y - y) / 64.0;
                        double nearMagma = 1 - (y - GTDeepWorld.MAGMA_TOP) / 32.0;
                        fluidNoise[cx][cz][cy] = fluid.getValue(x, y, z) -
                                1.5 * Math.max(corners.nearFault, Math.max(nearTop, nearMagma));
                    }
                }
            }
        }

        void fill() {
            LevelChunkSection[] sections = chunk.getSections();
            for (int y = minY; y < GTDeepWorld.UPPER_MIN_Y; y += SectionPos.SECTION_SIZE) {
                int index = chunk.getSectionIndex(y);
                int stratum = rocks.stratumAt(8, y + 8, 8);

                var states = new PalettedContainer<>(Block.BLOCK_STATE_REGISTRY, strata.get(stratum).rock(),
                        PalettedContainer.Strategy.SECTION_STATES);
                var section = new LevelChunkSection(states, sections[index].getBiomes());
                for (int cx = 0; cx < CELLS; cx++) {
                    for (int cz = 0; cz < CELLS; cz++) {
                        fillCell(section, stratum, cx, cz, y);
                        fillCell(section, stratum, cx, cz, y + CELL_HEIGHT);
                    }
                }
                sections[index] = section;
            }
            sealFluidsAbove();
        }

        private void fillCell(LevelChunkSection section, int sectionStratum, int cx, int cz, int minCellY) {
            int cy = (minCellY - minY) / CELL_HEIGHT;
            boolean solid = minCellY > minY;
            boolean noLens = true;
            for (int i = 0; i < 8; i++) {
                int x = cx + (i & 1), z = cz + (i >> 1 & 1), y = cy + (i >> 2);
                solid &= density[x][z][y] > 0;
                noLens &= lensNoise[x][z][y] <= LENS_THRESHOLD && lensNoise[x][z][y] >= MAGMA_THRESHOLD;
            }
            noLens &= !rocks.isBedded(sectionStratum);
            if (solid && noLens && isInside(sectionStratum, cx, cz, minCellY)) return;

            BlockState sectionRock = strata.get(sectionStratum).rock();

            for (int x = cx * CELL_WIDTH; x < (cx + 1) * CELL_WIDTH; x++) {
                for (int z = cz * CELL_WIDTH; z < (cz + 1) * CELL_WIDTH; z++) {
                    for (int y = minCellY; y < minCellY + CELL_HEIGHT; y++) {
                        BlockState state = solid ? rock(x, y, z) : stateAt(x, y, z);
                        if (state != sectionRock) {
                            section.setBlockState(x, SectionPos.sectionRelative(y), z, state, false);
                        }
                    }
                }
            }
        }

        private boolean isInside(int stratum, int cx, int cz, int minCellY) {
            for (int x = cx * CELL_WIDTH; x < (cx + 1) * CELL_WIDTH; x++) {
                for (int z = cz * CELL_WIDTH; z < (cz + 1) * CELL_WIDTH; z++) {
                    if (rocks.stratumAt(x, minCellY, z) != stratum ||
                            rocks.stratumAt(x, minCellY + CELL_HEIGHT - 1, z) != stratum)
                        return false;
                }
            }
            return true;
        }

        /** X and Z are inside the chunk, Y is in the world. */
        private BlockState stateAt(int x, int y, int z) {
            if (y < minY + 5 && bedrockRandom.at(minX + x, y, minZ + z).nextFloat() < 1 - (y - minY) / 5f) {
                return Blocks.BEDROCK.defaultBlockState();
            }
            if (interpolate(density, x, y, z) > 0) return rock(x, y, z);
            if (y < GTDeepWorld.LAVA_LEVEL) return Blocks.LAVA.defaultBlockState();

            double flooded = interpolate(fluidNoise, x, y, z) - FLUID_THRESHOLD;
            if (flooded < -FLUID_WALL) return Blocks.AIR.defaultBlockState();
            // Solid walls keep the fluid in, and water and lava apart
            if (flooded < 0 || Math.abs(y - GTDeepWorld.WATER_MIN_Y) < 2) {
                return rock(x, y, z);
            }
            return (y > GTDeepWorld.WATER_MIN_Y ? Blocks.WATER : Blocks.LAVA).defaultBlockState();
        }

        private BlockState rock(int x, int y, int z) {
            int stratum = rocks.stratumAt(x, y, z);
            if (rocks.isBedded(stratum)) return rocks.beddedRock(stratum, x, y, z);
            double lens = interpolate(lensNoise, x, y, z);
            if (lens > LENS_THRESHOLD) return strata.get(stratum).lens();
            if (lens < MAGMA_THRESHOLD && y < GTDeepWorld.MAGMA_TOP) return Blocks.MAGMA_BLOCK.defaultBlockState();
            return strata.get(stratum).rock();
        }

        /** Vanilla aquifers end at the border. Puts a floor under them, so that they do not hang over open caves. */
        private void sealFluidsAbove() {
            LevelChunkSection above = chunk.getSection(chunk.getSectionIndex(GTDeepWorld.UPPER_MIN_Y));
            LevelChunkSection below = chunk.getSection(chunk.getSectionIndex(GTDeepWorld.UPPER_MIN_Y - 1));
            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) {
                    if (above.getFluidState(x, 0, z).isEmpty()) continue;
                    for (int y = 13; y < 16; y++) {
                        below.setBlockState(x, y, z, Blocks.DEEPSLATE.defaultBlockState(), false);
                    }
                }
            }
        }

        private double interpolate(double[][][] corners, int x, int y, int z) {
            int cx = x / CELL_WIDTH, cz = z / CELL_WIDTH, cy = (y - minY) / CELL_HEIGHT;
            return Mth.lerp3((x % CELL_WIDTH) / (double) CELL_WIDTH, ((y - minY) % CELL_HEIGHT) / (double) CELL_HEIGHT,
                    (z % CELL_WIDTH) / (double) CELL_WIDTH,
                    corners[cx][cz][cy], corners[cx + 1][cz][cy],
                    corners[cx][cz][cy + 1], corners[cx + 1][cz][cy + 1],
                    corners[cx][cz + 1][cy], corners[cx + 1][cz + 1][cy],
                    corners[cx][cz + 1][cy + 1], corners[cx + 1][cz + 1][cy + 1]);
        }
    }
}
