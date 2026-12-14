package com.gregtechceu.gtceu.common.data.worldgen;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.common.worldgen.DeepChunkGenerator;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

import com.mojang.serialization.Codec;

public class GTChunkGenerators {
    // spotless:off

    public static final DeferredRegister<Codec<? extends ChunkGenerator>> CHUNK_GENERATORS = DeferredRegister.create(Registries.CHUNK_GENERATOR, GTCEu.MOD_ID);

    public static final RegistryObject<Codec<DeepChunkGenerator>> DEEP = CHUNK_GENERATORS.register("deep", () -> DeepChunkGenerator.CODEC);

    // spotless:on

    public static void init(IEventBus modBus) {
        CHUNK_GENERATORS.register(modBus);
    }
}
