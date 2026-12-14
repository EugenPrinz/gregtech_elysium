package com.gregtechceu.gtceu.radiation;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * All radiation sources of a level, and the radiation they cause at a point:
 * {@code strength / distance² * shielding}, summed over all sources, plus the natural background.
 * <p>
 * Radiation is measured in mSv per <strong>in-game</strong> hour, which is {@value #SECONDS_PER_HOUR} seconds.
 * Both the server and the client have one, but the client only knows the sources that are synced to it.
 * Only use it on the main thread of its side.
 */
public class RadiationField {

    /** The highest level of radiation. */
    public static final double MAX_RADIATION = 100_000;
    public static final double SECONDS_PER_HOUR = 50;
    /** Sources further away than this are ignored, no matter how strong they are. */
    public static final double MAX_DISTANCE = 128;

    /** Sources that contribute less than this are ignored. */
    private static final double NEGLIGIBLE = 0.01;

    private static final Map<Level, RadiationField> FIELDS = new ConcurrentHashMap<>();

    private final Level level;
    private final Set<IRadiationSource> sources = new ReferenceOpenHashSet<>();
    /** Containers with radioactive items by chunk. They are in {@link #sources}, too. */
    private final Long2ObjectMap<Map<BlockPos, Container>> containers = new Long2ObjectOpenHashMap<>();

    @ApiStatus.Internal
    public RadiationField(Level level) {
        this.level = level;
    }

    public static RadiationField get(Level level) {
        return FIELDS.computeIfAbsent(level, RadiationField::new);
    }

    /** Unlike {@link #get}, this doesn't keep levels in memory that are already unloaded. */
    static @Nullable RadiationField getExisting(Level level) {
        return FIELDS.get(level);
    }

    static void unload(Level level) {
        FIELDS.remove(level);
    }

    public void addSource(IRadiationSource source) {
        sources.add(source);
    }

    public void removeSource(IRadiationSource source) {
        sources.remove(source);
    }

    public Set<IRadiationSource> getSources() {
        return Collections.unmodifiableSet(sources);
    }

    public boolean hasSource(IRadiationSource source) {
        return sources.contains(source);
    }

    /**
     * Replace all containers of a chunk.
     *
     * @param strengths the radiation of every container that emits any
     * @return whether anything changed noticeably
     */
    boolean setContainers(ChunkPos chunk, Map<BlockPos, ContainerStrength> strengths) {
        Map<BlockPos, Container> old = containers.getOrDefault(chunk.toLong(), Map.of());
        if (old.size() == strengths.size() && old.values().stream()
                .allMatch(container -> container.strength.isSimilar(strengths.get(container.pos)))) {
            return false;
        }
        old.values().forEach(sources::remove);
        containers.remove(chunk.toLong());
        if (strengths.isEmpty()) return true;

        Map<BlockPos, Container> added = new HashMap<>();
        strengths.forEach((pos, strength) -> added.put(pos, new Container(pos, strength)));
        containers.put(chunk.toLong(), added);
        sources.addAll(added.values());
        return true;
    }

    /**
     * @return the radiation of every container of a chunk that emits any
     */
    Map<BlockPos, ContainerStrength> getContainers(ChunkPos chunk) {
        Map<BlockPos, ContainerStrength> strengths = new HashMap<>();
        containers.getOrDefault(chunk.toLong(), Map.of())
                .forEach((pos, container) -> strengths.put(pos, container.strength));
        return strengths;
    }

    /**
     * @return the radiation at {@code position}, in mSv/h
     */
    public double getRadiation(Vec3 position) {
        return getRadiation(position, null);
    }

    /**
     * @param block a block that doesn't shield anything, or {@code null}
     * @return the radiation at {@code position}, in mSv/h
     */
    double getRadiation(Vec3 position, @Nullable BlockPos block) {
        double radiation = getBackground(level.dimension());
        for (IRadiationSource source : sources) {
            radiation += getRadiationFrom(source.getRadiationStrength(), source.getRadiationShape(), position, block);
        }
        return Math.min(radiation, MAX_RADIATION);
    }

    /**
     * The radiation that gives items a dose: without the background, and without the radiation that is only caused by the
     * dose of other items.
     *
     * @param block the block that contains the items, or {@code null}. It neither shields them nor irradiates them.
     */
    public double getPrimaryRadiation(Vec3 position, @Nullable BlockPos block) {
        double radiation = 0;
        for (IRadiationSource source : sources) {
            if (block != null && source instanceof Container container && container.pos.equals(block)) continue;
            radiation += getRadiationFrom(source.getPrimaryStrength(), source.getRadiationShape(), position, block);
        }
        return Math.min(radiation, MAX_RADIATION);
    }

    /**
     * @return the radiation at {@code position} from a single source, which doesn't have to be in this field
     */
    public double getRadiationFrom(IRadiationSource source, Vec3 position) {
        return getRadiationFrom(source.getRadiationStrength(), source.getRadiationShape(), position, null);
    }

    private double getRadiationFrom(double strength, RadiationShape shape, Vec3 position,
                                    @Nullable BlockPos ignoredBlock) {
        Vec3 target = shape.closestPoint(position);
        if (target == null) return 0;

        double distanceSqr = target.distanceToSqr(position);
        if (distanceSqr > MAX_DISTANCE * MAX_DISTANCE) return 0;
        // closer than 1 block is as bad as 1 block
        double radiation = strength / Math.max(1, distanceSqr);
        if (radiation < NEGLIGIBLE) return 0;

        return applyShielding(radiation, position, target, ignoredBlock);
    }

    private double applyShielding(double radiation, Vec3 from, Vec3 to, @Nullable BlockPos ignoredBlock) {
        Ray ray = new Ray(radiation, BlockPos.containing(to));
        return BlockGetter.traverseBlocks(from, to, ray, (context, pos) -> {
            // the block that emits the radiation doesn't shield it
            if (pos.equals(context.sourceBlock) || pos.equals(ignoredBlock)) return null;
            // never load chunks for this
            LevelChunk chunk = context.getChunk(level, pos);
            if (chunk == null) return null;

            context.radiation *= RadiationShielding.getTransmission(level, pos, chunk.getBlockState(pos), from, to);
            return context.radiation < NEGLIGIBLE ? 0.0 : null;
        }, context -> context.radiation);
    }

    /**
     * @return the natural radiation of a dimension, in mSv/h
     */
    public static double getBackground(ResourceKey<Level> dimension) {
        if (dimension == Level.NETHER) return 1;
        if (dimension == Level.END) return 5;
        return 0.1;
    }

    /**
     * @param total   in mSv/h
     * @param primary the part of it that isn't only caused by the dose of the items
     */
    record ContainerStrength(double total, double primary) {

        private static final double TOLERANCE = 0.02;

        /** The dose of items changes all the time, small changes aren't worth an update. */
        private boolean isSimilar(@Nullable ContainerStrength other) {
            return other != null && isSimilar(total, other.total) && isSimilar(primary, other.primary);
        }

        private static boolean isSimilar(double first, double second) {
            return Math.abs(first - second) <= TOLERANCE * Math.max(first, second);
        }
    }

    private record Container(BlockPos pos, ContainerStrength strength) implements IRadiationSource {

        @Override
        public double getRadiationStrength() {
            return strength.total;
        }

        @Override
        public double getPrimaryStrength() {
            return strength.primary;
        }

        @Override
        public RadiationShape getRadiationShape() {
            return RadiationShape.point(pos);
        }
    }

    private static class Ray {

        private final BlockPos sourceBlock;
        private double radiation;
        private int chunkX = Integer.MIN_VALUE, chunkZ = Integer.MIN_VALUE;
        private @Nullable LevelChunk chunk;

        private Ray(double radiation, BlockPos sourceBlock) {
            this.radiation = radiation;
            this.sourceBlock = sourceBlock;
        }

        private @Nullable LevelChunk getChunk(Level level, BlockPos pos) {
            int x = SectionPos.blockToSectionCoord(pos.getX());
            int z = SectionPos.blockToSectionCoord(pos.getZ());
            if (x != chunkX || z != chunkZ) {
                chunkX = x;
                chunkZ = z;
                chunk = level.getChunkSource().getChunkNow(x, z);
            }
            return chunk;
        }
    }
}
