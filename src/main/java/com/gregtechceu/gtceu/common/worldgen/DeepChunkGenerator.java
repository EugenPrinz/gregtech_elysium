package com.gregtechceu.gtceu.common.worldgen;

import com.gregtechceu.gtceu.api.data.worldgen.GeoProvince;
import com.gregtechceu.gtceu.common.data.worldgen.GTDeepWorld;
import com.gregtechceu.gtceu.common.data.worldgen.GTPlacedFeatures;

import net.minecraft.Util;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.data.worldgen.placement.OrePlacements;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.carver.CanyonCarverConfiguration;
import net.minecraft.world.level.levelgen.carver.CaveCarverConfiguration;
import net.minecraft.world.level.levelgen.carver.ConfiguredWorldCarver;
import net.minecraft.world.level.levelgen.carver.WorldCarver;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

import com.google.common.base.Suppliers;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;

/**
 * The generator of the deep world type.
 * <p>
 * Its noise settings end at Y = {@value GTDeepWorld#UPPER_MIN_Y}, so down to there it works like the vanilla one,
 * apart from the rocks, which {@link DeepGeology} chooses.
 * Vanilla features, carvers and structures take that for the bottom of the world. This is intended: they spread
 * a fixed number of attempts over the height, so a deeper world would thin them out and send strongholds far down.
 * Everything below, down to the bottom of the dimension, comes from {@link DeepTerrain}.
 */
public class DeepChunkGenerator extends NoiseBasedChunkGenerator {

