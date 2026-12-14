package com.gregtechceu.gtceu.radiation;

import com.gregtechceu.gtceu.GTCEu;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.tags.TagKey;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import com.google.gson.JsonElement;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * How much radiation passes through a block, from 0 (none) to 1 (all of it).
 * <p>
 * Loaded from {@code data/<namespace>/radiation/shielding/*.json}:
 * {@code { "values": { "minecraft:obsidian": 0.3, "#forge:storage_blocks/lead": 0.05 } }}.
 * A block's own value has priority over its tags, and of several tags the one that shields best wins.
 */
public class RadiationShielding extends RadiationValuesLoader {

    /** For blocks that aren't listed, and drop nothing without the correct tool: stone, ores, metals. */
    public static final double DEFAULT_HARD = 0.5;
    /** For all other blocks that aren't listed: wood, dirt, glass. */
    public static final double DEFAULT_SOFT = 0.8;

    // the server and the render thread of the client both use this, so it's always replaced as a whole
    private static volatile Table table = new Table(Map.of());

    public RadiationShielding() {
        super("radiation/shielding");
    }

    /**
     * @return the part of the radiation going from {@code from} to {@code to} that passes the block at {@code pos}
     */
    public static double getTransmission(BlockGetter level, BlockPos pos, BlockState state, Vec3 from, Vec3 to) {
        if (state.isAir()) return 1;

        double transmission = 1;
        VoxelShape shape = state.getCollisionShape(level, pos);
        if (state.isCollisionShapeFullBlock(level, pos)) {
            transmission = Math.pow(getTransmission(state.getBlock()), getLengthInside(pos, from, to));
        } else if (!shape.isEmpty() && shape.clip(from, to, pos) != null) {
            // doors and such shield like a full block, no matter how thin they are
            transmission = getTransmission(state.getBlock());
        }
        FluidState fluid = state.getFluidState();
        if (!fluid.isEmpty()) {
            transmission = Math.min(transmission, Math.pow(
                    getTransmission(fluid.createLegacyBlock().getBlock()), getLengthInside(pos, from, to)));
        }
        return transmission;
    }

    /**
     * Without this, a line that crosses the corner of two blocks would be shielded by both of them.
     *
     * @return the length of the part of the line that is inside the block
     */
    static double getLengthInside(BlockPos pos, Vec3 from, Vec3 to) {
        double start = 0, end = 1;
        for (Direction.Axis axis : Direction.Axis.VALUES) {
            double origin = from.get(axis), difference = to.get(axis) - origin;
            double min = pos.get(axis), max = min + 1;
            if (Math.abs(difference) < 1.0E-9) {
                if (origin < min || origin > max) return 0;
                continue;
            }
            double first = (min - origin) / difference, second = (max - origin) / difference;
            start = Math.max(start, Math.min(first, second));
            end = Math.min(end, Math.max(first, second));
        }
        return Math.max(0, end - start) * from.distanceTo(to);
    }

    /**
     * @return the part of the radiation that passes one full block in a straight line
     */
    public static double getTransmission(Block block) {
        return table.getTransmission(block);
    }

    /** The values as they are in the data packs, both of blocks and (with a #) of tags. */
    static Map<String, Double> getValues() {
        return table.values;
    }

    static void setValues(Map<String, Double> values) {
        table = new Table(Map.copyOf(values));
    }

    /** Has to be called when block tags change. */
    static void clearCache() {
        table.cache.clear();
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager resourceManager,
                         ProfilerFiller profiler) {
        setValues(readValues(files, 0, 1));
        table.values.keySet().stream()
                .filter(key -> !key.startsWith("#") &&
                        !BuiltInRegistries.BLOCK.containsKey(ResourceLocation.parse(key)))
                .forEach(key -> GTCEu.LOGGER.warn("Unknown block {} in radiation shielding values", key));
    }

    private static class Table {

        private final Map<String, Double> values;
        private final Map<Block, Double> blocks = new HashMap<>();
        private final Map<TagKey<Block>, Double> tags = new HashMap<>();
        private final Map<Block, Double> cache = new ConcurrentHashMap<>();

        private Table(Map<String, Double> values) {
            this.values = values;
            values.forEach((key, value) -> {
                if (key.startsWith("#")) {
                    tags.put(TagKey.create(Registries.BLOCK, ResourceLocation.parse(key.substring(1))), value);
                } else {
                    BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(key))
                            .ifPresent(block -> blocks.put(block, value));
                }
            });
        }

        private double getTransmission(Block block) {
            return cache.computeIfAbsent(block, this::findTransmission);
        }

        private double findTransmission(Block block) {
            Double own = blocks.get(block);
            if (own != null) return own;

            BlockState state = block.defaultBlockState();
            return tags.entrySet().stream()
                    .filter(entry -> state.is(entry.getKey()))
                    .mapToDouble(Map.Entry::getValue)
                    .min()
                    .orElse(state.requiresCorrectToolForDrops() ? DEFAULT_HARD : DEFAULT_SOFT);
        }
    }
}
