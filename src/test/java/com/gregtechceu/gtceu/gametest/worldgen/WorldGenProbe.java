package com.gregtechceu.gtceu.gametest.worldgen;

import com.gregtechceu.gtceu.GTCEu;

import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import com.sun.management.OperatingSystemMXBean;
import it.unimi.dsi.fastutil.objects.Reference2LongOpenHashMap;

import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.locks.LockSupport;
import java.util.function.Function;

/**
 * Measures overworld generation and counts blocks by height, then stops the server.
 * <p>
 * Does nothing unless the environment variable {@code GTCEU_WORLDGEN_PROBE} names an output directory.
 * Run it with {@code ./gradlew runGameTestServer}: that server takes the world type and the seed from
 * {@code run/gametest/server.properties}, and the probe exits before any test starts.
 * {@code GTCEU_WORLDGEN_PROBE_SIZE} is the side of the measured square in chunks (default 24).
 * {@code GTCEU_WORLDGEN_PROBE_CORNER} is its first chunk, for example {@code 100,-20} (default: a place on land).
 * See docs/design/deep-world.md for how to run it.
 */
@Mod.EventBusSubscriber(modid = GTCEu.MOD_ID)
public class WorldGenProbe {

    private static final String OUTPUT = System.getenv("GTCEU_WORLDGEN_PROBE");
    private static final String SIZE = System.getenv("GTCEU_WORLDGEN_PROBE_SIZE");
    private static final String CORNER = System.getenv("GTCEU_WORLDGEN_PROBE_CORNER");

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        if (OUTPUT == null) return;
        ServerLevel level = event.getServer().overworld();

        // Both areas are away from the spawn chunks, which are already generated.
        // The first one only lets the JIT compiler warm up.
        generate(level, area(new ChunkPos(-200, -200), 16));

        int size = SIZE == null ? 24 : Integer.parseInt(SIZE);
        List<ChunkPos> area;
        if (CORNER == null) {
            area = findLand(level, size);
        } else {
            String[] corner = CORNER.split(",");
            area = area(new ChunkPos(Integer.parseInt(corner[0]), Integer.parseInt(corner[1])), size);
        }
        long heap = usedHeap();
        long cpu = cpuTime();
        long time = System.nanoTime();
        generate(level, area);
        double timePerChunk = (System.nanoTime() - time) / 1e6 / area.size();
        double cpuPerChunk = (cpuTime() - cpu) / 1e6 / area.size();
        double heapPerChunk = (usedHeap() - heap) / 1024.0 / area.size();

        try {
            report(level, area, timePerChunk, cpuPerChunk, heapPerChunk);
        } catch (IOException e) {
            GTCEu.LOGGER.error("Cannot write the world generation report", e);
        }
        event.getServer().saveEverything(true, true, true);
        System.exit(0);
    }

    /** The first area along the X axis with little ocean. Both world types have the same surface, so the same area. */
    private static List<ChunkPos> findLand(ServerLevel level, int size) {
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        Climate.Sampler sampler = level.getChunkSource().randomState().sampler();
        for (int x = 100;; x += size) {
            List<ChunkPos> area = area(new ChunkPos(x, 100), size);
            long ocean = area.stream().filter(pos -> generator.getBiomeSource().getNoiseBiome(
                    QuartPos.fromSection(pos.x), QuartPos.fromBlock(64), QuartPos.fromSection(pos.z), sampler)
                    .is(BiomeTags.IS_OCEAN)).count();
            if (ocean * 10 < area.size()) return area;
        }
    }

    private static List<ChunkPos> area(ChunkPos corner, int size) {
        List<ChunkPos> area = new ArrayList<>();
        for (int x = 0; x < size; x++) {
            for (int z = 0; z < size; z++) {
                area.add(new ChunkPos(corner.x + x, corner.z + z));
            }
        }
        return area;
    }

    /** Asks for all chunks at once, so that the generator can use all worker threads, and waits for them. */
    private static void generate(ServerLevel level, List<ChunkPos> area) {
        ServerChunkCache chunks = level.getChunkSource();
        // Distance 0: the chunks are generated and loaded, but do not tick
        area.forEach(pos -> chunks.addRegionTicket(TicketType.FORCED, pos, 0, pos));
        for (ChunkPos pos : area) {
            while (chunks.getChunkNow(pos.x, pos.z) == null) {
                if (!chunks.pollTask()) LockSupport.parkNanos(100_000);
            }
        }
    }

    private static void report(Level level, List<ChunkPos> area, double time, double cpu, double heap) throws IOException {
        int minY = level.getMinBuildHeight();
        Reference2LongOpenHashMap<Block>[] blocks = newCounters(level.getHeight());
        Reference2LongOpenHashMap<Biome>[] biomes = newCounters(level.getHeight() / 4);

        var pos = new BlockPos.MutableBlockPos();
        for (ChunkPos chunkPos : area) {
            LevelChunk chunk = level.getChunk(chunkPos.x, chunkPos.z);
            for (int i = 0; i < blocks.length; i++) {
                for (int column = 0; column < 256; column++) {
                    pos.set(chunkPos.getBlockX(column & 15), minY + i, chunkPos.getBlockZ(column >> 4));
                    blocks[i].addTo(chunk.getBlockState(pos).getBlock(), 1);
                }
            }
            for (int i = 0; i < biomes.length; i++) {
                for (int column = 0; column < 16; column++) {
                    biomes[i].addTo(chunk.getNoiseBiome(QuartPos.fromSection(chunkPos.x) + (column & 3),
                            QuartPos.fromBlock(minY) + i, QuartPos.fromSection(chunkPos.z) + (column >> 2)).value(), 1);
                }
            }
        }

        Path output = Files.createDirectories(Path.of(OUTPUT));
        Files.write(output.resolve("summary.csv"), List.of(
                "min_y,first_chunk_x,first_chunk_z,chunks,time_ms_per_chunk,cpu_ms_per_chunk,heap_kib_per_chunk",
                String.format(Locale.ROOT, "%d,%d,%d,%d,%.2f,%.2f,%.1f", minY, area.get(0).x, area.get(0).z,
                        area.size(), time, cpu, heap)));
        var biomeRegistry = level.registryAccess().registryOrThrow(ForgeRegistries.Keys.BIOMES);
        write(output.resolve("blocks.csv"), "y,block,count", blocks, minY, 1, ForgeRegistries.BLOCKS::getKey);
        write(output.resolve("biomes.csv"), "y,biome,count", biomes, minY, 4, biomeRegistry::getKey);
    }

    private static <T> void write(Path file, String header, Reference2LongOpenHashMap<T>[] counters, int minY, int step,
                                  Function<T, ?> names) throws IOException {
        List<String> lines = new ArrayList<>(List.of(header));
        for (int i = 0; i < counters.length; i++) {
            int y = minY + i * step;
            counters[i].reference2LongEntrySet()
                    .forEach(entry -> lines.add(y + "," + names.apply(entry.getKey()) + "," + entry.getLongValue()));
        }
        Files.write(file, lines);
    }

    @SuppressWarnings("unchecked")
    private static <T> Reference2LongOpenHashMap<T>[] newCounters(int size) {
        var counters = new Reference2LongOpenHashMap[size];
        for (int i = 0; i < size; i++) {
            counters[i] = new Reference2LongOpenHashMap<T>();
        }
        return counters;
    }

    private static long cpuTime() {
        return ((OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean()).getProcessCpuTime();
    }

    private static long usedHeap() {
        System.gc();
        return Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory();
    }
}