    public static final Codec<DeepChunkGenerator> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BiomeSource.CODEC.fieldOf("biome_source").forGetter(ChunkGenerator::getBiomeSource),
            NoiseGeneratorSettings.CODEC.fieldOf("settings").forGetter(NoiseBasedChunkGenerator::generatorSettings))
            .apply(instance, instance.stable(DeepChunkGenerator::new)));

    private static final Set<ResourceKey<PlacedFeature>> ROCK_BLOBS = Set.of(
            OrePlacements.ORE_GRANITE_UPPER, OrePlacements.ORE_GRANITE_LOWER,
            OrePlacements.ORE_DIORITE_UPPER, OrePlacements.ORE_DIORITE_LOWER,
            OrePlacements.ORE_ANDESITE_UPPER, OrePlacements.ORE_ANDESITE_LOWER, OrePlacements.ORE_TUFF,
            GTPlacedFeatures.RED_GRANITE_BLOB, GTPlacedFeatures.MARBLE_BLOB);

    private final Map<Holder<Biome>, BiomeGenerationSettings> biomeSettings = new ConcurrentHashMap<>();
    private volatile DeepTerrain terrain;
    private volatile DeepGeology geology;

    public DeepChunkGenerator(BiomeSource biomeSource, Holder<NoiseGeneratorSettings> settings) {
        super(biomeSource, settings);
        // Vanilla floods every cave below Y = -54 with lava. Here the lava is at the new bottom
        this.globalFluidPicker = Suppliers.memoize(() -> {
            var sea = new Aquifer.FluidStatus(settings.value().seaLevel(), settings.value().defaultFluid());
            return (x, y, z) -> sea;
        });
    }

    @Override
    protected Codec<? extends ChunkGenerator> codec() {
        return CODEC;
    }

    @Override
    public CompletableFuture<ChunkAccess> fillFromNoise(Executor executor, Blender blender, RandomState random,
                                                        StructureManager structureManager, ChunkAccess chunk) {
        return super.fillFromNoise(executor, blender, random, structureManager, chunk).thenApplyAsync(filled -> {
            terrain(random, filled.getMinBuildHeight()).fill(filled);
            return filled;
        }, Util.backgroundExecutor());
    }

    private DeepTerrain terrain(RandomState random, int minY) {
        DeepTerrain terrain = this.terrain;
        if (terrain == null || !terrain.isFor(random, minY)) {
            geology = new DeepGeology(random);
            this.terrain = terrain = new DeepTerrain(random, geology, minY);
        }
        return terrain;
    }

    public GeoProvince provinceAt(RandomState random, LevelHeightAccessor level, int x, int z) {
        terrain(random, level.getMinBuildHeight());
        return geology.provinceAt(x, z);
    }

    @Override
    public void buildSurface(WorldGenRegion level, StructureManager structureManager, RandomState random,
                             ChunkAccess chunk) {
        super.buildSurface(level, structureManager, random, chunk);
        terrain(random, chunk.getMinBuildHeight());
        geology.replaceUpperRocks(chunk);
    }

    @Override
    public int getSpawnHeight(LevelHeightAccessor level) {
        return GTDeepWorld.SEA_LEVEL + 1;
    }

    /**
     * Below the vanilla bottom the biome does not depend on the height, so one section is sampled and shared.
     */
    @Override
    public CompletableFuture<ChunkAccess> createBiomes(Executor executor, RandomState random, Blender blender,
                                                       StructureManager structureManager, ChunkAccess chunk) {
        return CompletableFuture.supplyAsync(Util.wrapThreadWithTaskName("init_biomes", () -> {
            NoiseChunk noiseChunk = chunk
                    .getOrCreateNoiseChunk(c -> createNoiseChunk(c, structureManager, blender, random));
            BiomeResolver resolver = blender.getBiomeResolver(biomeSource);
            Climate.Sampler sampler = noiseChunk.cachedClimateSampler(random.router(),
                    generatorSettings().value().spawnTarget());
            int x = QuartPos.fromBlock(chunk.getPos().getMinBlockX());
            int z = QuartPos.fromBlock(chunk.getPos().getMinBlockZ());

            LevelChunkSection[] sections = chunk.getSections();
            int topDeepSection = chunk.getSectionIndex(GTDeepWorld.UPPER_MIN_Y) - 1;
            for (int i = topDeepSection; i < sections.length; i++) {
                int y = QuartPos.fromSection(chunk.getSectionYFromSectionIndex(i));
                sections[i].fillBiomesFromNoise(resolver, sampler, x, y, z);
            }
            for (int i = 0; i < topDeepSection; i++) {
                var air = new PalettedContainer<>(Block.BLOCK_STATE_REGISTRY, Blocks.AIR.defaultBlockState(),
                        PalettedContainer.Strategy.SECTION_STATES);
                sections[i] = new LevelChunkSection(air, sections[topDeepSection].getBiomes());
            }
            return chunk;
        }), Util.backgroundExecutor());
    }

    /**
     * Carvers pour lava 8 blocks above the "bottom", which here would be in the middle of solid rock.
     * The blobs of other rocks are left out, because the provinces have their own rocks.
     */
    @Override
    public BiomeGenerationSettings getBiomeGenerationSettings(Holder<Biome> biome) {
        return biomeSettings.computeIfAbsent(biome, key -> {
            BiomeGenerationSettings original = super.getBiomeGenerationSettings(key);
            var builder = new BiomeGenerationSettings.PlainBuilder();
            for (int step = 0; step < original.features().size(); step++) {
                for (var feature : original.features().get(step)) {
                    if (feature.unwrapKey().filter(ROCK_BLOBS::contains).isEmpty()) builder.addFeature(step, feature);
                }
            }
            for (GenerationStep.Carving step : original.getCarvingStages()) {
                for (var carver : original.getCarvers(step)) {
                    builder.addCarver(step, moveLava(carver));
                }
            }
            return builder.build();
        });
    }

    @SuppressWarnings("unchecked")
    private static Holder<ConfiguredWorldCarver<?>> moveLava(Holder<ConfiguredWorldCarver<?>> holder) {
        ConfiguredWorldCarver<?> carver = holder.value();
        VerticalAnchor lava = VerticalAnchor.absolute(GTDeepWorld.LAVA_LEVEL);
        if (carver.config() instanceof CaveCarverConfiguration cave) {
            return Holder.direct(new ConfiguredWorldCarver<>((WorldCarver<CaveCarverConfiguration>) carver.worldCarver(),
                    new CaveCarverConfiguration(cave.probability, cave.y, cave.yScale, lava, cave.debugSettings,
                            cave.replaceable, cave.horizontalRadiusMultiplier, cave.verticalRadiusMultiplier,
                            cave.floorLevel)));
        }
        if (carver.config() instanceof CanyonCarverConfiguration canyon) {
            return Holder.direct(
                    new ConfiguredWorldCarver<>((WorldCarver<CanyonCarverConfiguration>) carver.worldCarver(),
                            new CanyonCarverConfiguration(canyon.probability, canyon.y, canyon.yScale, lava,
                                    canyon.debugSettings, canyon.replaceable, canyon.verticalRotation, canyon.shape)));
        }
        return holder;
    }
}
